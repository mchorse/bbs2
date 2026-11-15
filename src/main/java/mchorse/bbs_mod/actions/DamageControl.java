package mchorse.bbs_mod.actions;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.entity.ActorEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Snapshot of the blocks and entities that changed in one world. Holders {@link #acquire(Object)}
 * and {@link #release(Object)} it by identity, and the world is restored when the last holder
 * releases it.
 */
public class DamageControl
{
    private static final int PRUNE_FLOOR = 256;

    private Map<BlockPos, BlockCapture> blocks = new LinkedHashMap<>();
    private List<Entity> entities = new ArrayList<>();
    private int pruneAt = PRUNE_FLOOR;

    private Set<Object> owners = Collections.newSetFromMap(new IdentityHashMap<>());

    private ServerLevel world;

    public boolean enable;

    public DamageControl(ServerLevel world)
    {
        this.world = world;
        this.enable = BBSSettings.damageControl.get();
    }

    public void acquire(Object owner)
    {
        this.owners.add(owner);
    }

    /**
     * Release a hold, and return true when it was the last one. Releasing a hold that is not
     * held does nothing, so a playback that stops twice does not restore the world twice.
     */
    public boolean release(Object owner)
    {
        this.owners.remove(owner);

        return this.owners.isEmpty();
    }

    public void addBlock(BlockPos pos, BlockState state, BlockEntity entity)
    {
        if (!this.enable || this.blocks.containsKey(pos))
        {
            return;
        }

        /* The world can reuse a mutable position between calls */
        BlockPos key = pos.immutable();

        this.blocks.put(key, new BlockCapture(key, state, entity == null ? null : entity.saveWithFullMetadata(this.world.registryAccess())));
    }

    public void addEntity(Entity entity)
    {
        /* Actors belong to their playback, which discards them on stop. If they are captured here,
         * a restore of a snapshot that another film holds removes them in the middle of playback. */
        if (!this.enable || entity instanceof ActorEntity)
        {
            return;
        }

        if (this.entities.size() >= this.pruneAt)
        {
            this.entities.removeIf(Entity::isRemoved);
            this.pruneAt = Math.max(PRUNE_FLOOR, this.entities.size() * 2);
        }

        this.entities.add(entity);
    }

    /**
     * Put the world back. The caller must remove this snapshot from the manager first, because
     * a restored block is a block change too. Each entry is restored on its own, so one entry
     * that fails does not stop the others.
     */
    public void restore()
    {
        try
        {
            for (BlockCapture block : new ArrayList<>(this.blocks.values()))
            {
                this.restoreBlock(block);
            }

            for (Entity entity : new ArrayList<>(this.entities))
            {
                try
                {
                    if (!entity.isRemoved())
                    {
                        entity.remove(Entity.RemovalReason.DISCARDED);
                    }
                }
                catch (Exception e)
                {
                    e.printStackTrace();
                }
            }
        }
        finally
        {
            this.blocks.clear();
            this.entities.clear();
            this.pruneAt = PRUNE_FLOOR;
        }
    }

    private void restoreBlock(BlockCapture block)
    {
        try
        {
            this.world.setBlock(block.pos, block.lastState, 2);

            if (block.blockEntity != null)
            {
                BlockEntity blockEntity = BlockEntity.loadStatic(block.pos, block.lastState, block.blockEntity, this.world.registryAccess());

                /* Null when the block entity type does not exist anymore */
                if (blockEntity != null)
                {
                    this.world.setBlockEntity(blockEntity);
                }
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    private static class BlockCapture
    {
        public BlockPos pos;
        public BlockState lastState;
        public CompoundTag blockEntity;

        public BlockCapture(BlockPos pos, BlockState lastState, CompoundTag blockEntity)
        {
            this.pos = pos;
            this.lastState = lastState;
            this.blockEntity = blockEntity;
        }
    }
}
