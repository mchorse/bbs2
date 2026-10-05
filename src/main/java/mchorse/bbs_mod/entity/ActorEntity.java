package mchorse.bbs_mod.entity;

import mchorse.bbs_mod.utils.CollectionUtils;

import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.network.ServerNetwork;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketCollectItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ActorEntity extends EntityLivingBase implements IEntityFormProvider
{
    private boolean despawn;
    private MCEntity entity = new MCEntity(this);
    private Form form;
    private String nameTag = "";

    private Map<EntityEquipmentSlot, ItemStack> equipment = new HashMap<>();

    public ActorEntity(World world)
    {
        super(world);

        this.setSize(0.6F, 1.8F);
    }

    public MCEntity getEntity()
    {
        return this.entity;
    }

    @Override
    public Form getForm()
    {
        return this.form;
    }

    public String getNameTag()
    {
        return this.nameTag;
    }

    public void setNameTag(String nameTag)
    {
        this.nameTag = nameTag == null ? "" : nameTag;
    }

    @Override
    public void setForm(Form form)
    {
        Form lastForm = this.form;

        this.form = form;

        if (!this.world.isRemote)
        {
            if (lastForm != null) lastForm.onDemorph(this);
            if (form != null) form.onMorph(this);
        }

        this.calculateDimensions();
    }

    @Override
    protected void applyEntityAttributes()
    {
        super.applyEntityAttributes();
        this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(1D);
        this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_SPEED);
        this.getAttributeMap().registerAttribute(SharedMonsterAttributes.LUCK);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.1D);
    }

    public void calculateDimensions()
    {
        this.width = this.form != null && this.form.hitbox.get() ? this.form.hitboxWidth.get() : 0.6F;
        this.height = this.form != null && this.form.hitbox.get() ? this.form.hitboxHeight.get() * (this.isSneaking() ? this.form.hitboxSneakMultiplier.get() : 1F) : 1.8F;
        double halfWidth = this.width / 2D;

        this.setEntityBoundingBox(new AxisAlignedBB(this.posX - halfWidth, this.posY, this.posZ - halfWidth, this.posX + halfWidth, this.posY + this.height, this.posZ + halfWidth));
    }

    @Override
    public float getEyeHeight()
    {
        return this.form != null && this.form.hitbox.get() ? this.form.hitboxEyeHeight.get() * this.height : super.getEyeHeight();
    }

    @Override
    public boolean isInRangeToRenderDist(double distance)
    {
        double d = this.getEntityBoundingBox().getAverageEdgeLength();

        if (Double.isNaN(d))
        {
            d = 1D;
        }

        return distance < (d * 256D) * (d * 256D);
    }

    @Override
    public Iterable<ItemStack> getHeldEquipment()
    {
        return CollectionUtils.immutableList(this.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND), this.getItemStackFromSlot(EntityEquipmentSlot.OFFHAND));
    }

    @Override
    public Iterable<ItemStack> getArmorInventoryList()
    {
        return CollectionUtils.immutableList(this.getItemStackFromSlot(EntityEquipmentSlot.FEET), this.getItemStackFromSlot(EntityEquipmentSlot.LEGS), this.getItemStackFromSlot(EntityEquipmentSlot.CHEST), this.getItemStackFromSlot(EntityEquipmentSlot.HEAD));
    }

    @Override
    public ItemStack getItemStackFromSlot(EntityEquipmentSlot slot)
    {
        return this.equipment.getOrDefault(slot, ItemStack.EMPTY);
    }

    @Override
    public void setItemStackToSlot(EntityEquipmentSlot slot, ItemStack stack)
    {
        this.equipment.put(slot, stack == null ? ItemStack.EMPTY : stack);
    }

    @Override
    public EnumHandSide getPrimaryHand()
    {
        return EnumHandSide.RIGHT;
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

        this.calculateDimensions();

        this.updateArmSwingProgress();

        if (this.form != null)
        {
            this.form.update(this.entity);
        }

        if (this.world.isRemote)
        {
            return;
        }

        /* Pickup items */
        AxisAlignedBB box = this.getEntityBoundingBox().grow(1D, 0.5D, 1D);
        List<Entity> list = this.world.getEntitiesWithinAABBExcludingEntity(this, box);

        for (Entity entity : list)
        {
            if (entity instanceof EntityItem itemEntity)
            {
                ItemStack itemStack = itemEntity.getItem();
                int i = itemStack.getCount();

                if (!entity.isDead && !itemEntity.cannotPickup())
                {
                    ((WorldServer) this.world).getEntityTracker().sendToTracking(entity, new SPacketCollectItem(entity.getEntityId(), this.getEntityId(), i));
                    entity.setDead();
                }
            }
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt)
    {
        super.readEntityFromNBT(nbt);

        this.despawn = nbt.getBoolean("despawn");
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt)
    {
        super.writeEntityToNBT(nbt);

        nbt.setBoolean("despawn", true);
    }

    @Override
    public boolean canUseCommand(int level, String command)
    {
        return level <= 4;
    }
}
