package mchorse.bbs_mod.graphics;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

public class AlphaState implements AutoCloseable
{
    private final boolean enabled = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
    private final int function = GL11.glGetInteger(GL11.GL_ALPHA_TEST_FUNC);
    private final float reference = GL11.glGetFloat(GL11.GL_ALPHA_TEST_REF);

    @Override
    public void close()
    {
        if (this.enabled) GlStateManager.enableAlpha();
        else GlStateManager.disableAlpha();

        GlStateManager.alphaFunc(this.function, this.reference);
    }
}
