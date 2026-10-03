package mchorse.bbs_mod.graphics.texture;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.backend.opengl.GlSampler;
import com.mojang.renderpearl.backend.opengl.GlStateManager;
import com.mojang.renderpearl.backend.opengl.GlTexture;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

public final class OpenGLTextures
{
    public static int getId(GpuTexture texture)
    {
        if (texture instanceof GlTexture glTexture)
        {
            return glTexture.glId();
        }

        throw new IllegalStateException("BBS texture operations require the OpenGL backend");
    }

    public static void generateMipmap(GpuTexture texture)
    {
        RenderSystem.assertOnRenderThread();

        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

        try
        {
            GlStateManager._bindTexture(getId(texture));

            int base = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL);
            int last = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL);

            try
            {
                GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
                GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, texture.getMipLevels() - 1);
                GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
            }
            finally
            {
                GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, base);
                GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, last);
            }
        }
        finally
        {
            GlStateManager._bindTexture(previous);
        }
    }

    public static void configureSampler(GpuSampler sampler, TextureFilter filter, boolean mipmap, TextureWrap wrapS, TextureWrap wrapT)
    {
        if (!(sampler instanceof GlSampler glSampler))
        {
            throw new IllegalStateException("BBS texture sampling requires the OpenGL backend");
        }

        int minFilter = mipmap ? (filter.isLinear() ? GL11.GL_LINEAR_MIPMAP_NEAREST : GL11.GL_NEAREST_MIPMAP_NEAREST) : filter.gl;

        GL33.glSamplerParameteri(glSampler.getId(), GL11.GL_TEXTURE_MIN_FILTER, minFilter);
        GL33.glSamplerParameteri(glSampler.getId(), GL11.GL_TEXTURE_WRAP_S, wrapS.gl);
        GL33.glSamplerParameteri(glSampler.getId(), GL11.GL_TEXTURE_WRAP_T, wrapT.gl);
    }

    public static ByteBuffer readRGBA(GpuTexture texture)
    {
        RenderSystem.assertOnRenderThread();

        ByteBuffer pixels = MemoryUtil.memAlloc(Math.multiplyExact(Math.multiplyExact(texture.getWidth(0), texture.getHeight(0)), 4));
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int packBuffer = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
        int alignment = GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT);
        int rowLength = GL11.glGetInteger(GL11.GL_PACK_ROW_LENGTH);
        int skipRows = GL11.glGetInteger(GL11.GL_PACK_SKIP_ROWS);
        int skipPixels = GL11.glGetInteger(GL11.GL_PACK_SKIP_PIXELS);
        int imageHeight = GL11.glGetInteger(GL12.GL_PACK_IMAGE_HEIGHT);
        int skipImages = GL11.glGetInteger(GL12.GL_PACK_SKIP_IMAGES);

        try
        {
            GlStateManager._bindTexture(getId(texture));
            GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_ALIGNMENT, 1);
            GlStateManager._pixelStore(GL11.GL_PACK_ROW_LENGTH, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_ROWS, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_PIXELS, 0);
            GlStateManager._pixelStore(GL12.GL_PACK_IMAGE_HEIGHT, 0);
            GlStateManager._pixelStore(GL12.GL_PACK_SKIP_IMAGES, 0);
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);

            return pixels;
        }
        catch (RuntimeException | Error e)
        {
            MemoryUtil.memFree(pixels);

            throw e;
        }
        finally
        {
            GlStateManager._pixelStore(GL11.GL_PACK_ALIGNMENT, alignment);
            GlStateManager._pixelStore(GL11.GL_PACK_ROW_LENGTH, rowLength);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_ROWS, skipRows);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_PIXELS, skipPixels);
            GlStateManager._pixelStore(GL12.GL_PACK_IMAGE_HEIGHT, imageHeight);
            GlStateManager._pixelStore(GL12.GL_PACK_SKIP_IMAGES, skipImages);
            GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, packBuffer);
            GlStateManager._bindTexture(previous);
        }
    }

    public static void readBGR(GpuTexture texture, int packBuffer, ByteBuffer pixels)
    {
        RenderSystem.assertOnRenderThread();

        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int previousBuffer = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
        int alignment = GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT);
        int rowLength = GL11.glGetInteger(GL11.GL_PACK_ROW_LENGTH);
        int skipRows = GL11.glGetInteger(GL11.GL_PACK_SKIP_ROWS);
        int skipPixels = GL11.glGetInteger(GL11.GL_PACK_SKIP_PIXELS);
        int imageHeight = GL11.glGetInteger(GL12.GL_PACK_IMAGE_HEIGHT);
        int skipImages = GL11.glGetInteger(GL12.GL_PACK_SKIP_IMAGES);

        try
        {
            GlStateManager._bindTexture(getId(texture));
            GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, packBuffer);
            GlStateManager._pixelStore(GL11.GL_PACK_ALIGNMENT, 1);
            GlStateManager._pixelStore(GL11.GL_PACK_ROW_LENGTH, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_ROWS, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_PIXELS, 0);
            GlStateManager._pixelStore(GL12.GL_PACK_IMAGE_HEIGHT, 0);
            GlStateManager._pixelStore(GL12.GL_PACK_SKIP_IMAGES, 0);

            if (packBuffer == 0)
            {
                GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL12.GL_BGR, GL11.GL_UNSIGNED_BYTE, pixels);
            }
            else
            {
                GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL12.GL_BGR, GL11.GL_UNSIGNED_BYTE, 0L);
            }
        }
        finally
        {
            GlStateManager._pixelStore(GL11.GL_PACK_ALIGNMENT, alignment);
            GlStateManager._pixelStore(GL11.GL_PACK_ROW_LENGTH, rowLength);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_ROWS, skipRows);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_PIXELS, skipPixels);
            GlStateManager._pixelStore(GL12.GL_PACK_IMAGE_HEIGHT, imageHeight);
            GlStateManager._pixelStore(GL12.GL_PACK_SKIP_IMAGES, skipImages);
            GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, previousBuffer);
            GlStateManager._bindTexture(previousTexture);
        }
    }

    public static void readDepth(GpuTexture texture, int x, int y, int width, int height, FloatBuffer pixels)
    {
        RenderSystem.assertOnRenderThread();

        if (!texture.getFormat().hasDepthAspect() || x < 0 || y < 0 || width < 1 || height < 1 || x + width > texture.getWidth(0) || y + height > texture.getHeight(0) || pixels.remaining() < Math.multiplyExact(width, height))
        {
            throw new IllegalArgumentException("Invalid depth readback region");
        }

        readPixels(texture, x, y, width, height, true, GL11.GL_FLOAT, MemoryUtil.memAddress(pixels));
    }

    public static void readColor(GpuTexture texture, int x, int y, int width, int height, FloatBuffer pixels)
    {
        RenderSystem.assertOnRenderThread();

        if (texture.getFormat().hasDepthAspect() || x < 0 || y < 0 || width < 1 || height < 1 || x + width > texture.getWidth(0) || y + height > texture.getHeight(0) || pixels.remaining() < Math.multiplyExact(Math.multiplyExact(width, height), 4))
        {
            throw new IllegalArgumentException("Invalid color readback region");
        }

        readPixels(texture, x, y, width, height, false, GL11.GL_FLOAT, MemoryUtil.memAddress(pixels));
    }

    public static int readColor(GpuTexture texture, int x, int y)
    {
        RenderSystem.assertOnRenderThread();

        if (texture.getFormat().hasDepthAspect() || x < 0 || y < 0 || x >= texture.getWidth(0) || y >= texture.getHeight(0))
        {
            throw new IllegalArgumentException("Invalid color readback position");
        }

        try (MemoryStack stack = MemoryStack.stackPush())
        {
            ByteBuffer pixel = stack.malloc(4);

            readPixels(texture, x, y, 1, 1, false, GL11.GL_UNSIGNED_BYTE, MemoryUtil.memAddress(pixel));

            return (Byte.toUnsignedInt(pixel.get(3)) << 24) | (Byte.toUnsignedInt(pixel.get(0)) << 16) | (Byte.toUnsignedInt(pixel.get(1)) << 8) | Byte.toUnsignedInt(pixel.get(2));
        }
    }

    private static void readPixels(GpuTexture texture, int x, int y, int width, int height, boolean depth, int type, long address)
    {
        int previous = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int packBuffer = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
        int alignment = GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT);
        int rowLength = GL11.glGetInteger(GL11.GL_PACK_ROW_LENGTH);
        int skipRows = GL11.glGetInteger(GL11.GL_PACK_SKIP_ROWS);
        int skipPixels = GL11.glGetInteger(GL11.GL_PACK_SKIP_PIXELS);
        int swapBytes = GL11.glGetInteger(GL11.GL_PACK_SWAP_BYTES);
        int framebuffer = GlStateManager.glGenFramebuffers();

        try
        {
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, framebuffer);
            GlStateManager._glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, depth ? GL30.GL_DEPTH_ATTACHMENT : GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, getId(texture), 0);
            GL11.glReadBuffer(depth ? GL11.GL_NONE : GL30.GL_COLOR_ATTACHMENT0);
            GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_ALIGNMENT, 1);
            GlStateManager._pixelStore(GL11.GL_PACK_ROW_LENGTH, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_ROWS, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_PIXELS, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_SWAP_BYTES, 0);
            GL11.nglReadPixels(x, y, width, height, depth ? GL11.GL_DEPTH_COMPONENT : GL11.GL_RGBA, type, address);
        }
        finally
        {
            GlStateManager._pixelStore(GL11.GL_PACK_ALIGNMENT, alignment);
            GlStateManager._pixelStore(GL11.GL_PACK_ROW_LENGTH, rowLength);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_ROWS, skipRows);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_PIXELS, skipPixels);
            GlStateManager._pixelStore(GL11.GL_PACK_SWAP_BYTES, swapBytes);
            GlStateManager._glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, packBuffer);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previous);
            GlStateManager._glDeleteFramebuffers(framebuffer);
        }
    }
}
