package mchorse.bbs_mod.morphing;

import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.utils.RayTracing;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTBase;
import net.minecraft.util.math.RayTraceResult;

import java.util.Arrays;

public class Morph
{
    private Form form;
    public final MCEntity entity;

    public static Form getMobForm(EntityPlayer player)
    {
        RayTraceResult hitResult = RayTracing.rayTraceEntity(player, player.getEntityWorld(), player.getPositionEyes(1F), player.getLook(1F), 64);

        if (hitResult.typeOfHit == RayTraceResult.Type.ENTITY)
        {
            Entity target = hitResult.entityHit;

            return createMobForm(target);
        }

        return null;
    }

    public static MobForm createMobForm(Entity target)
    {
        ResourceLocation key = EntityList.getKey(target);

        if (key == null)
        {
            return null;
        }

        MobForm form = new MobForm();
        NBTTagCompound compound = target.writeToNBT(new NBTTagCompound());

        for (String s : Arrays.asList("Pos", "Motion", "Rotation", "FallDistance", "Fire", "Air", "OnGround", "Invulnerable", "PortalCooldown", "UUID"))
        {
            compound.removeTag(s);
        }

        form.mobID.set(key.toString());
        form.mobNBT.set(compound.toString());

        return form;
    }

    public static Morph getMorph(Entity entity)
    {
        if (entity instanceof IMorphProvider provider)
        {
            return provider.getMorph();
        }

        return null;
    }

    public static void resizeEntity(Entity entity, Form form)
    {
        if (entity instanceof EntityPlayer player)
        {
            boolean custom = form != null && form.hitbox.get();

            player.width = custom ? form.hitboxWidth.get() : 0.6F;
            player.height = custom ? form.hitboxHeight.get() * (player.isSneaking() ? form.hitboxSneakMultiplier.get() : 1F) : player.isElytraFlying() || player.isPlayerSleeping() ? 0.6F : player.isSneaking() ? 1.65F : 1.8F;
            double halfWidth = player.width / 2D;

            player.setEntityBoundingBox(new AxisAlignedBB(player.posX - halfWidth, player.posY, player.posZ - halfWidth, player.posX + halfWidth, player.posY + player.height, player.posZ + halfWidth));
        }
    }

    public Morph(Entity entity)
    {
        this.entity = new MCEntity(entity);
    }

    public Form getForm()
    {
        return this.form;
    }

    public void setForm(Form form)
    {
        if (form == null && this.form != null && this.entity.getMcEntity() instanceof EntityPlayer player)
        {
            this.form.onDemorph(player);
        }

        this.form = form;

        if (this.form != null && this.entity.getMcEntity() instanceof EntityPlayer player)
        {
            this.form.onMorph(player);
            this.form.playMain();
        }

        resizeEntity(this.entity.getMcEntity(), this.form);
    }

    public void update()
    {
        this.entity.update();

        if (this.form != null)
        {
            this.form.update(this.entity);
        }
    }

    public NBTBase toNbt()
    {
        NBTTagCompound compound = new NBTTagCompound();

        if (this.form != null)
        {
            compound.setTag("Form", DataStorageUtils.toNbt(FormUtils.toData(this.form)));
        }

        return compound;
    }

    public void fromNbt(NBTTagCompound compound)
    {
        if (compound.hasKey("Form"))
        {
            MapType map = (MapType) DataStorageUtils.fromNbt(compound.getCompoundTag("Form"));

            this.form = FormUtils.fromData(map);
        }
    }
}
