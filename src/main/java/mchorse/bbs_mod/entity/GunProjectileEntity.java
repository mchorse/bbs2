package mchorse.bbs_mod.entity;

import mchorse.bbs_mod.network.Network;

import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.items.GunProperties;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.utils.MathUtils;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.util.DamageSource;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class GunProjectileEntity extends Entity implements IEntityFormProvider, IProjectile
{
    private Entity owner;
    private boolean despawn;
    private GunProperties properties = new GunProperties();
    private Form form;
    private IEntity stub = new StubEntity();
    private IEntity target = new MCEntity(this);

    private boolean stuck;
    private int lifeLeft;
    private int bounces;
    private IBlockState stuckBlockState;
    private boolean impacted;

    private static float updateRotation(float previous, float current)
    {
        return previous + MathHelper.wrapDegrees(current - previous) * 0.2F;
    }

    public GunProjectileEntity(World world)
    {
        super(world);

        this.setSize(0.25F, 0.25F);
    }

    public Vec3d getVelocity()
    {
        return new Vec3d(this.motionX, this.motionY, this.motionZ);
    }

    public void setVelocity(Vec3d velocity)
    {
        this.motionX = velocity.x;
        this.motionY = velocity.y;
        this.motionZ = velocity.z;
    }

    public void calculateDimensions()
    {
        this.setSize(0.25F, 0.25F);
    }

    public void setVelocity(Entity owner, float pitch, float yaw, float roll, float speed, float inaccuracy)
    {
        this.owner = owner;
        float radians = (float) Math.PI / 180F;

        this.shoot(-MathHelper.sin(yaw * radians) * MathHelper.cos(pitch * radians), -MathHelper.sin((pitch + roll) * radians), MathHelper.cos(yaw * radians) * MathHelper.cos(pitch * radians), speed, inaccuracy);
    }

    @Override
    public void shoot(double x, double y, double z, float speed, float inaccuracy)
    {
        Vec3d direction = new Vec3d(x, y, z).normalize().add(this.rand.nextGaussian() * 0.0075D * inaccuracy, this.rand.nextGaussian() * 0.0075D * inaccuracy, this.rand.nextGaussian() * 0.0075D * inaccuracy).scale(speed);

        this.setVelocity(direction);
        this.rotationYaw = MathUtils.toDeg((float) MathHelper.atan2(direction.x, direction.z));
        this.rotationPitch = MathUtils.toDeg((float) MathHelper.atan2(direction.y, Math.sqrt(direction.x * direction.x + direction.z * direction.z)));
        this.prevRotationYaw = this.rotationYaw;
        this.prevRotationPitch = this.rotationPitch;
    }

    private RayTraceResult traceCollision(Vec3d start, Vec3d end)
    {
        RayTraceResult result = this.properties.collideBlocks ? this.world.rayTraceBlocks(start, end, false, true, false) : null;
        double distance = result == null ? start.squareDistanceTo(end) : start.squareDistanceTo(result.hitVec);

        if (this.properties.collideEntities)
        {
            AxisAlignedBB bounds = this.getEntityBoundingBox().expand(this.motionX, this.motionY, this.motionZ).grow(1D);

            for (Entity entity : this.world.getEntitiesWithinAABBExcludingEntity(this, bounds))
            {
                if (!entity.canBeCollidedWith() || (entity instanceof EntityPlayer && ((EntityPlayer) entity).isSpectator()) || entity == this.owner && this.ticksExisted < 5)
                {
                    continue;
                }

                RayTraceResult hit = entity.getEntityBoundingBox().grow(0.3D).calculateIntercept(start, end);

                if (hit != null && start.squareDistanceTo(hit.hitVec) <= distance)
                {
                    distance = start.squareDistanceTo(hit.hitVec);
                    result = new RayTraceResult(entity, hit.hitVec);
                }
            }
        }

        return result == null ? new RayTraceResult(RayTraceResult.Type.MISS, end, null, new BlockPos(end)) : result;
    }

    private void vanish()
    {
        this.setDead();
        this.executeCommand(this.properties.cmdVanish);
    }

    private void impact()
    {
        if (this.world.isRemote)
        {
            return;
        }

        if (!this.impacted)
        {
            this.setForm(FormUtils.copy(this.properties.impactForm));

            for (EntityPlayerMP otherPlayer : Network.tracking(this))
            {
                ServerNetwork.sendEntityForm(otherPlayer, this.getEntityId(), this.getForm());
            }

            this.impacted = true;
        }

        this.executeCommand(this.properties.cmdImpact);
    }

    private void executeCommand(String command)
    {
        if (!this.world.isRemote && !command.isEmpty())
        {
            this.getServer().getCommandManager().executeCommand(this, command);
        }
    }

    @Override
    protected void entityInit()
    {}

    public GunProperties getProperties()
    {
        return this.properties;
    }

    public void setProperties(GunProperties properties)
    {
        this.properties = properties;
        this.bounces = properties.bounces;
    }

    @Override
    public Form getForm()
    {
        return this.form;
    }

    @Override
    public void setForm(Form form)
    {
        this.form = form;

        if (this.form != null)
        {
            this.form.playMain();
        }
    }

    public IEntity getEntity()
    {
        return this.properties.useTarget ? this.target : this.stub;
    }

    @Override
    public boolean canUseCommand(int level, String command)
    {
        return level <= 2;
    }

    @Override
    public boolean sendCommandFeedback()
    {
        return false;
    }

    @Override
    public boolean isInRangeToRenderDist(double distance)
    {
        return true;
    }

    @Override
    public void onUpdate()
    {
        super.onUpdate();

        if (this.despawn)
        {
            this.setDead();

            return;
        }

        this.getEntity().update();

        if (this.form != null)
        {
            this.form.update(this.getEntity());
        }

        if (!this.world.isRemote)
        {
            this.lifeLeft += 1;

            int ticking = this.properties.ticking;

            if (ticking > 0 && this.lifeLeft % ticking == 0)
            {
                this.executeCommand(this.properties.cmdTicking);
            }

            if (this.lifeLeft >= this.properties.lifeSpan)
            {
                this.vanish();
            }
        }

        /* Movement code */
        Vec3d v = this.getVelocity();

        if (this.prevRotationPitch == 0F && this.prevRotationYaw == 0F)
        {
            this.rotationYaw = MathUtils.toDeg((float) MathHelper.atan2(v.x, v.z));
            this.rotationPitch = MathUtils.toDeg((float) MathHelper.atan2(v.y, Math.sqrt(v.x * v.x + v.z * v.z)));

            this.prevRotationYaw = this.rotationYaw;
            this.prevRotationPitch = this.rotationPitch;
        }

        BlockPos blockPos = this.getPosition();
        IBlockState blockState = this.world.getBlockState(blockPos);
        Vec3d pos;

        if (this.isWet())
        {
            this.extinguish();
        }

        if (this.stuck && this.properties.collideBlocks)
        {
            if (this.stuckBlockState != blockState && this.shouldFall())
            {
                this.fall();
            }
        }
        else
        {
            Vec3d oldPos = this.getPositionVector();

            pos = oldPos.add(v);

            RayTraceResult hitResult = this.traceCollision(oldPos, pos);

            boolean canCollide =
                (this.properties.collideBlocks && hitResult.typeOfHit == RayTraceResult.Type.BLOCK) ||
                (this.properties.collideEntities && hitResult.typeOfHit == RayTraceResult.Type.ENTITY);

            if (canCollide)
            {
                if (hitResult.typeOfHit == RayTraceResult.Type.ENTITY)
                {
                    this.onEntityHit(hitResult);
                }
                else
                {
                    this.onBlockHit(hitResult);
                }

                this.velocityChanged = true;
            }

            v = this.getVelocity();

            double x = this.posX + v.x;
            double y = this.posY + v.y;
            double z = this.posZ + v.z;
            double d = Math.sqrt(v.x * v.x + v.z * v.z);

            this.rotationYaw = MathUtils.toDeg((float) MathHelper.atan2(v.x, v.z));
            this.rotationPitch = MathUtils.toDeg((float) MathHelper.atan2(v.y, d));
            this.rotationPitch = updateRotation(this.prevRotationPitch, this.rotationPitch);
            this.rotationYaw = updateRotation(this.prevRotationYaw, this.rotationYaw);

            float friction = this.properties.friction;
            float gravity = this.properties.gravity;

            if (this.isInWater())
            {
                for (int particles = 0; particles < 4; ++particles)
                {
                    float hitbox = 0.25F;

                    this.world.spawnParticle(EnumParticleTypes.WATER_BUBBLE, x - v.x * hitbox, y - v.y * hitbox, z - v.z * hitbox, v.x, v.y, v.z);
                }

                friction = 0.6F;
            }

            this.setVelocity(v.scale(friction).subtract(0, gravity, 0));
            this.setPosition(x, y, z);
            this.doBlockCollisions();
        }
    }

    private boolean shouldFall()
    {
        return this.stuck && this.world.getCollisionBoxes(this, new AxisAlignedBB(this.getPositionVector(), this.getPositionVector()).grow(0.06)).isEmpty();
    }

    private void fall()
    {
        Vec3d v = this.getVelocity();

        this.stuck = false;

        this.setVelocity(new Vec3d(v.x * this.rand.nextFloat() * 0.2F, v.y * this.rand.nextFloat() * 0.2F, v.z * this.rand.nextFloat() * 0.2F));
    }

    @Override
    public void move(MoverType movementType, double x, double y, double z)
    {
        super.move(movementType, x, y, z);

        if (movementType != MoverType.SELF && this.shouldFall())
        {
            this.fall();
        }
    }

    protected void onEntityHit(RayTraceResult entityRayTraceResult)
    {
        if (this.world.isRemote || this.properties.damage <= 0F)
        {
            return;
        }

        Entity entity = entityRayTraceResult.entityHit;
        float length = (float)this.getVelocity().length();
        int damage = MathHelper.ceil(MathHelper.clamp(length * this.properties.damage, 0, Integer.MAX_VALUE));

        Entity owner = this.owner;
        DamageSource source = DamageSource.MAGIC;

        if (entity.attackEntityFrom(source, (float) damage))
        {
            if (this.isBurning())
            {
                entity.setFire(5);
            }

            if (entity instanceof EntityLivingBase livingEntity)
            {
                if (this.properties.knockback > 0)
                {
                    double resistanceFactor = Math.max(0D, 1D - livingEntity.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).getAttributeValue());
                    Vec3d punchVector = this.getVelocity().scale(1D).normalize().scale(this.properties.knockback * 0.6D * resistanceFactor);

                    if (punchVector.lengthSquared() > 0D)
                    {
                        livingEntity.addVelocity(punchVector.x, 0.1D, punchVector.z);
                    }
                }

                if (owner instanceof EntityLivingBase)
                {
                    EnchantmentHelper.applyThornEnchantments(livingEntity, owner);
                    EnchantmentHelper.applyArthropodEnchantments((EntityLivingBase)owner, livingEntity);
                }

                this.onHit(livingEntity);
            }
        }
        else
        {
            this.setVelocity(this.getVelocity().scale(-0.1D));
            this.rotationYaw = this.rotationYaw + 180F;

            this.prevRotationYaw += 180F;
        }
    }

    public void deflect()
    {
        float random = this.rand.nextFloat() * 360F;

        this.setVelocity(this.getVelocity().rotateYaw(MathUtils.toRad(random)).scale(0.5D));
        this.rotationYaw = this.rotationYaw + random;

        this.prevRotationYaw += random;
    }

    protected void onBlockHit(RayTraceResult blockRayTraceResult)
    {
        Vec3d velocity = blockRayTraceResult.hitVec.subtract(this.posX, this.posY, this.posZ);

        if (this.bounces > 0)
        {
            this.bounces -= 1;

            velocity = this.getVelocity();

            float damp = this.properties.bounceDamping;

            if (blockRayTraceResult.sideHit.getAxis() == EnumFacing.Axis.X) velocity = new Vec3d(-velocity.x * damp, velocity.y * damp, velocity.z * damp);
            if (blockRayTraceResult.sideHit.getAxis() == EnumFacing.Axis.Y) velocity = new Vec3d(velocity.x * damp, -velocity.y * damp, velocity.z * damp);
            if (blockRayTraceResult.sideHit.getAxis() == EnumFacing.Axis.Z) velocity = new Vec3d(velocity.x * damp, velocity.y * damp, -velocity.z * damp);
        }
        else
        {
            this.stuckBlockState = this.world.getBlockState(blockRayTraceResult.getBlockPos());
            this.stuck = true;

            if (this.properties.vanish)
            {
                this.vanish();
            }
        }

        this.setVelocity(velocity);

        Vec3d gravity = velocity.normalize().scale(0.05D);

        this.setPosition(this.posX - gravity.x, this.posY - gravity.y, this.posZ - gravity.z);
        this.impact();
    }

    protected void onHit(EntityLivingBase target)
    {
        if (this.bounces <= 0 && this.properties.vanish)
        {
            this.vanish();
        }
        else
        {
            this.impact();
        }
    }

    @Override
    protected boolean canTriggerWalking()
    {
        return false;
    }

    @Override
    public boolean canBeAttackedWithItem()
    {
        return false;
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt)
    {
        this.despawn = nbt.getBoolean("despawn");
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt)
    {
        nbt.setBoolean("despawn", true);
    }
}