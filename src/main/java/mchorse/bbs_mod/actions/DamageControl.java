package mchorse.bbs_mod.actions;

import mchorse.bbs_mod.BBSSettings;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

public class DamageControl
{
    private List<BlockCapture> blocks = new ArrayList<>();
    private List<Entity> entities = new ArrayList<>();

    private WorldServer world;

    public int nested;
    public boolean enable;

    public DamageControl(WorldServer world)
    {
        this.world = world;
        this.enable = BBSSettings.damageControl.get();
    }

    public void addBlock(BlockPos pos, IBlockState state, TileEntity entity)
    {
        if (!this.enable)
        {
            return;
        }

        for (int i = 0; i < this.blocks.size(); i++)
        {
            BlockCapture blockCapture = this.blocks.get(i);

            if (blockCapture.pos.equals(pos))
            {
                return;
            }
        }

        this.blocks.add(new BlockCapture(new BlockPos(pos), state, entity == null ? null : entity.writeToNBT(new NBTTagCompound())));
    }

    public void addEntity(Entity entity)
    {
        if (!this.enable)
        {
            return;
        }

        this.entities.add(entity);
    }

    public void restore()
    {
        /* Indexed: setBlockState/entity.remove can re-enter addBlock/addEntity. */
        for (int i = 0; i < this.blocks.size(); i++)
        {
            BlockCapture block = this.blocks.get(i);

            this.world.setBlockState(block.pos, block.lastState, 2);

            if (block.blockEntity != null)
            {
                TileEntity blockEntity = TileEntity.create(this.world, block.blockEntity);

                this.world.setTileEntity(block.pos, blockEntity);
            }
        }

        for (int i = 0; i < this.entities.size(); i++)
        {
            Entity entity = this.entities.get(i);

            if (!entity.isDead)
            {
                entity.setDead();
            }
        }

        this.blocks.clear();
        this.entities.clear();
    }

    private static class BlockCapture
    {
        public BlockPos pos;
        public IBlockState lastState;
        public NBTTagCompound blockEntity;

        public BlockCapture(BlockPos pos, IBlockState lastState, NBTTagCompound blockEntity)
        {
            this.pos = pos;
            this.lastState = lastState;
            this.blockEntity = blockEntity;
        }
    }
}