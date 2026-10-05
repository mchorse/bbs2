package mchorse.bbs_mod.items;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.entity.GunProjectileEntity;
import mchorse.bbs_mod.forms.FormUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class GunItem extends Item
{
    public static Entity actor;

    public GunItem()
    {
        this.setMaxStackSize(1);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer user, EnumHand hand)
    {
        Entity owner = actor == null ? user : actor;
        ItemStack stack = user.getHeldItem(hand);
        GunProperties properties = this.getProperties(stack);

        /* Launch the player */
        if (properties.launch)
        {
            Vec3d rotationVector = owner.getLookVec().scale(properties.launchPower);

            if (properties.launchAdditive)
            {
                owner.addVelocity(rotationVector.x, rotationVector.y, rotationVector.z);
            }
            else
            {
                owner.setVelocity(rotationVector.x, rotationVector.y, rotationVector.z);
            }

            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }

        if (!world.isRemote)
        {
            /* Shoot projectiles */
            int projectiles = Math.max(properties.projectiles, 1);

            for (int i = 0; i < projectiles; i++)
            {
                GunProjectileEntity projectile = new GunProjectileEntity(world);
                float yaw = owner.getRotationYawHead() + (float) (properties.scatterY * (Math.random() - 0.5D));
                float pitch = owner.rotationPitch + (float) (properties.scatterX * (Math.random() - 0.5D));

                projectile.setProperties(properties);
                projectile.setForm(FormUtils.copy(properties.projectileForm));
                projectile.setPosition(owner.posX, owner.posY + owner.getEyeHeight(), owner.posZ);
                projectile.setVelocity(owner, pitch, yaw, 0F, properties.speed, 0F);
                projectile.calculateDimensions();

                world.spawnEntity(projectile);
            }

            if (!properties.cmdFiring.isEmpty())
            {
                owner.getServer().getCommandManager().executeCommand(owner, properties.cmdFiring);
            }
        }

        return new ActionResult<>(EnumActionResult.PASS, stack);
    }

    private GunProperties getProperties(ItemStack stack)
    {
        return GunProperties.get(stack);
    }
}