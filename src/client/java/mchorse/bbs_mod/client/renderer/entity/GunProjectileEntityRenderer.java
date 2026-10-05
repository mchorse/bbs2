package mchorse.bbs_mod.client.renderer.entity;

import mchorse.bbs_mod.client.WorldCamera;
import mchorse.bbs_mod.utils.MathUtils;

import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.DepthState;
import mchorse.bbs_mod.entity.GunProjectileEntity;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.items.GunProperties;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import net.minecraft.client.Minecraft;
import mchorse.bbs_mod.graphics.OverlayTexture;
import mchorse.bbs_mod.graphics.vertex.VertexConsumerProvider;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import mchorse.bbs_mod.graphics.MatrixStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import mchorse.bbs_mod.graphics.RotationAxis;

public class GunProjectileEntityRenderer extends Render<GunProjectileEntity>
{
    public GunProjectileEntityRenderer(RenderManager ctx)
    {
        super(ctx);
    }

    @Override
    public ResourceLocation getEntityTexture(GunProjectileEntity entity)
    {
        return new ResourceLocation("minecraft:textures/entity/steve.png");
    }

    @Override
    public void doRender(GunProjectileEntity projectile, double x, double y, double z, float yaw, float tickDelta)
    {
        MatrixStack matrices = new MatrixStack();
        int light = projectile.getBrightnessForRender();

        matrices.translate(x, y, z);
        matrices.push();

        GunProperties properties = projectile.getProperties();
        int out = properties.lifeSpan - 2;

        float bodyYaw = MathUtils.lerpAngleDegrees(tickDelta, projectile.prevRotationYaw, projectile.rotationYaw);
        float pitch = MathUtils.lerpAngleDegrees(tickDelta, projectile.prevRotationPitch, projectile.rotationPitch);
        float scale = Lerps.envelope(projectile.ticksExisted + tickDelta, 0, properties.fadeIn, out - properties.fadeOut, out);

        if (properties.yaw) matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(bodyYaw));
        if (properties.pitch) matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-pitch));
        matrices.scale(scale, scale, scale);
        MatrixStackUtils.applyTransform(matrices, properties.projectileTransform);

        try (DepthState depth = new DepthState())
        {
            RenderSystem.enableDepthTest();
            FormUtilsClient.render(projectile.getForm(), new FormRenderingContext()
                .set(FormRenderType.ENTITY, projectile.getEntity(), matrices, light, OverlayTexture.DEFAULT_UV, tickDelta)
                .camera(WorldCamera.get()));
        }

        matrices.pop();

        super.doRender(projectile, x, y, z, yaw, tickDelta);
    }
}
