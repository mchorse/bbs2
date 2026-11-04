package mchorse.bbs_mod.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mchorse.bbs_mod.cubic.render.vanilla.ArmorRenderer;
import mchorse.bbs_mod.entity.ActorEntity;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.utils.StringUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import mchorse.bbs_mod.client.BBSWorldRendering;
import mchorse.bbs_mod.graphics.BBSScene;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Pose;

public class ActorEntityRenderer extends EntityRenderer<ActorEntity, ActorEntityRenderer.State>
{
    public static ArmorRenderer armorRenderer;
    public static BBSShadowRenderer shadowRenderer;

    public ActorEntityRenderer(EntityRendererProvider.Context ctx)
    {
        super(ctx);

        armorRenderer = new ArmorRenderer(ctx);
        shadowRenderer = new BBSShadowRenderer(ctx);

        this.shadowRadius = 0.5F;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(ActorEntity entity, State state, float tickDelta)
    {
        super.extractRenderState(entity, state, tickDelta);

        state.form = entity.isInvisible() ? BBSScene.EMPTY : BBSScene.capture(state.x, state.y, state.z, (PoseStack matrices) ->
        {
            this.setupTransforms(entity, matrices, entity.getEntity().getRenderBodyYaw(tickDelta), tickDelta);

            int overlay = OverlayTexture.pack(0F, entity.hurtTime > 0 || entity.deathTime > 0);

            FormUtilsClient.render(entity.getForm(), new FormRenderingContext().set(FormRenderType.ENTITY, entity.getEntity(), matrices, state.lightCoords, overlay, tickDelta).camera(Minecraft.getInstance().gameRenderer.mainCamera()));
        });

        String nameTag = entity.getNameTag();

        if (!entity.isInvisible() && !nameTag.isEmpty())
        {
            state.nameTag = Component.literal(StringUtils.processColoredText(nameTag));
            state.nameTagAttachment = new Vec3(0D, entity.getEntity().getPickingHitbox().h, 0D);
        }
    }

    @Override
    public void submit(State state, PoseStack matrices, SubmitNodeCollector collector, CameraRenderState camera)
    {
        BBSWorldRendering.submit(state.form, matrices);
        super.submit(state, matrices, collector, camera);
    }

    protected void setupTransforms(ActorEntity entity, PoseStack matrices, float bodyYaw, float tickDelta)
    {
        if (!entity.hasPose(Pose.SLEEPING))
        {
            matrices.rotate(Axis.YP.rotationDegrees(-bodyYaw));
        }

        if (entity.deathTime > 0)
        {
            float deathAngle = (entity.deathTime + tickDelta - 1F) / 20F * 1.6F;

            matrices.rotate(Axis.ZP.rotationDegrees(Math.min(Mth.sqrt(deathAngle), 1F) * 90F));
        }
    }

    public static class State extends EntityRenderState
    {
        public BBSScene form = BBSScene.EMPTY;
    }
}
