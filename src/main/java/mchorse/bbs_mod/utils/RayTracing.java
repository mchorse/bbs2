package mchorse.bbs_mod.utils;

import mchorse.bbs_mod.camera.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.function.Predicate;

public class RayTracing
{
    public static Vec3d fromVector3d(Vector3d vector)
    {
        return new Vec3d(vector.x, vector.y, vector.z);
    }

    public static Vec3d fromVector3f(Vector3f vector)
    {
        return new Vec3d(vector.x, vector.y, vector.z);
    }

    public static RayTraceResult rayTrace(World world, Camera camera, double distance)
    {
        return rayTrace(world, fromVector3d(camera.position), fromVector3f(camera.getLookDirection()), distance);
    }

    public static RayTraceResult rayTrace(World world, Vec3d pos, Vec3d direction, double distance)
    {
        Vec3d end = pos.add(direction.normalize().scale(distance));
        RayTraceResult hit = world.rayTraceBlocks(pos, end, false, true, false);

        return hit == null ? new RayTraceResult(RayTraceResult.Type.MISS, end, null, new BlockPos(end)) : hit;
    }

    public static RayTraceResult rayTraceEntity(World world, Vec3d pos, Vec3d direction, double distance)
    {
        return rayTraceEntity(null, world, pos, direction, distance);
    }

    public static RayTraceResult rayTraceEntity(Entity excluded, World world, Vec3d pos, Vec3d direction, double distance)
    {
        RayTraceResult blockHit = rayTrace(world, pos, direction, distance);
        Vec3d end = pos.add(direction.normalize().scale(distance));
        AxisAlignedBB box = new AxisAlignedBB(pos, end).grow(1D);
        double maximumDistance = blockHit.hitVec.squareDistanceTo(pos);
        RayTraceResult entityHit = rayTraceEntities(excluded, world, pos, end, box, (entity) -> !(entity instanceof EntityPlayer && ((EntityPlayer) entity).isSpectator()) && entity.canBeCollidedWith(), maximumDistance);

        return entityHit == null ? blockHit : entityHit;
    }

    public static RayTraceResult rayTraceEntities(Entity excluded, World world, Vec3d start, Vec3d end, AxisAlignedBB bounds, Predicate<Entity> filter, double distance)
    {
        RayTraceResult result = null;

        for (Entity entity : world.getEntitiesWithinAABBExcludingEntity(excluded, bounds))
        {
            if (!filter.test(entity))
            {
                continue;
            }

            AxisAlignedBB box = entity.getEntityBoundingBox().grow(entity.getCollisionBorderSize());
            RayTraceResult hit = box.calculateIntercept(start, end);

            if (box.contains(start))
            {
                distance = 0;
                result = new RayTraceResult(entity, start);
            }
            else if (hit != null && start.squareDistanceTo(hit.hitVec) < distance)
            {
                distance = start.squareDistanceTo(hit.hitVec);
                result = new RayTraceResult(entity, hit.hitVec);
            }
        }

        return result;
    }
}
