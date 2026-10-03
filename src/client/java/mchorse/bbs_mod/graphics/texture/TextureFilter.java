package mchorse.bbs_mod.graphics.texture;

import com.mojang.renderpearl.backend.opengl.GlConst;
import com.mojang.renderpearl.api.textures.FilterMode;

public enum TextureFilter
{
    NEAREST(FilterMode.NEAREST, GlConst.GL_NEAREST),
    LINEAR(FilterMode.LINEAR, GlConst.GL_LINEAR);

    public final FilterMode mode;
    public final int gl;

    private TextureFilter(FilterMode mode, int gl)
    {
        this.mode = mode;
        this.gl = gl;
    }

    public boolean isLinear()
    {
        return this == LINEAR;
    }
}
