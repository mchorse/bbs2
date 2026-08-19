package mchorse.bbs_mod.forms.structure;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.LightType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.ColorResolver;
import net.minecraft.world.chunk.light.LightingProvider;

@Environment(EnvType.CLIENT)
public class FakeBlockRenderView implements BlockRenderView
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
        this.blockLight = LightmapTextureManager.getBlockLightCoordinates(packedLight);
        this.skyLight = LightmapTextureManager.getSkyLightCoordinates(packedLight);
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
            return Blocks.AIR.getDefaultState();
        }

        BlockState state = this.data.blocks.get(pos.toImmutable());

        /* C&B blocks look solid but have an empty shape without a real BE.
         * Neighbor cull and AO must see air or faces go missing / turn dark. */
        if (state == null || ChiseledStructureMesher.isChiseled(state))
        {
            return Blocks.AIR.getDefaultState();
        }

        return state;
    }

    @Override
    public FluidState getFluidState(BlockPos pos)
    {
        return this.getBlockState(pos).getFluidState();
    }

    @Override
    public float getBrightness(Direction direction, boolean shaded)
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
    public LightingProvider getLightingProvider()
    {
        return null;
    }

    @Override
    public int getColor(BlockPos pos, ColorResolver resolver)
    {
        return this.biome != null ? resolver.getColor(this.biome, pos.getX(), pos.getZ()) : 0xFFFFFFFF;
    }

    @Override
    public int getLightLevel(LightType type, BlockPos pos)
    {
        return type == LightType.SKY ? this.skyLight : this.blockLight;
    }

    @Override
    public int getBaseLightLevel(BlockPos pos, int ambientDarkness)
    {
        return 15;
    }

    @Override
    public int getHeight()
    {
        return 384;
    }

    @Override
    public int getBottomY()
    {
        return -64;
    }
}
