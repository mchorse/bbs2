package mchorse.bbs_mod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;

public record BBSWorldRenderContext(PoseStack matrixStack, Camera camera, float tickDelta)
{}
