package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

public class RenderStates
{
    public static void depthAlways()
    {
        RenderSystem.depthFunc(GlConst.GL_ALWAYS);
    }

    public static void depthLequal()
    {
        RenderSystem.depthFunc(GlConst.GL_LEQUAL);
    }

    public static void depthLess()
    {
        RenderSystem.depthFunc(GL11.GL_LESS);
    }

    public static void clearColor()
    {
        RenderSystem.clear(GlConst.GL_COLOR_BUFFER_BIT, MinecraftClient.IS_SYSTEM_MAC);
    }

    public static void clearDepth()
    {
        RenderSystem.clear(GlConst.GL_DEPTH_BUFFER_BIT, MinecraftClient.IS_SYSTEM_MAC);
    }

    public static void clearColorDepth()
    {
        RenderSystem.clear(GlConst.GL_COLOR_BUFFER_BIT | GlConst.GL_DEPTH_BUFFER_BIT, MinecraftClient.IS_SYSTEM_MAC);
    }

    public static int getReadFramebufferBinding()
    {
        return GlStateManager._getInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
    }

    public static void bindReadFramebuffer(int fbo)
    {
        GlStateManager._glBindFramebuffer(GlConst.GL_READ_FRAMEBUFFER, fbo);
    }

    public static void bindDrawFramebuffer(int fbo)
    {
        GlStateManager._glBindFramebuffer(GlConst.GL_DRAW_FRAMEBUFFER, fbo);
    }

    public static void readPixels(int x, int y, int width, int height, int format, int type, long address)
    {
        GlStateManager._readPixels(x, y, width, height, format, type, address);
    }

    public static void getTexImage(int format, int type, long address)
    {
        GlStateManager._getTexImage(GlConst.GL_TEXTURE_2D, 0, format, type, address);
    }
}
