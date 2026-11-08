package mchorse.bbs_mod.graphics.texture;

import com.mojang.blaze3d.platform.GlConst;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

public enum TextureFormat
{
    RGBA_U8(GlConst.GL_RGBA8, GlConst.GL_RGBA, GlConst.GL_UNSIGNED_BYTE, GlConst.GL_COLOR_ATTACHMENT0),
    RGB_U8(GL11.GL_RGB8, GlConst.GL_RGB, GlConst.GL_UNSIGNED_BYTE, GlConst.GL_COLOR_ATTACHMENT0),
    R_U8(GL30.GL_R8, GL11.GL_RED, GlConst.GL_UNSIGNED_BYTE, GlConst.GL_COLOR_ATTACHMENT0),
    RGBA_F16(GL30.GL_RGBA16F, GlConst.GL_RGBA, GlConst.GL_FLOAT, GlConst.GL_COLOR_ATTACHMENT0),
    RGBA_F32(GL30.GL_RGBA32F, GlConst.GL_RGBA, GlConst.GL_FLOAT, GlConst.GL_COLOR_ATTACHMENT0),
    DEPTH_F24(GlConst.GL_DEPTH_COMPONENT24, GlConst.GL_DEPTH_COMPONENT, GlConst.GL_FLOAT, GlConst.GL_DEPTH_ATTACHMENT);

    public final int internal;
    public final int format;
    public final int type;
    public final int attachment;

    private TextureFormat(int internal, int format, int type, int attachment)
    {
        this.internal = internal;
        this.format = format;
        this.type = type;
        this.attachment = attachment;
    }

    public boolean isDepth()
    {
        return this.format == GlConst.GL_DEPTH_COMPONENT;
    }

    public boolean isColor()
    {
        return this.attachment == GlConst.GL_COLOR_ATTACHMENT0;
    }
}
