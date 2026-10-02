package mchorse.bbs_mod.utils;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.MinecraftData;
import mchorse.bbs_mod.data.types.MapType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.entity.BlockEntityType;
import java.util.StringJoiner;

public class ItemDataUtils
{
    public static String getItemArgument(ItemStack stack)
    {
        String id = stack.typeHolder().getRegisteredName();
        Tag encoded = DataComponentPatch.CODEC.encodeStart(MinecraftData.registries().createSerializationContext(NbtOps.INSTANCE), stack.getComponentsPatch()).getOrThrow();

        if (!(encoded instanceof CompoundTag components) || components.isEmpty())
        {
            return id;
        }

        StringJoiner arguments = new StringJoiner(",", "[", "]");

        for (String key : components.keySet())
        {
            arguments.add(key.startsWith("!") ? key : key + "=" + components.get(key));
        }

        return id + arguments;
    }

    public static CompoundTag getGunData(ItemStack stack)
    {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    public static CompoundTag getModelData(ItemStack stack)
    {
        TypedEntityData<BlockEntityType<?>> data = stack.get(DataComponents.BLOCK_ENTITY_DATA);

        return data == null ? new CompoundTag() : data.copyTagWithoutId();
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
