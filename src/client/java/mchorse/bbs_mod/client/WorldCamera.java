package mchorse.bbs_mod.client;

import com.mojang.authlib.GameProfile;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.controller.CameraController;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.utils.MathUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.UUID;

public class WorldCamera
{
    private static final WorldCamera INSTANCE = new WorldCamera();

    private static CameraEntity cameraEntity;
    private static Entity previousEntity;

    private Vec3d position = Vec3d.ZERO;
    private final Quaternionf rotation = new Quaternionf();
    private final Matrix3f inverseViewRotation = new Matrix3f();
    private float yaw;
    private float pitch;

    public static WorldCamera get()
    {
        return INSTANCE;
    }

    public static boolean isControlled()
    {
        return cameraEntity != null && Minecraft.getMinecraft().getRenderViewEntity() == cameraEntity;
    }

    public static void prepare(float transition)
    {
        Minecraft client = Minecraft.getMinecraft();
        CameraController controller = BBSModClient.getCameraController();

        if (client.world == null || client.player == null || controller == null || controller.getCurrent() == null)
        {
            reset();

            return;
        }

        controller.setup(controller.camera, transition);

        if (cameraEntity == null || cameraEntity.world != client.world)
        {
            reset();
            previousEntity = client.getRenderViewEntity();
            cameraEntity = new CameraEntity(client.world);
            client.setRenderViewEntity(cameraEntity);
        }

        Vector3d position = controller.getPosition();

        cameraEntity.setPosition(position.x, position.y, position.z);
        cameraEntity.prevPosX = cameraEntity.lastTickPosX = position.x;
        cameraEntity.prevPosY = cameraEntity.lastTickPosY = position.y;
        cameraEntity.prevPosZ = cameraEntity.lastTickPosZ = position.z;
        cameraEntity.prevRotationYaw = cameraEntity.rotationYaw = controller.getYaw();
        cameraEntity.prevRotationPitch = cameraEntity.rotationPitch = controller.getPitch();
        cameraEntity.ticksExisted = client.player.ticksExisted;
    }

    public static void capture(float transition)
    {
        Minecraft client = Minecraft.getMinecraft();
        Entity entity = client.getRenderViewEntity();

        if (entity == null)
        {
            return;
        }

        Matrix4f inverseView = RenderSystem.getModelViewMatrix().invert();
        Vector3f offset = inverseView.getTranslation(new Vector3f());
        double x = entity.prevPosX + (entity.posX - entity.prevPosX) * transition;
        double y = entity.prevPosY + (entity.posY - entity.prevPosY) * transition;
        double z = entity.prevPosZ + (entity.posZ - entity.prevPosZ) * transition;

        INSTANCE.position = new Vec3d(x + offset.x, y + offset.y, z + offset.z);
        INSTANCE.inverseViewRotation.set(inverseView);
        RenderSystem.setInverseViewRotationMatrix(INSTANCE.inverseViewRotation);
        INSTANCE.yaw = entity.prevRotationYaw + (entity.rotationYaw - entity.prevRotationYaw) * transition;
        INSTANCE.pitch = entity.prevRotationPitch + (entity.rotationPitch - entity.prevRotationPitch) * transition;

        if (!isControlled() && client.gameSettings.thirdPersonView == 2)
        {
            INSTANCE.yaw += 180F;
            INSTANCE.pitch = -INSTANCE.pitch;
        }

        INSTANCE.rotation.rotationYXZ(MathUtils.toRad(-INSTANCE.yaw), MathUtils.toRad(INSTANCE.pitch), isControlled() ? MathUtils.toRad(BBSModClient.getCameraController().getRoll()) : 0F);
    }

    /**
     * The entity that vanilla views the world from, i.e. the one that the BBS camera
     * entity replaced while a camera controller is active
     */
    public static Entity getOriginalEntity()
    {
        Minecraft client = Minecraft.getMinecraft();

        if (!isControlled())
        {
            return client.getRenderViewEntity();
        }

        return previousEntity != null && previousEntity.world == client.world ? previousEntity : client.player;
    }

    public static void reset()
    {
        if (isControlled())
        {
            Minecraft.getMinecraft().setRenderViewEntity(getOriginalEntity());
        }

        previousEntity = null;
        cameraEntity = null;
    }

    public Vec3d getPos()
    {
        return this.position;
    }

    public BlockPos getBlockPos()
    {
        return new BlockPos(this.position);
    }

    public float getYaw()
    {
        return this.yaw;
    }

    public float getPitch()
    {
        return this.pitch;
    }

    public Quaternionf getRotation()
    {
        return this.rotation;
    }

    public Matrix3f getInverseViewRotation()
    {
        return this.inverseViewRotation;
    }

    private static class CameraEntity extends EntityOtherPlayerMP
    {
        public CameraEntity(World world)
        {
            super(world, new GameProfile(new UUID(0L, 1L), "BBS Camera"));
            this.noClip = true;
        }

        @Override
        public float getEyeHeight()
        {
            return 0F;
        }

        @Override
        public boolean isSpectator()
        {
            return true;
        }
    }
}
