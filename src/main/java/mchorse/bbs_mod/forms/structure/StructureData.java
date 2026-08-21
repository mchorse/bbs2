package mchorse.bbs_mod.forms.structure;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryEntryLookup;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3i;

public class StructureData
{
    public Vec3i size = Vec3i.ZERO;
    public final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
    public final Map<BlockPos, NbtCompound> blockEntities = new LinkedHashMap<>();

    public static StructureData parse(NbtCompound template)
    {
        return parse(template, Registries.BLOCK.getReadOnlyWrapper());
    }

    public static StructureData parse(NbtCompound template, RegistryEntryLookup<Block> lookup)
    {
        StructureData data = new StructureData();

        if (template == null)
        {
            return data;
        }

        data.size = readVec3i(template.getList(StructureTemplate.SIZE_KEY, NbtElement.INT_TYPE));

        NbtList palette = pickPalette(template);
        BlockState[] states = new BlockState[palette.size()];

        for (int i = 0; i < palette.size(); i++)
        {
            states[i] = NbtHelper.toBlockState(lookup, palette.getCompound(i));
        }

        NbtList blocks = template.getList(StructureTemplate.BLOCKS_KEY, NbtElement.COMPOUND_TYPE);

        for (int i = 0; i < blocks.size(); i++)
        {
            NbtCompound entry = blocks.getCompound(i);

            if (!entry.contains(StructureTemplate.BLOCKS_STATE_KEY) || !entry.contains(StructureTemplate.BLOCKS_POS_KEY, NbtElement.LIST_TYPE))
            {
                continue;
            }

            int index = entry.getInt(StructureTemplate.BLOCKS_STATE_KEY);

            if (index < 0 || index >= states.length)
            {
                continue;
            }

            BlockState state = states[index];

            if (state == null || state.isAir())
            {
                continue;
            }

            BlockPos pos = readPos(entry.getList(StructureTemplate.BLOCKS_POS_KEY, NbtElement.INT_TYPE));

            data.blocks.put(pos, state);

            if (entry.contains(StructureTemplate.BLOCKS_NBT_KEY, NbtElement.COMPOUND_TYPE))
            {
                data.blockEntities.put(pos, entry.getCompound(StructureTemplate.BLOCKS_NBT_KEY));
            }
        }

        return data;
    }

    private static NbtList pickPalette(NbtCompound template)
    {
        if (template.contains(StructureTemplate.PALETTE_KEY, NbtElement.LIST_TYPE))
        {
            return template.getList(StructureTemplate.PALETTE_KEY, NbtElement.COMPOUND_TYPE);
        }

        if (template.contains(StructureTemplate.PALETTES_KEY, NbtElement.LIST_TYPE))
        {
            NbtList palettes = template.getList(StructureTemplate.PALETTES_KEY, NbtElement.LIST_TYPE);

            if (!palettes.isEmpty())
            {
                return palettes.getList(0);
            }
        }

        return new NbtList();
    }

    private static Vec3i readVec3i(NbtList list)
    {
        if (list.size() < 3)
        {
            return Vec3i.ZERO;
        }

        return new Vec3i(list.getInt(0), list.getInt(1), list.getInt(2));
    }

    private static BlockPos readPos(NbtList list)
    {
        if (list.size() < 3)
        {
            return BlockPos.ORIGIN;
        }

        return new BlockPos(list.getInt(0), list.getInt(1), list.getInt(2));
    }
}
