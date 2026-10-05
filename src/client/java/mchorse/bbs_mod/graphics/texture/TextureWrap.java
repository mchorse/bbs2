package mchorse.bbs_mod.graphics.texture;

import org.lwjgl.opengl.GL12;

import org.lwjgl.opengl.GL13;

public enum TextureWrap
{
    CLAMP_TO_EDGE(GL12.GL_CLAMP_TO_EDGE),
    CLAMP_TO_BORDER(GL13.GL_CLAMP_TO_BORDER);

    public final int gl;

    private TextureWrap(int gl)
    {
        this.gl = gl;
    }
}
