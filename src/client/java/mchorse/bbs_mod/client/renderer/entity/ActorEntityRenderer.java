package mchorse.bbs_mod.client.renderer.entity;

import net.minecraft.client.renderer.entity.RenderManager;
import mchorse.bbs_mod.graphics.OverlayTexture;
import mchorse.bbs_mod.client.WorldCamera;
import net.minecraft.util.text.TextComponentString;

import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.DepthState;
import mchorse.bbs_mod.cubic.render.vanilla.ArmorRenderer;
import mchorse.bbs_mod.entity.ActorEntity;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.utils.StringUtils;
import net.minecraft.client.Minecraft;
import mchorse.bbs_mod.graphics.vertex.VertexConsumerProvider;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import mchorse.bbs_mod.graphics.MatrixStack;
import mchorse.bbs_mod.forms.entities.EntityPose;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import mchorse.bbs_mod.graphics.RotationAxis;

public class ActorEntityRenderer extends Render<ActorEntity>
{
    public static ArmorRenderer armorRenderer;

    public ActorEntityRenderer(RenderManager manager)
    {
        super(manager);

        armorRenderer = new ArmorRenderer();
        this.shadowSize = 0.5F;
    }

    @Override
    public ResourceLocation getEntityTexture(ActorEntity entity)
    {
        return new ResourceLocation("minecraft:textures/entity/steve.png");
    }

    @Override
    public void doRender(ActorEntity livingEntity, double x, double y, double z, float yaw, float tickDelta)
    {
        if (!this.isVisible(livingEntity))
        {
            return;
        }

        MatrixStack matrices = new MatrixStack();
        int light = livingEntity.getBrightnessForRender();

        matrices.translate(x, y, z);
        matrices.push();

        float bodyYaw = livingEntity.getEntity().getRenderBodyYaw(tickDelta);
        int overlay = OverlayTexture.getUv(0F, livingEntity.hurtTime > 0 || livingEntity.deathTime > 0);

        this.setupTransforms(livingEntity, matrices, bodyYaw, tickDelta);

        try (DepthState depth = new DepthState())
        {
            RenderSystem.enableBlend();
            RenderSystem.enableDepthTest();
            FormUtilsClient.render(livingEntity.getForm(), new FormRenderingContext()
                .set(FormRenderType.ENTITY, livingEntity.getEntity(), matrices, light, overlay, tickDelta)
                .camera(WorldCamera.get()));
            RenderSystem.disableBlend();

            matrices.pop();

            super.doRender(livingEntity, x, y, z, yaw, tickDelta);

            String nameTag = livingEntity.getNameTag();

            if (!nameTag.isEmpty())
            {
                RenderSystem.enableDepthTest();
                BaseFilmController.renderNameTag(
                    livingEntity.getEntity(),
                    new TextComponentString(StringUtils.processColoredText(nameTag)),
                    matrices,
                    FormUtilsClient.getProvider(),
                    light
                );
            }
        }
    }

    protected boolean isVisible(ActorEntity entity)
    {
        return !entity.isInvisible();
    }

    protected void setupTransforms(ActorEntity entity, MatrixStack matrices, float bodyYaw, float tickDelta)
    {
        if (!entity.isPlayerSleeping())
        {
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
        }

        if (entity.deathTime > 0)
        {
            float deathAngle = (entity.deathTime + tickDelta - 1F) / 20F * 1.6F;

            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(Math.min(MathHelper.sqrt(deathAngle), 1F) * 90F));
        }
    }
}
