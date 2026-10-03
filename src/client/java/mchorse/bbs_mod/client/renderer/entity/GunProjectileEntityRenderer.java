package mchorse.bbs_mod.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mchorse.bbs_mod.entity.GunProjectileEntity;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.items.GunProperties;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import mchorse.bbs_mod.client.BBSWorldRendering;
import mchorse.bbs_mod.graphics.BBSScene;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;

public class GunProjectileEntityRenderer extends EntityRenderer<GunProjectileEntity, GunProjectileEntityRenderer.State>
{
    public GunProjectileEntityRenderer(EntityRendererProvider.Context ctx)
    {
        super(ctx);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(GunProjectileEntity projectile, State state, float tickDelta)
    {
        super.extractRenderState(projectile, state, tickDelta);

        state.form = BBSScene.capture(state.x, state.y, state.z, (PoseStack matrices) -> this.extractForm(projectile, matrices, state.lightCoords, tickDelta));
    }

    @Override
    public void submit(State state, PoseStack matrices, SubmitNodeCollector collector, CameraRenderState camera)
    {
        BBSWorldRendering.submit(state.form, matrices);
        super.submit(state, matrices, collector, camera);
    }

    private void extractForm(GunProjectileEntity projectile, PoseStack matrices, int light, float tickDelta)
    {
        GunProperties properties = projectile.getProperties();
        int out = properties.lifeSpan - 2;

        float bodyYaw = Mth.rotLerp(tickDelta, projectile.yRotO, projectile.getYRot());
        float pitch = Mth.rotLerp(tickDelta, projectile.xRotO, projectile.getXRot());
        float scale = Lerps.envelope(projectile.tickCount + tickDelta, 0, properties.fadeIn, out - properties.fadeOut, out);

        if (properties.yaw) matrices.rotate(Axis.YP.rotationDegrees(bodyYaw));
        if (properties.pitch) matrices.rotate(Axis.XP.rotationDegrees(-pitch));
        matrices.scale(scale, scale, scale);
        MatrixStackUtils.applyTransform(matrices, properties.projectileTransform);

        FormUtilsClient.render(projectile.getForm(), new FormRenderingContext().set(FormRenderType.ENTITY, projectile.getEntity(), matrices, light, OverlayTexture.NO_OVERLAY, tickDelta).camera(Minecraft.getInstance().gameRenderer.mainCamera()));
    }

    public static class State extends EntityRenderState
    {
        public BBSScene form = BBSScene.EMPTY;
    }
}
