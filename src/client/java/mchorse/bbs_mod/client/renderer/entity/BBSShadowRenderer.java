package mchorse.bbs_mod.client.renderer.entity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class BBSShadowRenderer extends EntityRenderer<Entity, EntityRenderState>
{
    public BBSShadowRenderer(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public EntityRenderState createRenderState()
    {
        return new EntityRenderState();
    }

    public EntityRenderState extract(double x, double y, double z, float radius, float opacity)
    {
        Minecraft minecraft = Minecraft.getInstance();
        EntityRenderState state = this.createRenderState();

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
