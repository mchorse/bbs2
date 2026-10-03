package mchorse.bbs_mod.forms.renderers.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public class VanillaPose
{
    private static Selection selection;

    public static LivingEntityRenderer renderer(Entity entity)
    {
        if (MobRenderContext.current() != null || !(entity instanceof LivingEntity))
        {
            return null;
        }

        return Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity) instanceof LivingEntityRenderer renderer ? renderer : null;
    }

    public static boolean select(EntityModel<?> model)
    {
        if (selection == null)
        {
            return false;
        }

        selection.model = model;

        return true;
    }

    public static EntityModel<?> selectModel(LivingEntityRenderer renderer, LivingEntityRenderState state)
    {
        Selection previous = selection;

        selection = new Selection();

        try
        {
            renderer.submit(state, new PoseStack(), new SubmitNodeStorage(), new CameraRenderState());

            return selection.model == null ? renderer.getModel() : selection.model;
        }
        finally
        {
            selection = previous;
        }
    }

    private static class Selection
    {
        private EntityModel<?> model;
    }
}
