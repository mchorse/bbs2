package mchorse.bbs_mod.graphics;

import org.lwjgl.opengl.GL11;

import org.apache.logging.log4j.LogManager;
import mchorse.bbs_mod.utils.MathUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.shader.Framebuffer;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import mchorse.bbs_mod.utils.NativeBufferStack;
import mchorse.bbs_mod.utils.NativeBuffers;
import org.apache.logging.log4j.Logger;

import java.nio.FloatBuffer;
import java.util.function.Consumer;

public class DepthPicker
{
    public static final DepthPicker INSTANCE = new DepthPicker();

    private static final Logger LOGGER = LogManager.getLogger("BBS");
    private static final int RADIUS = 2;

    private boolean pending;
    private float u;
    private float v;
    private Consumer<Float> callback;

    private final Matrix4f projection = new Matrix4f();
    private boolean hasProjection;

    public void request(float u, float v, Consumer<Float> callback)
    {
        this.u = u;
        this.v = v;
        this.callback = callback;
        this.pending = true;
        this.hasProjection = false;
    }

    public void snapshotProjection(Matrix4f projection)
    {
        if (this.pending)
        {
            this.projection.set(projection);
            this.hasProjection = true;
        }
    }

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
        Framebuffer framebuffer = Minecraft.getMinecraft().getFramebuffer();

        if (framebuffer == null)
        {
            LOGGER.warn("BBS depth pick: no framebuffer");

            return null;
        }

        int w = framebuffer.framebufferTextureWidth;
        int h = framebuffer.framebufferTextureHeight;

        if (w <= 0 || h <= 0)
        {
            LOGGER.warn("BBS depth pick: framebuffer has no size ({}x{})", w, h);

            return null;
        }

        int px = Math.round(this.u * (w - 1));
        int py = (h - 1) - Math.round(this.v * (h - 1));

        int x0 = MathUtils.clamp(px - RADIUS, 0, w - 1);
        int y0 = MathUtils.clamp(py - RADIUS, 0, h - 1);
        int x1 = MathUtils.clamp(px + RADIUS, 0, w - 1);
        int y1 = MathUtils.clamp(py + RADIUS, 0, h - 1);
        int rw = x1 - x0 + 1;
        int rh = y1 - y0 + 1;

        float depth;
        int previous = RenderStates.getReadFramebufferBinding();

        try (NativeBufferStack stack = NativeBufferStack.stackPush())
        {
            FloatBuffer buffer = stack.mallocFloat(rw * rh);

            RenderStates.bindReadFramebuffer(framebuffer.framebufferObject);
            RenderStates.readPixels(x0, y0, rw, rh, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, NativeBuffers.memAddress(buffer));
            RenderStates.bindReadFramebuffer(previous);

            depth = pickDepth(buffer, rw, rh, px - x0, py - y0);
        }

        /* Nothing but sky / the far plane across the whole patch */
        if (depth >= 1F)
        {
            LOGGER.warn("BBS depth pick: nothing but sky at ({}, {}) in {}x{} (fbo {})", px, py, w, h, framebuffer.framebufferObject);

            return null;
        }

        float distance = this.toDistance(depth);

        LOGGER.info("BBS depth pick: depth {} at ({}, {}) in {}x{} -> {} blocks", depth, px, py, w, h, distance);

        return distance;
    }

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
}
