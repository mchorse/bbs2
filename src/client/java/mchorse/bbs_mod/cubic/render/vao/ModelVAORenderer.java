package mchorse.bbs_mod.cubic.render.vao;

import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.graphics.shader.BBSShader;

public class ModelVAORenderer
{
    public static void render(BBSShader shader, IModelVAO model, PoseStack stack, float r, float g, float b, float a, int light, int overlay)
    {
        model.render(shader, stack, r, g, b, a, light, overlay);
    }
}
