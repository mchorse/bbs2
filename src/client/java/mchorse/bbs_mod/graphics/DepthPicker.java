package mchorse.bbs_mod.graphics;

import com.mojang.logging.LogUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;

import java.nio.FloatBuffer;
import java.util.function.Consumer;

/**
 * One-shot depth buffer sampler.
 *
 * Reads back a small patch of depth texels from the world framebuffer and turns
 * the sample into a camera-relative distance in blocks. A request is registered
 * from anywhere (a UI button, say), the world projection is snapshotted while it
 * is still the active perspective mid-render, and the read is fulfilled once the
 * world has finished drawing for the frame — so the depth attachment is complete
 * and the correct framebuffer is bound.
 *
 * The read never branches on shaders: Iris shares Minecraft's own depth
 * attachment as its depthtex0, so {@link MinecraftClient#getFramebuffer()} holds
 * the real full-scene depth whether or not a shader pack is active.
 *
 * The sample point is a normalized viewport coordinate, so the dolly-zoom picker
 * asks for the view center (0.5, 0.5) while a future click-a-point variant only
 * needs to pass the cursor's normalized position instead.
 */
public class DepthPicker
{
    public static final DepthPicker INSTANCE = new DepthPicker();

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Half-size, in texels, of the patch read around the target point. */
    private static final int RADIUS = 2;

    private boolean pending;
    private float u;
    private float v;
    private Consumer<Float> callback;

    private final Matrix4f projection = new Matrix4f();
    private boolean hasProjection;

    /**
     * Request a depth read at normalized viewport coordinates (0..1, origin
     * top-left). The callback runs after the next world render with the
     * along-view-axis distance from the camera in blocks, or {@code null} when
     * the point hit no geometry (sky / far plane).
     */
    public void request(float u, float v, Consumer<Float> callback)
    {
        this.u = u;
        this.v = v;
        this.callback = callback;
        this.pending = true;
        this.hasProjection = false;
    }

    /**
     * Store the world projection for a pending read. Fed from the Fabric world
     * render context, so it works under Sodium and Iris (both bypass vanilla's
     * chunk-layer rendering, where reading {@code RenderSystem}'s projection
     * would be unreliable). A cheap no-op unless a read is pending.
     */
    public void snapshotProjection(Matrix4f projection)
    {
        if (this.pending)
        {
            this.projection.set(projection);
            this.hasProjection = true;
        }
    }

    /**
     * Fulfill a pending read. Call once the world has finished rendering for the
     * frame, while its framebuffer is still bound.
     */
    public void fulfill()
    {
        if (!this.pending)
        {
            return;
        }

        Consumer<Float> callback = this.callback;

        this.pending = false;
        this.callback = null;

        if (callback == null)
        {
            return;
        }

        if (!this.hasProjection)
        {
            LOGGER.warn("BBS depth pick: no world projection was captured this frame");
            callback.accept(null);

            return;
        }

        callback.accept(this.read());
    }

    private Float read()
    {
        Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();

        if (framebuffer == null)
        {
            LOGGER.warn("BBS depth pick: no framebuffer");

            return null;
        }

        int w = framebuffer.textureWidth;
        int h = framebuffer.textureHeight;

        if (w <= 0 || h <= 0)
        {
            LOGGER.warn("BBS depth pick: framebuffer has no size ({}x{})", w, h);

            return null;
        }

        int px = Math.round(this.u * (w - 1));
        /* glReadPixels' origin is bottom-left, viewport coordinates are top-left */
        int py = (h - 1) - Math.round(this.v * (h - 1));

        int x0 = clamp(px - RADIUS, 0, w - 1);
        int y0 = clamp(py - RADIUS, 0, h - 1);
        int x1 = clamp(px + RADIUS, 0, w - 1);
        int y1 = clamp(py + RADIUS, 0, h - 1);
        int rw = x1 - x0 + 1;
        int rh = y1 - y0 + 1;

        float depth;
        int previous = GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);

        try (MemoryStack stack = MemoryStack.stackPush())
        {
            FloatBuffer buffer = stack.mallocFloat(rw * rh);

            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, framebuffer.fbo);
            GL11.glReadPixels(x0, y0, rw, rh, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, buffer);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previous);

            depth = pickDepth(buffer, rw, rh, px - x0, py - y0);
        }

        /* Nothing but sky / the far plane across the whole patch */
        if (depth >= 1F)
        {
            LOGGER.warn("BBS depth pick: nothing but sky at ({}, {}) in {}x{} (fbo {})", px, py, w, h, framebuffer.fbo);

            return null;
        }

        float distance = this.toDistance(depth);

        LOGGER.info("BBS depth pick: depth {} at ({}, {}) in {}x{} -> {} blocks", depth, px, py, w, h, distance);

        return distance;
    }

    /**
     * Prefer the exact center texel when it is real geometry; otherwise fall back
     * to the nearest (smallest depth) non-sky texel in the patch, so a one-pixel
     * gap right at the center doesn't defeat the pick.
     */
    private static float pickDepth(FloatBuffer buffer, int rw, int rh, int cx, int cy)
    {
        float center = buffer.get(cy * rw + cx);

        if (center < 1F)
        {
            return center;
        }

        float nearest = 1F;

        for (int i = 0, c = rw * rh; i < c; i++)
        {
            float d = buffer.get(i);

            if (d < nearest)
            {
                nearest = d;
            }
        }

        return nearest;
    }

    /**
     * Unproject a window-space depth [0, 1] at (u, v) into the along-view-axis
     * distance from the camera, in blocks. Only the projection is needed — the
     * unprojected point is already camera-relative (eye space), which is exactly
     * the reference distance the dolly-zoom's focus expects.
     */
    private float toDistance(float depth)
    {
        float ndcX = 2F * this.u - 1F;
        float ndcY = 1F - 2F * this.v;
        /* Standard GL depth mapping [0,1] -> NDC [-1,1]; vanilla doesn't use reversed-Z */
        float ndcZ = 2F * depth - 1F;

        Vector4f point = new Vector4f(ndcX, ndcY, ndcZ, 1F);

        new Matrix4f(this.projection).invert().transform(point);

        if (point.w == 0F)
        {
            return 0F;
        }

        /* Eye space looks down -Z, so the distance in front of the camera is -z */
        return -(point.z / point.w);
    }

    private static int clamp(int value, int min, int max)
    {
        return Math.max(min, Math.min(max, value));
    }
}
