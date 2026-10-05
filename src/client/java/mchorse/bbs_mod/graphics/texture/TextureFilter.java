package mchorse.bbs_mod.graphics.texture;

import org.lwjgl.opengl.GL11;


public enum TextureFilter
{
    NEAREST(GL11.GL_NEAREST),
    LINEAR(GL11.GL_LINEAR);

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
