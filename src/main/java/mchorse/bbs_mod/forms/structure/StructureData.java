package mchorse.bbs_mod.forms.structure;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3i;

public class StructureData
{
    public Vec3i size = new Vec3i(0, 0, 0);
    public final Map<BlockPos, IBlockState> blocks = new LinkedHashMap<>();
    public final Map<BlockPos, NBTTagCompound> blockEntities = new LinkedHashMap<>();

    public static StructureData parse(NBTTagCompound template)
    {
        StructureData data = new StructureData();

        if (template == null)
        {
            return data;
        }

        data.size = readVec3i(template.getTagList("size", 3));

        NBTTagList palette = pickPalette(template);
        IBlockState[] states = new IBlockState[palette.tagCount()];

        for (int i = 0; i < palette.tagCount(); i++)
        {
            states[i] = NBTUtil.readBlockState( palette.getCompoundTagAt(i));
        }

        NBTTagList blocks = template.getTagList("blocks", 10);

        for (int i = 0; i < blocks.tagCount(); i++)
        {
            NBTTagCompound entry = blocks.getCompoundTagAt(i);

            if (!entry.hasKey("state") || !entry.hasKey("pos", 9))
            {
                continue;
            }

            int index = entry.getInteger("state");

            if (index < 0 || index >= states.length)
            {
                continue;
            }

            IBlockState state = states[index];

            if (state == null || state.getBlock() == Blocks.AIR)
            {
                continue;
            }

            BlockPos pos = readPos(entry.getTagList("pos", 3));

            data.blocks.put(pos, state);

            if (entry.hasKey("nbt", 10))
            {
                data.blockEntities.put(pos, entry.getCompoundTag("nbt"));
            }
        }

        return data;
    }

    private static NBTTagList pickPalette(NBTTagCompound template)
    {
        if (template.hasKey("palette", 9))
        {
            return template.getTagList("palette", 10);
        }

        if (template.hasKey("palettes", 9))
        {
            NBTTagList palettes = template.getTagList("palettes", 9);

            if (!palettes.isEmpty())
            {
                return (NBTTagList) palettes.get(0);
            }
        }

        return new NBTTagList();
    }

    private static Vec3i readVec3i(NBTTagList list)
    {
        if (list.tagCount() < 3)
        {
            return new Vec3i(0, 0, 0);
        }

        return new Vec3i(list.getIntAt(0), list.getIntAt(1), list.getIntAt(2));
    }

    private static BlockPos readPos(NBTTagList list)
    {
        if (list.tagCount() < 3)
        {
            return BlockPos.ORIGIN;
        }

        return new BlockPos(list.getIntAt(0), list.getIntAt(1), list.getIntAt(2));
    }
}
