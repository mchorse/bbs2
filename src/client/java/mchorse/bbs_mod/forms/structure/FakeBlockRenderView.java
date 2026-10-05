package mchorse.bbs_mod.forms.structure;

import mchorse.bbs_mod.graphics.LightmapTextureManager;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;

import java.util.HashMap;
import java.util.Map;

public class FakeBlockRenderView implements IBlockAccess
{
    private final Map<BlockPos, TileEntity> tiles = new HashMap<>();
    private StructureData data;
    public Biome biome;
    private int light = LightmapTextureManager.MAX_LIGHT_COORDINATE;

    public FakeBlockRenderView(StructureData data)
    {
        this.data = data;
    }

    public void delete()
    {
        for (TileEntity tile : this.tiles.values())
        {
            if (tile != null)
            {
                tile.invalidate();
                tile.setWorld(null);
            }
        }

        this.tiles.clear();
        this.data = null;
        this.biome = null;
    }

    public void setLight(int light)
    {
        this.light = light;
    }

    @Override
    public TileEntity getTileEntity(BlockPos pos)
    {
        if (this.data == null)
        {
            return null;
        }

        if (!this.tiles.containsKey(pos))
        {
            NBTTagCompound tag = this.data.blockEntities.get(pos);
            TileEntity tile = null;

            if (tag != null)
            {
                tag = tag.copy();
                tag.setInteger("x", pos.getX());
                tag.setInteger("y", pos.getY());
                tag.setInteger("z", pos.getZ());
                tile = TileEntity.create(Minecraft.getMinecraft().world, tag);
            }

            this.tiles.put(pos.toImmutable(), tile);
        }

        return this.tiles.get(pos);
    }

    @Override
    public IBlockState getBlockState(BlockPos pos)
    {
        return this.data == null ? Blocks.AIR.getDefaultState() : this.data.blocks.getOrDefault(pos, Blocks.AIR.getDefaultState());
    }

    @Override
    public int getCombinedLight(BlockPos pos, int lightValue)
    {
        return this.light & 0xffff0000 | Math.max(this.light & 65535, lightValue << 4);
    }

    @Override
    public boolean isAirBlock(BlockPos pos)
    {
        IBlockState state = this.getBlockState(pos);

        return state.getBlock().isAir(state, this, pos);
    }

    @Override
    public Biome getBiome(BlockPos pos)
    {
        return this.biome == null ? Biomes.PLAINS : this.biome;
    }

    @Override
    public int getStrongPower(BlockPos pos, EnumFacing side)
    {
        return this.getBlockState(pos).getStrongPower(this, pos, side);
    }

    @Override
    public WorldType getWorldType()
    {
        return WorldType.DEFAULT;
    }

    @Override
    public boolean isSideSolid(BlockPos pos, EnumFacing side, boolean fallback)
    {
        return this.getBlockState(pos).isSideSolid(this, pos, side);
    }
}
