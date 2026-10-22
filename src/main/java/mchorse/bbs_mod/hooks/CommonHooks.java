package mchorse.bbs_mod.hooks;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.types.AttackActionClip;
import mchorse.bbs_mod.actions.types.blocks.BreakBlockActionClip;
import mchorse.bbs_mod.actions.types.blocks.InteractBlockActionClip;
import mchorse.bbs_mod.actions.types.blocks.PlaceBlockActionClip;
import mchorse.bbs_mod.actions.types.chat.CommandActionClip;
import mchorse.bbs_mod.actions.types.item.ItemDropActionClip;
import mchorse.bbs_mod.actions.types.item.UseBlockItemActionClip;
import mchorse.bbs_mod.actions.types.item.UseItemActionClip;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.morphing.IMorphProvider;
import mchorse.bbs_mod.morphing.Morph;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * Called from bytecode that {@link mchorse.bbs_mod.core.CommonPatches} inserts. Names
 * and signatures must match the descriptors there.
 */
public final class CommonHooks
{

    public static boolean onPlaceBlockAt(boolean placed, ItemStack stack, EntityPlayer user, World world, BlockPos pos, EnumFacing side, float hitX, float hitY, float hitZ, IBlockState state)
    {
        if (placed && user instanceof EntityPlayerMP)
        {
            BBSMod.getActions().addAction((EntityPlayerMP) user, () ->
            {
                PlaceBlockActionClip clip = new PlaceBlockActionClip();

                clip.x.set(pos.getX());
                clip.y.set(pos.getY());
                clip.z.set(pos.getZ());
                clip.state.set(state);

                return clip;
            });
        }

        return placed;
    }

    public static void onUseItem(ItemStack stack, World world, EntityPlayer user, EnumHand hand)
    {
        if (user instanceof EntityPlayerMP)
        {
            BBSMod.getActions().addAction((EntityPlayerMP) user, () ->
            {
                UseItemActionClip clip = new UseItemActionClip();

                clip.itemStack.set(user.getHeldItem(hand).copy());
                clip.hand.set(hand == EnumHand.MAIN_HAND);

                return clip;
            });
        }
    }

    public static void onUseItemOnBlock(ItemStack stack, EntityPlayer user, World world, BlockPos pos, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ)
    {
        if (user instanceof EntityPlayerMP)
        {
            BBSMod.getActions().addAction((EntityPlayerMP) user, () ->
            {
                UseBlockItemActionClip clip = new UseBlockItemActionClip();

                clip.hit.setHitResult(pos, side, hitX, hitY, hitZ);
                clip.itemStack.set(user.getHeldItem(hand).copy());
                clip.hand.set(hand == EnumHand.MAIN_HAND);

                return clip;
            });
        }
    }

    public static void onDamageEntity(EntityLivingBase target, DamageSource source, float amount)
    {
        Entity attacker = source.getTrueSource();

        if (source.getImmediateSource() == attacker && attacker != null && attacker.getClass() == EntityPlayerMP.class)
        {
            BBSMod.getActions().addAction((EntityPlayerMP) attacker, () ->
            {
                AttackActionClip clip = new AttackActionClip();

                clip.damage.set(amount);

                return clip;
            });
        }
    }

    public static Morph createMorph(EntityPlayer player)
    {
        return new Morph(player);
    }

    public static void updateMorph(EntityPlayer player)
    {
        ((IMorphProvider) player).getMorph().update();
    }

    /**
     * Vanilla resets the server player's movement speed base value to the walk speed every tick
     */
    public static float getWalkSpeed(PlayerCapabilities capabilities, EntityPlayer player)
    {
        Form form = ((IMorphProvider) player).getMorph().getForm();
        float speed = form == null ? 0.1F : form.speed.get();

        return speed != 0.1F ? speed : capabilities.getWalkSpeed();
    }

    public static void onWritePlayerNbt(EntityPlayer player, NBTTagCompound nbt)
    {
        nbt.setTag("BBSMorph", ((IMorphProvider) player).getMorph().toNbt());
    }

    public static void onReadPlayerNbt(EntityPlayer player, NBTTagCompound nbt)
    {
        if (nbt.hasKey("BBSMorph"))
        {
            ((IMorphProvider) player).getMorph().fromNbt(nbt.getCompoundTag("BBSMorph"));
        }
    }

    public static void onUpdatePlayerSize(EntityPlayer player)
    {
        Morph morph = ((IMorphProvider) player).getMorph();

        if (morph.getForm() != null && morph.getForm().hitbox.get())
        {
            Morph.resizeEntity(player, morph.getForm());
        }
    }

    public static Float getPlayerEyeHeight(EntityPlayer player)
    {
        Form form = ((IMorphProvider) player).getMorph().getForm();

        if (form != null && form.hitbox.get())
        {
            float height = form.hitboxHeight.get() * (player.isSneaking() ? form.hitboxSneakMultiplier.get() : 1F);

            return form.hitboxEyeHeight.get() * height;
        }

        return null;
    }

    public static EntityItem onDropItem(EntityItem entity, EntityPlayer dropper)
    {
        if (entity != null && dropper instanceof EntityPlayerMP)
        {
            BBSMod.getActions().addAction((EntityPlayerMP) dropper, () ->
            {
                ItemDropActionClip clip = new ItemDropActionClip();

                clip.velocityX.set((float) entity.motionX);
                clip.velocityY.set((float) entity.motionY);
                clip.velocityZ.set((float) entity.motionZ);
                clip.posX.set(entity.posX);
                clip.posY.set(entity.posY);
                clip.posZ.set(entity.posZ);
                clip.itemStack.set(entity.getItem().copy());

                return clip;
            });
        }

        return entity;
    }

    public static void onSlashCommand(NetHandlerPlayServer handler, String command)
    {
        BBSMod.getActions().addAction(handler.player, () ->
        {
            CommandActionClip clip = new CommandActionClip();

            clip.command.set(command);

            return clip;
        });
    }

    public static EnumActionResult processRightClickBlock(PlayerInteractionManager manager, EntityPlayer player, World world, ItemStack stack, EnumHand hand, BlockPos pos, EnumFacing side, float hitX, float hitY, float hitZ, NetHandlerPlayServer handler)
    {
        BBSMod.getActions().addAction(handler.player, () ->
        {
            InteractBlockActionClip clip = new InteractBlockActionClip();

            clip.hit.setHitResult(pos, side, hitX, hitY, hitZ);
            clip.hand.set(hand == EnumHand.MAIN_HAND);

            return clip;
        });

        return manager.processRightClickBlock(player, world, stack, hand, pos, side, hitX, hitY, hitZ);
    }

    public static void onSpawnEntity(Entity entity)
    {
        BBSMod.getActions().spawnedEntity(entity);
    }

    public static void onSetBlockState(World world, BlockPos pos, IBlockState state, int flags)
    {
        if (world instanceof WorldServer)
        {
            BBSMod.getActions().changedBlock(pos, world.getBlockState(pos), world.getTileEntity(pos));
        }
    }

    public static void onBlockBreakProgress(World world, int entityId, BlockPos pos, int progress)
    {
        if (!(world instanceof WorldServer))
        {
            return;
        }

        Entity entity = world.getEntityByID(entityId);

        if (entity instanceof EntityPlayerMP)
        {
            BBSMod.getActions().addAction((EntityPlayerMP) entity, () ->
            {
                BreakBlockActionClip clip = new BreakBlockActionClip();

                clip.x.set(pos.getX());
                clip.y.set(pos.getY());
                clip.z.set(pos.getZ());
                clip.progress.set(progress);

                return clip;
            });
        }
    }

    private CommonHooks()
    {}
}
