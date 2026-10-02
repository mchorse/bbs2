package mchorse.bbs_mod.graphics.texture;

import com.mojang.renderpearl.backend.opengl.GlConst;

public enum TextureFilter
{
    NEAREST(GlConst.GL_NEAREST),
    LINEAR(GlConst.GL_LINEAR);

    public final int gl;

    private TextureFilter(int gl)
    {
        this.gl = gl;
    }

    public boolean isLinear()
    {
        return this == LINEAR;
    }
}
