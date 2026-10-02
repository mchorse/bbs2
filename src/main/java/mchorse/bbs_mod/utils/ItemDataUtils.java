package mchorse.bbs_mod.utils;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.MapType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class ItemDataUtils
{
    public static CompoundTag getGunData(ItemStack stack)
    {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    public static void setGunData(ItemStack stack, MapType data)
    {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put("GunData", DataStorageUtils.toNbt(data)));
    }

    public static void setModelData(ItemStack stack, MapType data)
    {
        TypedEntityData<BlockEntityType<?>> previous = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        CompoundTag tag = previous == null ? new CompoundTag() : previous.copyTagWithoutId();

        tag.put("Properties", DataStorageUtils.toNbt(data));
        stack.set(DataComponents.BLOCK_ENTITY_DATA, TypedEntityData.of(BBSMod.MODEL_BLOCK_ENTITY, tag));
    }
}
