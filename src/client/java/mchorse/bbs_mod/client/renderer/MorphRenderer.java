package mchorse.bbs_mod.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.renderpearl.api.GpuFormat;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.BBSScene;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.selectors.ISelectorOwnerProvider;
import mchorse.bbs_mod.selectors.SelectorOwner;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.morphing.UIMorphingPanel;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

public class MorphRenderer
{
    public static final RenderStateDataKey<BBSScene> FORM = RenderStateDataKey.create(() -> "BBS morph");

    public static boolean hidePlayer;

    public static BBSScene extractInventory(LivingEntity entity, LivingEntityRenderState state, Quaternionfc rotation, Quaternionfc camera)
    {
        Morph morph = Morph.getMorph(entity);

        if (morph == null || morph.getForm() == null || FormUtilsClient.getCurrentForm() != null)
        {
            return null;
        }

        InventoryEntity preview = new InventoryEntity(morph.entity, state);
        Matrix4f view = new Matrix4f().scaling(1F, 1F, -1F).rotate(rotation);
        Quaternionf orientation = camera == null ? new Quaternionf() : camera.conjugate(new Quaternionf()).rotateY((float) Math.PI);
        PoseStack stack = new PoseStack();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0F);

        stack.mulPose(view);
        stack.rotate(Axis.YP.rotationDegrees(-state.bodyRot));

        try (BBSRenderContext render = new BBSRenderContext(new Matrix4f(), new Matrix4f(), GpuFormat.RGBA8_UNORM, true))
        {
            render.setInverseViewRotation(new Matrix3f().rotation(orientation));
            render.setLights(new Vector3f(0.2F, -1F, 1F).normalize(), new Vector3f(-0.2F, -1F, 0F).normalize());

            FormRenderingContext context = new FormRenderingContext().set(FormRenderType.ENTITY, preview, stack, LightCoordsUtil.FULL_BRIGHT, overlay, 1F).inUI();

            context.camera.view.rotation(orientation);
            FormUtilsClient.render(morph.getForm(), context);

            return new BBSScene(render.snapshot(), new Matrix4f(), view);
        }
    }

    public static BBSScene extract(LivingEntity entity, LivingEntityRenderState state, float transition, float whiteOverlay)
    {
        if (FormUtilsClient.getCurrentForm() != null)
        {
            return null;
        }

        if (entity instanceof ISelectorOwnerProvider provider)
        {
            SelectorOwner owner = provider.getOwner();

            owner.check();

            if (owner.getForm() != null)
            {
                return capture(owner.getForm(), owner.entity, state, transition, whiteOverlay);
            }
        }

        if (entity instanceof AbstractClientPlayer player)
        {
            if (hidePlayer && BBSRendering.isIrisShadowPass())
            {
                return BBSScene.EMPTY;
            }

            Morph morph = Morph.getMorph(player);

            if (morph != null && morph.getForm() != null)
            {
                return canRender() ? capture(morph.getForm(), morph.entity, state, transition, whiteOverlay) : BBSScene.EMPTY;
            }
        }

        return null;
    }

    private static BBSScene capture(Form form, IEntity entity, LivingEntityRenderState state, float transition, float whiteOverlay)
    {
        int overlay = LivingEntityRenderer.getOverlayCoords(state, whiteOverlay);

        return BBSScene.capture(state.x, state.y, state.z, (PoseStack stack) ->
        {
            stack.rotate(Axis.YP.rotationDegrees(-entity.getRenderBodyYaw(transition)));
            FormUtilsClient.render(form, new FormRenderingContext().set(FormRenderType.ENTITY, entity, stack, state.lightCoords, overlay, transition).camera(Minecraft.getInstance().gameRenderer.mainCamera()));
        });
    }

    private static boolean canRender()
    {
        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (menu instanceof UIDashboard dashboard)
        {
            UIDashboardPanel panel = dashboard.getPanels().panel;

            if (panel instanceof UIMorphingPanel morphingPanel)
            {
                return !morphingPanel.palette.editor.isEditing();
            }
        }

        return true;
    }

    private static class InventoryEntity extends MCEntity
    {
        private final float bodyYaw;
        private final float headYaw;
        private final float pitch;

        public InventoryEntity(MCEntity source, LivingEntityRenderState state)
        {
            super(source.getMcEntity());

            this.bodyYaw = state.bodyRot;
            this.headYaw = state.bodyRot + state.yRot;
            this.pitch = state.xRot;

            System.arraycopy(source.getExtraVariables(), 0, this.getExtraVariables(), 0, this.getExtraVariables().length);
            System.arraycopy(source.getPrevExtraVariables(), 0, this.getPrevExtraVariables(), 0, this.getPrevExtraVariables().length);

            Vec3 velocity = source.getPrevVelocity();

            this.setPrevVelocity((float) velocity.x, (float) velocity.y, (float) velocity.z);
        }

        @Override
        public float getBodyYaw()
        {
            return this.bodyYaw;
        }

        @Override
        public float getPrevBodyYaw()
        {
            return this.bodyYaw;
        }

        @Override
        public float getPrevPrevBodyYaw()
        {
            return this.bodyYaw;
        }

        @Override
        public float getRenderBodyYaw(float transition)
        {
            return this.bodyYaw;
        }

        @Override
        public float getHeadYaw()
        {
            return this.headYaw;
        }

        @Override
        public float getPrevHeadYaw()
        {
            return this.headYaw;
        }

        @Override
        public float getPitch()
        {
            return this.pitch;
        }

        @Override
        public float getPrevPitch()
        {
            return this.pitch;
        }
    }
}
