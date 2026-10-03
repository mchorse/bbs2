package mchorse.bbs_mod.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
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
import net.minecraft.world.entity.LivingEntity;

public class MorphRenderer
{
    public static final RenderStateDataKey<BBSScene> FORM = RenderStateDataKey.create(() -> "BBS morph");

    public static boolean hidePlayer;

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
}
