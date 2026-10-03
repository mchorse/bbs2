package mchorse.bbs_mod.client.renderer.entity;

import mchorse.bbs_mod.BBSMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class BBSShadowRenderer extends EntityRenderer<Entity, ActorEntityRenderer.State>
{
    public BBSShadowRenderer(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public ActorEntityRenderer.State createRenderState()
    {
        /* An empty actor routes shadows through the dispatcher and its mod hooks. */
        ActorEntityRenderer.State state = new ActorEntityRenderer.State();

        state.entityType = BBSMod.ACTOR_ENTITY;

        return state;
    }

    public ActorEntityRenderer.State extract(double x, double y, double z, float radius, float opacity)
    {
        Minecraft minecraft = Minecraft.getInstance();
        ActorEntityRenderer.State state = this.createRenderState();

        state.x = x;
        state.y = y;
        state.z = z;
        state.distanceToCameraSq = minecraft.gameRenderer.mainCamera().position().distanceToSqr(new Vec3(x, y, z));
        this.shadowRadius = radius;
        this.shadowStrength = opacity;

        if (minecraft.player != null)
        {
            this.finalizeRenderState(minecraft.player, state);
        }

        return state;
    }
}
