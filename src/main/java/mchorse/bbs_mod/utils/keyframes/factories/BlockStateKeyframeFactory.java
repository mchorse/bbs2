package mchorse.bbs_mod.utils.keyframes.factories;

import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.utils.interps.IInterp;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;


public class BlockStateKeyframeFactory implements IKeyframeFactory<IBlockState>
{
    @Override
    public IBlockState fromData(BaseType data)
    {
        NBTBase tag = DataStorageUtils.toNbt(data);

        return tag instanceof NBTTagCompound ? NBTUtil.readBlockState((NBTTagCompound) tag) : Blocks.AIR.getDefaultState();
    }

    @Override
    public BaseType toData(IBlockState value)
    {
        return DataStorageUtils.fromNbt(NBTUtil.writeBlockState(new NBTTagCompound(), value));
    }

    @Override
    public IBlockState createEmpty()
    {
        return Blocks.AIR.getDefaultState();
    }

    @Override
    public IBlockState copy(IBlockState value)
    {
        return value;
    }

    @Override
    public IBlockState interpolate(IBlockState preA, IBlockState a, IBlockState b, IBlockState postB, IInterp interpolation, float x)
    {
        return a;
    }
}