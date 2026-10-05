package mchorse.bbs_mod.graphics;

import org.lwjgl.opengl.GL11;

public class DepthState implements AutoCloseable
{
    private final boolean enabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
    private final boolean mask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
    private final int function = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);

    @Override
    public void close()
    {
        if (this.enabled) RenderSystem.enableDepthTest();
        else RenderSystem.disableDepthTest();

        RenderSystem.depthMask(this.mask);
        RenderSystem.depthFunc(this.function);
    }
}
