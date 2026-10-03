package mchorse.bbs_mod.cubic.render.vao;

import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.graphics.shader.BBSShader;

public interface IModelVAO
{
    public void render(BBSShader shader, PoseStack stack, float r, float g, float b, float a, int light, int overlay);
}
