package mchorse.bbs_mod.utils.keyframes.factories;

import mchorse.bbs_mod.data.MinecraftData;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.utils.interps.IInterp;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class BlockStateKeyframeFactory implements IKeyframeFactory<BlockState>
{
    @Override
    public BlockState fromData(BaseType data)
    {
        return MinecraftData.readBlockState(data);
    }

    @Override
    public BaseType toData(BlockState value)
    {
        return MinecraftData.writeBlockState(value);
    }

    @Override
    public BlockState createEmpty()
    {
        return Blocks.AIR.defaultBlockState();
    }

    @Override
    public BlockState copy(BlockState value)
    {
        return value;
    }

    @Override
    public BlockState interpolate(BlockState preA, BlockState a, BlockState b, BlockState postB, IInterp interpolation, float x)
    {
        return a;
    }
}
