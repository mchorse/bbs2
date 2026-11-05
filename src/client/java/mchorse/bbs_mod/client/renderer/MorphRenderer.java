package mchorse.bbs_mod.client.renderer;

import mchorse.bbs_mod.client.WorldCamera;
import mchorse.bbs_mod.graphics.DepthState;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.OverlayTexture;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.selectors.ISelectorOwnerProvider;
import mchorse.bbs_mod.selectors.SelectorOwner;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.morphing.UIMorphingPanel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import mchorse.bbs_mod.graphics.vertex.VertexConsumerProvider;
import mchorse.bbs_mod.graphics.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import mchorse.bbs_mod.graphics.RotationAxis;

public class MorphRenderer
{
    public static boolean hidePlayer = false;

    public static boolean shouldHidePlayer(Entity entity)
    {
        Minecraft client = Minecraft.getMinecraft();

        /* The separate camera entity bypasses vanilla's first-person player culling. */
        return entity != null && entity == client.player
            && FormUtilsClient.getCurrentForm() == null
            && (hidePlayer || isDashboardHidingPlayer() || (WorldCamera.isControlled() && client.gameSettings.thirdPersonView == 0));
    }

    /**
     * Every dashboard panel but the morphing one hides the player. This doesn't
     * depend on the perspective, because OptiFine's shadow pass switches it to
     * third person, and the player would still cast a shadow.
     */
    private static boolean isDashboardHidingPlayer()
    {
        return UIScreen.getCurrentMenu() instanceof UIDashboard dashboard
            && !(dashboard.getPanels().panel instanceof UIMorphingPanel);
    }

    public static boolean renderPlayer(AbstractClientPlayer player, float f, float g, MatrixStack matrixStack, VertexConsumerProvider vertexConsumerProvider, int i)
    {
        if (shouldHidePlayer(player))
        {
            return true;
        }

        Morph morph = Morph.getMorph(player);

        if (morph != null && morph.getForm() != null)
        {
            if (canRender())
            {
                float bodyYaw = morph.entity.getRenderBodyYaw(g);
                int overlay = OverlayTexture.getUv(0F, player.hurtTime > 0 || player.deathTime > 0);

                matrixStack.push();

                try (DepthState depth = new DepthState())
                {
                    RenderSystem.enableDepthTest();
                    matrixStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));

                    FormUtilsClient.render(morph.getForm(), new FormRenderingContext()
                        .set(FormRenderType.ENTITY, morph.entity, matrixStack, i, overlay, g)
                        .camera(WorldCamera.get()));
                }
                finally
                {
                    matrixStack.pop();
                }
            }

            return true;
        }

        return false;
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

    public static boolean renderLivingEntity(EntityLivingBase livingEntity, float f, float g, MatrixStack matrixStack, VertexConsumerProvider vertexConsumerProvider, int i, int o)
    {
        if (!(livingEntity instanceof ISelectorOwnerProvider))
        {
            return false;
        }

        SelectorOwner owner = ((ISelectorOwnerProvider) livingEntity).getOwner();

        owner.check();

        Form form = owner.getForm();

        if (form != null)
        {
            float bodyYaw = owner.entity.getRenderBodyYaw(g);

            matrixStack.push();

            try (DepthState depth = new DepthState())
            {
                RenderSystem.enableDepthTest();
                matrixStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));

                FormUtilsClient.render(form, new FormRenderingContext()
                    .set(FormRenderType.ENTITY, owner.entity, matrixStack, i, o, g)
                    .camera(WorldCamera.get()));
            }
            finally
            {
                matrixStack.pop();
            }

            return true;
        }

        return false;
    }
}
