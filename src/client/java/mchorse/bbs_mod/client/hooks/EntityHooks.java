package mchorse.bbs_mod.client.hooks;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.WorldCamera;
import mchorse.bbs_mod.client.renderer.MorphRenderer;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Films;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.forms.renderers.mob.IBBSModelPart;
import mchorse.bbs_mod.forms.renderers.mob.MobModelParts;
import mchorse.bbs_mod.forms.renderers.mob.MobRenderContext;
import mchorse.bbs_mod.forms.renderers.mob.MobRigMatrices;
import mchorse.bbs_mod.forms.renderers.mob.ModelPartData;
import mchorse.bbs_mod.graphics.MatrixStack;
import mchorse.bbs_mod.graphics.OverlayTexture;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.selectors.ISelectorOwnerProvider;
import mchorse.bbs_mod.selectors.SelectorOwner;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;

import java.util.List;
import java.util.Map;

/**
 * Called from bytecode that {@link mchorse.bbs_mod.core.ClientPatches} inserts. Names
 * and signatures must match the descriptors there.
 */
public final class EntityHooks
{

    public static boolean hidePlayer(Entity entity)
    {
        return MorphRenderer.shouldHidePlayer(entity);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void renderEntity(Render renderer, Entity entity, double x, double y, double z, float yaw, float transition)
    {
        if (entity instanceof EntityLivingBase)
        {
            EntityLivingBase living = (EntityLivingBase) entity;
            MatrixStack matrices = new MatrixStack();

            matrices.translate(x, y, z);

            int overlay = OverlayTexture.getUv(0F, living.hurtTime > 0 || living.deathTime > 0);

            if (MorphRenderer.renderLivingEntity(living, yaw, transition, matrices, FormUtilsClient.getProvider(), living.getBrightnessForRender(), overlay))
            {
                return;
            }
        }

        renderer.doRender(entity, x, y, z, yaw, transition);
    }

    public static boolean cancelLabel()
    {
        return FormUtilsClient.getCurrentForm() instanceof MobForm && ((MobForm) FormUtilsClient.getCurrentForm()).isPlayer();
    }

    public static void applyMobPose(EntityLivingBase entity)
    {
        MobRenderContext context = MobRenderContext.current();

        if (context != null)
        {
            context.applyPose(entity);
        }
    }

    public static void restoreMobPose(EntityLivingBase entity)
    {
        MobRenderContext context = MobRenderContext.current();

        if (context != null)
        {
            context.restorePose(entity);
        }
    }

    public static ModelPartData createModelPart(ModelRenderer part)
    {
        return new ModelPartData(part);
    }

    public static void onAddChild(ModelRenderer parent, ModelRenderer child)
    {
        IBBSModelPart.of(child).bbs$setParent(parent);
    }

    public static boolean renderPart(ModelRenderer part, float scale)
    {
        return renderPart(part, scale, false);
    }

    public static boolean renderRotatedPart(ModelRenderer part, float scale)
    {
        return renderPart(part, scale, true);
    }

    private static boolean renderPart(ModelRenderer part, float scale, boolean rotated)
    {
        if (MobRigMatrices.capture(part))
        {
            return true;
        }
        else if (MobRenderContext.current() != null)
        {
            MobModelParts.render(part, scale, rotated);

            return true;
        }

        return false;
    }

    public static boolean renderPlayer(RenderPlayer renderer, AbstractClientPlayer player, double x, double y, double z, float yaw, float transition)
    {
        MatrixStack matrices = new MatrixStack();

        matrices.translate(x, y, z);

        return MorphRenderer.renderPlayer(player, yaw, transition, matrices, FormUtilsClient.getProvider(), player.getBrightnessForRender());
    }

    public static boolean isUser(AbstractClientPlayer player)
    {
        return !WorldCamera.isControlled() && player.isUser();
    }

    public static boolean renderArm(AbstractClientPlayer player, boolean right)
    {
        Morph morph = Morph.getMorph(player);
        Form form = morph == null ? null : morph.getForm();

        if (form == null)
        {
            return false;
        }

        FormRenderer renderer = FormUtilsClient.getRenderer(form);
        EnumHandSide side = right ? EnumHandSide.RIGHT : EnumHandSide.LEFT;
        EnumHand hand = player.getPrimaryHand() == side ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND;

        return renderer != null && renderer.renderArm(new MatrixStack(), player.getBrightnessForRender(), player, hand);
    }

    public static SelectorOwner createSelectorOwner(EntityLivingBase entity)
    {
        return new SelectorOwner(entity);
    }

    public static void updateSelectorOwner(EntityLivingBase entity)
    {
        ((ISelectorOwnerProvider) entity).getOwner().update();
    }

    /**
     * Keyboard input overwrites the replay's sneak state before the player
     * updates its pose. Read the replay directly to keep the pose and movement
     * packets consistent throughout the tick.
     */
    public static Boolean isFilmSneaking(EntityPlayerSP player)
    {
        Films films = BBSModClient.getFilms();

        if (films == null)
        {
            return null;
        }

        int entityId = player.getEntityId();

        for (String filmId : films.actors.keySet())
        {
            BaseFilmController controller = films.getController(filmId);
            Map<String, Integer> actors = controller == null ? null : controller.getActors();

            if (actors == null || !actors.containsValue(entityId))
            {
                continue;
            }

            List<Replay> replays = controller.film.replays.getList();

            for (int i = 0; i < replays.size(); i++)
            {
                Replay replay = replays.get(i);
                Integer actorId = actors.get(replay.getId());

                if (actorId != null && actorId == entityId && i != controller.exception)
                {
                    int tick = replay.getTick(controller.getTick());

                    return replay.props.sneaking.evaluateAt(tick) > 0;
                }
            }
        }

        return null;
    }

    private EntityHooks()
    {}
}
