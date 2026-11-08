package mchorse.bbs_mod.graphics.texture;

import com.mojang.renderpearl.backend.opengl.GlConst;
import com.mojang.renderpearl.api.GpuFormat;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

public enum TextureFormat
{
    RGBA_U8(GpuFormat.RGBA8_UNORM, GlConst.GL_RGBA8, GlConst.GL_RGBA, GlConst.GL_UNSIGNED_BYTE, GlConst.GL_COLOR_ATTACHMENT0),
    R_U8(GpuFormat.R8_UNORM, GL30.GL_R8, GL11.GL_RED, GlConst.GL_UNSIGNED_BYTE, GlConst.GL_COLOR_ATTACHMENT0),
    RGBA_F16(GpuFormat.RGBA16_FLOAT, GL30.GL_RGBA16F, GlConst.GL_RGBA, GlConst.GL_FLOAT, GlConst.GL_COLOR_ATTACHMENT0),
    RGBA_F32(GpuFormat.RGBA32_FLOAT, GL30.GL_RGBA32F, GlConst.GL_RGBA, GlConst.GL_FLOAT, GlConst.GL_COLOR_ATTACHMENT0),
    DEPTH_F24(GpuFormat.D32_FLOAT, GL30.GL_DEPTH_COMPONENT32F, GlConst.GL_DEPTH_COMPONENT, GlConst.GL_FLOAT, GlConst.GL_DEPTH_ATTACHMENT),
    DEPTH_STENCIL(GpuFormat.D32_FLOAT_S8_UINT, GL30.GL_DEPTH32F_STENCIL8, GL30.GL_DEPTH_STENCIL, GL30.GL_FLOAT_32_UNSIGNED_INT_24_8_REV, GL30.GL_DEPTH_STENCIL_ATTACHMENT);

    public final GpuFormat gpu;
    public final int internal;
    public final int format;
    public final int type;
    public final int attachment;

    private TextureFormat(GpuFormat gpu, int internal, int format, int type, int attachment)
    {
        this.gpu = gpu;
        this.internal = internal;
        this.format = format;
        this.type = type;
        this.attachment = attachment;
    }

    public boolean isDepth()
    {
        return this.gpu.hasDepthAspect();
    }

    public boolean isColor()
    {
        return this.attachment == GlConst.GL_COLOR_ATTACHMENT0;
    }
}
