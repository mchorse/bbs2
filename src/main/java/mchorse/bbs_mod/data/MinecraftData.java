package mchorse.bbs_mod.data;

import com.mojang.datafixers.DSL;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import java.util.function.Supplier;

public class MinecraftData
{
    public static final int LEGACY_DATA_VERSION = 3700;
    private static final ThreadLocal<HolderLookup.Provider> CONTEXT = new ThreadLocal<>();

    private static volatile MinecraftServer server;
    private static Supplier<HolderLookup.Provider> clientRegistries;

    public static void setServer(MinecraftServer server)
    {
        MinecraftData.server = server;
    }

    public static void setClientRegistries(Supplier<HolderLookup.Provider> registries)
    {
        clientRegistries = registries;
    }

    public static HolderLookup.Provider registries()
    {
        HolderLookup.Provider context = CONTEXT.get();

        if (context != null)
        {
            return context;
        }

        MinecraftServer server = MinecraftData.server;

        if (server != null && (server.isSameThread() || clientRegistries == null))
        {
            return server.registryAccess();
        }

        HolderLookup.Provider registries = clientRegistries == null ? null : clientRegistries.get();

        if (registries == null)
        {
            throw new MinecraftDataException("Minecraft item data requires a loaded world's registries");
        }

        return registries;
    }

    public static void withRegistries(HolderLookup.Provider registries, Runnable action)
    {
        HolderLookup.Provider previous = CONTEXT.get();

        CONTEXT.set(registries);

        try
        {
            action.run();
        }
        finally
        {
            if (previous == null)
            {
                CONTEXT.remove();
            }
            else
            {
                CONTEXT.set(previous);
            }
        }
    }

    public static int currentVersion()
    {
        return SharedConstants.getCurrentVersion().dataVersion().version();
    }

    public static CompoundTag upgrade(CompoundTag tag, DSL.TypeReference type)
    {
        CompoundTag copy = tag.copy();
        int version = copy.getIntOr("DataVersion", LEGACY_DATA_VERSION);
        int current = currentVersion();

        if (version > current)
        {
            throw new MinecraftDataException("Minecraft data version " + version + " is newer than supported version " + current);
        }

        copy.remove("DataVersion");

        if (version < current)
        {
            Dynamic<Tag> updated = DataFixers.getDataFixer().update(type, new Dynamic<>(NbtOps.INSTANCE, copy), version, current);

            if (!(updated.getValue() instanceof CompoundTag compound))
            {
                throw new MinecraftDataException("Minecraft data conversion did not produce a compound: " + type.typeName());
            }

            copy = compound;
        }

        copy.putInt("DataVersion", current);

        return copy;
    }

    public static ItemStack readItem(BaseType data)
    {
        CompoundTag tag = compound(data, "item");

        if (tag.isEmpty() || (tag.size() == 1 && tag.contains("DataVersion")))
        {
            return ItemStack.EMPTY;
        }

        return readItem(tag, registries());
    }

    public static ItemStack readItem(CompoundTag tag, HolderLookup.Provider registries)
    {
        CompoundTag upgraded = upgrade(tag, References.ITEM_STACK);

        upgraded.remove("DataVersion");

        return require(ItemStack.OPTIONAL_CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), upgraded), "Cannot read item " + tag.getStringOr("id", "<missing>"));
    }

    public static BaseType writeItem(ItemStack stack)
    {
        if (stack.isEmpty())
        {
            MapType empty = new MapType();

            empty.putInt("DataVersion", currentVersion());

            return empty;
        }

        return versioned(require(ItemStack.CODEC.encodeStart(registries().createSerializationContext(NbtOps.INSTANCE), stack), "Cannot write item " + stack));
    }

    public static BlockState readBlockState(BaseType data)
    {
        CompoundTag tag = upgrade(compound(data, "block state"), References.BLOCK_STATE);

        return require(BlockState.CODEC.parse(NbtOps.INSTANCE, tag), "Cannot read block state " + tag.getStringOr("Name", "<missing>"));
    }

    public static BaseType writeBlockState(BlockState state)
    {
        return versioned(require(BlockState.FULL_CODEC.encodeStart(NbtOps.INSTANCE, state), "Cannot write block state " + state));
    }

    private static BaseType versioned(Tag tag)
    {
        if (!(tag instanceof CompoundTag compound))
        {
            throw new MinecraftDataException("Minecraft data codec did not produce a compound");
        }

        compound.putInt("DataVersion", currentVersion());

        return DataStorageUtils.fromNbt(compound);
    }

    private static CompoundTag compound(BaseType data, String description)
    {
        if (!(DataStorageUtils.toNbt(data) instanceof CompoundTag compound))
        {
            throw new MinecraftDataException("Expected compound for Minecraft " + description);
        }

        return compound;
    }

    private static <T> T require(DataResult<T> result, String description)
    {
        return result.result().orElseThrow(() -> new MinecraftDataException(description + ": " + result.error().map(DataResult.Error::message).orElse("unknown codec error")));
    }
}
