package mchorse.bbs_mod.graphics;

import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.utils.NativeBuffers;
import mchorse.bbs_mod.utils.NativeBufferStack;
import org.lwjgl.opengl.GL15;
import org.lwjgl.BufferUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

public class RenderStates
{
    public static void upload(int target, float[] values, int usage)
    {
        try (NativeBufferStack stack = NativeBufferStack.stackPush())
        {
            FloatBuffer buffer = stack.mallocFloat(values.length);

            buffer.put(values);
            buffer.flip();
            GL15.glBufferData(target, buffer, usage);
        }
    }

    public static void upload(int target, int[] values, int usage)
    {
        try (NativeBufferStack stack = NativeBufferStack.stackPush())
        {
            IntBuffer buffer = stack.mallocInt(values.length);

            buffer.put(values);
            buffer.flip();
            GL15.glBufferData(target, buffer, usage);
        }
    }

    public static float[] middleTextureCoordinates(float[] coordinates)
    {
        float[] middle = new float[coordinates.length];

        for (int i = 0; i + 5 < coordinates.length; i += 6)
        {
            float u = (coordinates[i] + coordinates[i + 2] + coordinates[i + 4]) / 3F;
            float v = (coordinates[i + 1] + coordinates[i + 3] + coordinates[i + 5]) / 3F;

            for (int vertex = 0; vertex < 3; vertex++)
            {
                middle[i + vertex * 2] = u;
                middle[i + vertex * 2 + 1] = v;
            }
        }

        return middle;
    }

    public static void depthAlways()
    {
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
    }

    public static void depthLequal()
    {
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
    }

    public static void depthLess()
    {
        RenderSystem.depthFunc(GL11.GL_LESS);
    }

    /**
     * OptiFine renders the whole shadow pass without face culling, and shader
     * packs bias their shadow maps against that
     */
    public static void cullBlockFaces()
    {
        if (BBSRendering.isShadowPass())
        {
            GlStateManager.disableCull();
        }
        else
        {
            GlStateManager.enableCull();
        }
    }

    public static void clearColor()
    {
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.IS_RUNNING_ON_MAC);
    }

    public static void clearDepth()
    {
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.IS_RUNNING_ON_MAC);
    }

    public static void clearColorDepth()
    {
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.IS_RUNNING_ON_MAC);
    }

    /**
     * Clear the bound framebuffer to transparent black and far depth without using the GL clear values.
     * OptiFine sets those with raw GL calls behind GlStateManager's cache, so a cached clearColor()
     * can be skipped and the clear then fills with the shader pack's opaque sky color
     */
    public static void clearTransparent()
    {
        try (NativeBufferStack stack = NativeBufferStack.stackPush())
        {
            FloatBuffer color = stack.mallocFloat(4);
            /* LWJGL 2 demands 4 elements for every buffer type, depth reads only the first */
            FloatBuffer depth = stack.mallocFloat(4);

            color.put(0F).put(0F).put(0F).put(0F).flip();
            depth.put(1F).put(0F).put(0F).put(0F).flip();

            GL30.glClearBuffer(GL11.GL_COLOR, 0, color);
            GL30.glClearBuffer(GL11.GL_DEPTH, 0, depth);
        }
    }

    public static int getReadFramebufferBinding()
    {
        return GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
    }

    public static void bindReadFramebuffer(int fbo)
    {
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fbo);
    }

    public static void bindDrawFramebuffer(int fbo)
    {
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, fbo);
    }

    public static void readPixels(int x, int y, int width, int height, int format, int type, long address)
    {
        GL11.glReadPixels(x, y, width, height, format, type, NativeBuffers.memByteBuffer(address, pixelBytes(width, height, format, type)));
    }

    public static void getTexImage(int format, int type, long address)
    {
        int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);

        GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, format, type, NativeBuffers.memByteBuffer(address, pixelBytes(width, height, format, type)));
    }

    private static int pixelBytes(int width, int height, int format, int type)
    {
        int channels = format == GL11.GL_RGBA || format == GL12.GL_BGRA ? 4 : format == GL11.GL_RGB ? 3 : 1;
        int bytes = type == GL11.GL_FLOAT || type == GL11.GL_UNSIGNED_INT ? 4 : type == GL11.GL_UNSIGNED_SHORT ? 2 : 1;

        return Math.multiplyExact(Math.multiplyExact(width, height), channels * bytes);
    }

    public static void getIntegers(int parameter, int[] values)
    {
        IntBuffer buffer = BufferUtils.createIntBuffer(Math.max(16, values.length));

        GL11.glGetInteger(parameter, buffer);
        buffer.get(values);
    }

    public static void getFloats(int parameter, float[] values)
    {
        FloatBuffer buffer = BufferUtils.createFloatBuffer(Math.max(16, values.length));

        GL11.glGetFloat(parameter, buffer);
        buffer.get(values);
    }
}
