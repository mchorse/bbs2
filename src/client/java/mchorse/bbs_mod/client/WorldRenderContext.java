package mchorse.bbs_mod.client;

import mchorse.bbs_mod.client.WorldCamera;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.graphics.MatrixStack;

public class WorldRenderContext
{
    private final MatrixStack matrices;
    private final float transition;

    public WorldRenderContext(MatrixStack matrices, float transition)
    {
        this.matrices = matrices;
        this.transition = transition;
    }

    public MatrixStack matrixStack()
    {
        return this.matrices;
    }

    public WorldCamera camera()
    {
        return WorldCamera.get();
    }

    public float tickDelta()
    {
        return this.transition;
    }

    public CustomVertexConsumerProvider consumers()
    {
        return FormUtilsClient.getProvider();
    }
}
