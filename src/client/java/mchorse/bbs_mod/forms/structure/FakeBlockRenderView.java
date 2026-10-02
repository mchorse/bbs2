package mchorse.bbs_mod.forms.structure;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;

@Environment(EnvType.CLIENT)
public class FakeBlockRenderView implements BlockAndTintGetter
{
    private StructureData data;

    public Biome biome;

    private int blockLight = 15;
    private int skyLight = 15;

    public FakeBlockRenderView(StructureData data)
    {
        this.data = data;
    }

    public void delete()
    {
        this.data = null;
        this.biome = null;
    }

    public void setLight(int packedLight)
    {
        this.blockLight = LightCoordsUtil.block(packedLight);
        this.skyLight = LightCoordsUtil.sky(packedLight);
    }

    @Override
    public BlockEntity getBlockEntity(BlockPos pos)
    {
        return null;
    }

    @Override
    public BlockState getBlockState(BlockPos pos)
    {
        if (this.data == null)
        {
            return Blocks.AIR.defaultBlockState();
        }

        BlockState state = this.data.blocks.get(pos.immutable());

        /* C&B blocks look solid but have an empty shape without a real BE.
         * Neighbor cull and AO must see air or faces go missing / turn dark. */
        if (state == null || ChiseledStructureMesher.isChiseled(state))
        {
            return Blocks.AIR.defaultBlockState();
        }

        return state;
    }

    @Override
    public FluidState getFluidState(BlockPos pos)
    {
        return this.getBlockState(pos).getFluidState();
    }

    @Override
    public float getShade(Direction direction, boolean shaded)
    {
        if (!shaded)
        {
            return 1.0F;
        }

        switch (direction)
        {
            case DOWN:
                return 0.5F;
            case UP:
                return 1.0F;
            case NORTH:
            case SOUTH:
                return 0.8F;
            default:
                return 0.6F;
        }
    }

    @Override
    public LevelLightEngine getLightEngine()
    {
        return null;
    }

    @Override
    public int getBlockTint(BlockPos pos, ColorResolver resolver)
    {
        return this.biome != null ? resolver.getColor(this.biome, pos.getX(), pos.getZ()) : 0xFFFFFFFF;
    }

    @Override
    public int getBrightness(LightLayer type, BlockPos pos)
    {
        return type == LightLayer.SKY ? this.skyLight : this.blockLight;
    }

    @Override
    public int getRawBrightness(BlockPos pos, int ambientDarkness)
    {
        return 15;
    }

    @Override
    public int getHeight()
    {
        return 384;
    }

    @Override
    public int getMinBuildHeight()
    {
        return -64;
    }
}
