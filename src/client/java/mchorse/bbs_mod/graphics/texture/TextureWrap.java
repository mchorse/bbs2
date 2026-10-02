package mchorse.bbs_mod.graphics.texture;

import com.mojang.renderpearl.backend.opengl.GlConst;
import org.lwjgl.opengl.GL13;

public enum TextureWrap
{
    CLAMP_TO_EDGE(GlConst.GL_CLAMP_TO_EDGE),
    CLAMP_TO_BORDER(GL13.GL_CLAMP_TO_BORDER);

    public final int gl;

    private TextureWrap(int gl)
    {
        this.gl = gl;
    }
}
