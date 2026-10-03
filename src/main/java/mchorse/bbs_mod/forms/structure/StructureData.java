package mchorse.bbs_mod.forms.structure;

import mchorse.bbs_mod.data.MinecraftData;
import net.minecraft.util.datafix.fixes.References;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

public class StructureData
{
    public Vec3i size = Vec3i.ZERO;
    public final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
    public final Map<BlockPos, CompoundTag> blockEntities = new LinkedHashMap<>();

    public static StructureData parse(CompoundTag template)
    {
        return parse(template, BuiltInRegistries.BLOCK);
    }

    public static StructureData parse(CompoundTag template, HolderGetter<Block> lookup)
    {
        StructureData data = new StructureData();

        if (template == null)
        {
            return data;
        }

        template = MinecraftData.upgrade(template, References.STRUCTURE);
        data.size = readVec3i(template.getListOrEmpty(StructureTemplate.SIZE_TAG));

        ListTag palette = pickPalette(template);
        BlockState[] states = new BlockState[palette.size()];

        for (int i = 0; i < palette.size(); i++)
        {
            states[i] = NbtUtils.readBlockState(lookup, palette.getCompoundOrEmpty(i));
        }

        ListTag blocks = template.getListOrEmpty(StructureTemplate.BLOCKS_TAG);

        for (int i = 0; i < blocks.size(); i++)
        {
            CompoundTag entry = blocks.getCompoundOrEmpty(i);

            if (!entry.contains(StructureTemplate.BLOCK_TAG_STATE) || !entry.getList(StructureTemplate.BLOCK_TAG_POS).isPresent())
            {
                continue;
            }

            int index = entry.getIntOr(StructureTemplate.BLOCK_TAG_STATE, -1);

            if (index < 0 || index >= states.length)
            {
                continue;
            }

            BlockState state = states[index];

            if (state == null || state.isAir())
            {
                continue;
            }

            BlockPos pos = readPos(entry.getListOrEmpty(StructureTemplate.BLOCK_TAG_POS));

            data.blocks.put(pos, state);

            if (entry.getCompound(StructureTemplate.BLOCK_TAG_NBT).isPresent())
            {
                data.blockEntities.put(pos, entry.getCompoundOrEmpty(StructureTemplate.BLOCK_TAG_NBT));
            }
        }

        return data;
    }

    private static ListTag pickPalette(CompoundTag template)
    {
        if (template.getList(StructureTemplate.PALETTE_TAG).isPresent())
        {
            return template.getListOrEmpty(StructureTemplate.PALETTE_TAG);
        }

        if (template.getList(StructureTemplate.PALETTE_LIST_TAG).isPresent())
        {
            ListTag palettes = template.getListOrEmpty(StructureTemplate.PALETTE_LIST_TAG);

            if (!palettes.isEmpty())
            {
                return palettes.getListOrEmpty(0);
            }
        }

        return new ListTag();
    }

    private static Vec3i readVec3i(ListTag list)
    {
        if (list.size() < 3)
        {
            return Vec3i.ZERO;
        }

        return new Vec3i(list.getIntOr(0, 0), list.getIntOr(1, 0), list.getIntOr(2, 0));
    }

    private static BlockPos readPos(ListTag list)
    {
        if (list.size() < 3)
        {
            return BlockPos.ZERO;
        }

        return new BlockPos(list.getIntOr(0, 0), list.getIntOr(1, 0), list.getIntOr(2, 0));
    }
}
