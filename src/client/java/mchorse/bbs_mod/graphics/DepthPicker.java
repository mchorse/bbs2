package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.graphics.texture.OpenGLTextures;
import com.mojang.logging.LogUtils;
import mchorse.bbs_mod.utils.MathUtils;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;

import java.nio.FloatBuffer;
import java.util.function.Consumer;

public class DepthPicker
{
    public static final DepthPicker INSTANCE = new DepthPicker();

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int RADIUS = 2;

    private boolean pending;
    private float u;
    private float v;
    private Consumer<Float> callback;

    private final Matrix4f projection = new Matrix4f();
    private boolean hasProjection;
    private boolean zeroToOne;

    private static float pickDepth(FloatBuffer buffer, int rw, int rh, int cx, int cy)
    {
        float center = buffer.get(cy * rw + cx);

        if (Float.isFinite(center) && center > 0F && center <= 1F)
        {
            return center;
        }

        float nearest = 0F;

        for (int i = 0, c = rw * rh; i < c; i++)
        {
            float d = buffer.get(i);

            if (Float.isFinite(d) && d > nearest && d <= 1F)
            {
                nearest = d;
            }
        }

        return nearest;
    }

    public void request(float u, float v, Consumer<Float> callback)
    {
        this.u = MathUtils.clamp(u, 0F, 1F);
        this.v = MathUtils.clamp(v, 0F, 1F);
        this.callback = callback;
        this.pending = true;
        this.hasProjection = false;
    }

    public void snapshotProjection(Matrix4f projection)
    {
        if (this.pending)
        {
            this.projection.set(projection);
            this.zeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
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
        RenderTarget framebuffer = Minecraft.getInstance().gameRenderer.mainRenderTarget();

        if (framebuffer == null || framebuffer.getDepthTexture() == null || !Float.isFinite(this.u) || !Float.isFinite(this.v))
        {
            LOGGER.warn("BBS depth pick: no framebuffer");

            return null;
        }

        int w = framebuffer.width;
        int h = framebuffer.height;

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

        try (MemoryStack stack = MemoryStack.stackPush())
        {
            FloatBuffer buffer = stack.mallocFloat(rw * rh);

            OpenGLTextures.readDepth(framebuffer.getDepthTexture(), x0, y0, rw, rh, buffer);

            depth = pickDepth(buffer, rw, rh, px - x0, py - y0);
        }

        /* Nothing but sky / the far plane across the whole patch */
        if (depth <= 0F)
        {
            LOGGER.warn("BBS depth pick: nothing but sky at ({}, {}) in {}x{}", px, py, w, h);

            return null;
        }

        Float distance = this.toDistance(depth);

        LOGGER.info("BBS depth pick: depth {} at ({}, {}) in {}x{} -> {} blocks", depth, px, py, w, h, distance);

        return distance;
    }

    private Float toDistance(float depth)
    {
        float ndcX = 2F * this.u - 1F;
        float ndcY = 1F - 2F * this.v;
        float ndcZ = this.zeroToOne ? depth : 2F * depth - 1F;

        Vector4f point = new Vector4f(ndcX, ndcY, ndcZ, 1F);

        new Matrix4f(this.projection).invert().transform(point);

        if (point.w == 0F)
        {
            return null;
        }

        /* Eye space looks down -Z, so the distance in front of the camera is -z */
        float distance = -(point.z / point.w);

        return Float.isFinite(distance) && distance > 0F ? distance : null;
    }
}
