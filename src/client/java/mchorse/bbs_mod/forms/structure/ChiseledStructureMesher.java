package mchorse.bbs_mod.forms.structure;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Bakes Chisels and Bits voxels into a structure form.
 */
@Environment(EnvType.CLIENT)
public final class ChiseledStructureMesher
{
    public static final String MOD_ID = "chiselsandbits";

    private static final Identifier CHISELED_ITEM = Identifier.fromNamespaceAndPath(MOD_ID, "chiseled_block");
    private static final String CHISELED_DATA = "chiseledData";

    /* Look up methods on public C&B API types. Implementation classes such as
     * SingleBlockMultiStateItemStack.StateEntry are private and cannot be invoked. */
    private static final Method CREATE_ITEM_STACK = apiMethod("mod.chiselsandbits.api.item.multistate.IMultiStateItem", "createItemStack", ItemStack.class);
    private static final Method STREAM = apiMethod("mod.chiselsandbits.api.multistate.accessor.IAreaAccessor", "stream");
    private static final Method GET_BLOCK_INFORMATION = apiMethod("mod.chiselsandbits.api.multistate.accessor.IStateEntryInfo", "getBlockInformation");
    private static final Method GET_START_POINT = apiMethod("mod.chiselsandbits.api.multistate.accessor.IStateEntryInfo", "getStartPoint");
    private static final Method IS_AIR = apiMethod("mod.chiselsandbits.api.blockinformation.IBlockInformation", "isAir");
    private static final Method GET_BLOCK_STATE = apiMethod("mod.chiselsandbits.api.blockinformation.IBlockInformation", "getBlockState");
    private static final Method GENERATE_QUADS = findGenerateQuads();

    public static boolean isChiseled(BlockState state)
    {
        if (state == null)
        {
            return false;
        }

        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());

        if (!MOD_ID.equals(id.getNamespace()))
        {
            return false;
        }

        String path = id.getPath();

        return path.equals("chiseled") || (path.startsWith("chiseled") && !path.contains("printer"));
    }

    public static boolean tryEmit(BlockState state, BlockPos pos, CompoundTag blockEntityNbt, BlockAndTintGetter world, ModelBlockRenderer renderer, BlockQuadOutput output)
    {
        if (!isChiseled(state))
        {
            return false;
        }

        if (blockEntityNbt == null)
        {
            System.out.println("[C&B structure] " + pos.toShortString() + " " + BuiltInRegistries.BLOCK.getKey(state.getBlock()) + " has no block-entity NBT");

            return false;
        }

        if (state.getRenderShape() == RenderShape.INVISIBLE)
        {
            return true;
        }

        ItemStack stack = createStack(state, blockEntityNbt);

        if (stack.isEmpty())
        {
            System.out.println("[C&B structure] " + pos.toShortString() + " could not build item stack. nbt keys=" + blockEntityNbt.keySet());

            return false;
        }

        Object multiState = createMultiState(stack);

        int faces = emitGreedyMesh(multiState, output, world, pos, state, renderer);

        return faces > 0;
    }

    private static ItemStack createStack(BlockState state, CompoundTag blockEntityNbt)
    {
        Item item = state.getBlock().asItem();

        if (item == Items.AIR)
        {
            item = BuiltInRegistries.ITEM.getValue(CHISELED_ITEM);
        }

        if (item == null || item == Items.AIR)
        {
            return ItemStack.EMPTY;
        }

        CompoundTag payload = payloadFromBlockEntity(blockEntityNbt);

        if (payload.isEmpty())
        {
            return ItemStack.EMPTY;
        }

        ItemStack stack = new ItemStack(item);

        CompoundTag custom = new CompoundTag();

        custom.put(CHISELED_DATA, payload);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(custom));

        return stack;
    }

    private static CompoundTag payloadFromBlockEntity(CompoundTag nbt)
    {
        if (nbt.getInt("version").isPresent() && nbt.getCompound("data").isPresent())
        {
            CompoundTag payload = new CompoundTag();

            payload.putInt("version", nbt.getIntOr("version", 0));
            payload.put("data", nbt.getCompoundOrEmpty("data").copy());

            return payload;
        }

        if (nbt.getCompound(CHISELED_DATA).isPresent())
        {
            return nbt.getCompoundOrEmpty(CHISELED_DATA).copy();
        }

        CompoundTag payload = nbt.copy();

        payload.remove("id");
        payload.remove("x");
        payload.remove("y");
        payload.remove("z");
        payload.remove("keepPacked");

        return payload;
    }

    private static Object createMultiState(ItemStack stack)
    {
        try
        {
            if (CREATE_ITEM_STACK == null)
            {
                throw new IllegalStateException("IMultiStateItem.createItemStack not found");
            }

            return CREATE_ITEM_STACK.invoke(stack.getItem(), stack);
        }
        catch (Exception e)
        {
            System.out.println("[C&B structure] createItemStack failed: " + e);

            return null;
        }
    }

    private static int emitGreedyMesh(Object multiState, BlockQuadOutput output, BlockAndTintGetter world, BlockPos pos, BlockState chiseledState, ModelBlockRenderer renderer)
    {
        if (multiState == null || STREAM == null || GENERATE_QUADS == null)
        {
            return 0;
        }

        try
        {
            int size = bitsPerSide();
            Object[][][] infos = new Object[size][size][size];

            Stream<?> stream = (Stream<?>) STREAM.invoke(multiState);

            stream.forEach((entry) ->
            {
                Object info = blockInformation(entry);

                if (bitStateFromInfo(info) == null)
                {
                    return;
                }

                int[] index = bitIndex(entry, size);

                if (index != null)
                {
                    infos[index[0]][index[1]][index[2]] = info;
                }
            });

            Object[] faces = buildGreedyFaces(infos, size);

            for (Object face : faces)
            {
                Object info = face.getClass().getMethod("faceValue").invoke(face);
                BlockState bitState = bitStateFromInfo(info);
                Direction direction = (Direction) face.getClass().getMethod("normalDirection").invoke(face);
                Vector3f from = (Vector3f) face.getClass().getMethod("lowerLeft").invoke(face);
                Vector3f to = (Vector3f) face.getClass().getMethod("upperRight").invoke(face);
                List<BakedQuad> faceQuads = new ArrayList<>();
                ChunkSectionLayer layer = layerFor(bitState);

                GENERATE_QUADS.invoke(null, faceQuads, 0L, layer, info, direction, from, to);

                if (!faceQuads.isEmpty())
                {
                    renderer.tesselateBlock(output, pos.getX(), pos.getY(), pos.getZ(), world, pos, chiseledState, new QuadModel(faceQuads), 0L);
                }
            }

            return faces.length;
        }
        catch (Exception e)
        {
            System.out.println("[C&B structure] greedy mesh failed: " + e);

            return 0;
        }
    }

    private static Object[] buildGreedyFaces(Object[][][] infos, int size) throws Exception
    {
        Class<?> builder = Class.forName("mod.chiselsandbits.client.model.meshing.GreedyMeshBuilder");
        Class<?> provider = Class.forName("mod.chiselsandbits.client.model.meshing.GreedyMeshBuilder$MaterialProvider");
        Object air = Class.forName("mod.chiselsandbits.api.blockinformation.IBlockInformation").getField("AIR").get(null);
        Object material = Proxy.newProxyInstance(provider.getClassLoader(), new Class[] {provider}, (proxy, method, args) ->
        {
            if (!"getMaterial".equals(method.getName()))
            {
                return null;
            }

            int x = (Integer) args[0];
            int y = (Integer) args[1];
            int z = (Integer) args[2];

            if (!inside(x, y, z, size) || infos[x][y][z] == null)
            {
                return air;
            }

            return infos[x][y][z];
        });

        return (Object[]) builder.getMethod("buildMesh", provider).invoke(null, material);
    }

    private static Object blockInformation(Object entry)
    {
        try
        {
            return GET_BLOCK_INFORMATION == null ? null : GET_BLOCK_INFORMATION.invoke(entry);
        }
        catch (Exception e)
        {
            return null;
        }
    }

    private static BlockState bitStateFromInfo(Object info)
    {
        try
        {
            if (info == null || IS_AIR == null || GET_BLOCK_STATE == null || (Boolean) IS_AIR.invoke(info))
            {
                return null;
            }

            return (BlockState) GET_BLOCK_STATE.invoke(info);
        }
        catch (Exception e)
        {
            return null;
        }
    }

    private static int[] bitIndex(Object entry, int size)
    {
        try
        {
            if (GET_START_POINT == null)
            {
                return null;
            }

            Vec3 start = (Vec3) GET_START_POINT.invoke(entry);

            return new int[] {
                clampBit((int) Math.floor(start.x * size + 1.0E-6), size),
                clampBit((int) Math.floor(start.y * size + 1.0E-6), size),
                clampBit((int) Math.floor(start.z * size + 1.0E-6), size)
            };
        }
        catch (Exception e)
        {
            return null;
        }
    }

    private static int clampBit(int value, int size)
    {
        return Math.max(0, Math.min(size - 1, value));
    }

    private static boolean inside(int x, int y, int z, int size)
    {
        return x >= 0 && y >= 0 && z >= 0 && x < size && y < size && z < size;
    }

    private static Method findGenerateQuads()
    {
        if (!FabricLoader.getInstance().isModLoaded(MOD_ID))
        {
            return null;
        }

        try
        {
            Class<?> information = Class.forName("mod.chiselsandbits.api.blockinformation.IBlockInformation");
            Method method = Class.forName("mod.chiselsandbits.client.util.QuadGenerationUtils").getMethod(
                "generateQuads",
                List.class,
                long.class,
                ChunkSectionLayer.class,
                information,
                Direction.class,
                Vector3f.class,
                Vector3f.class
            );

            method.setAccessible(true);

            return method;
        }
        catch (Exception e)
        {
            System.out.println("[C&B structure] QuadGenerationUtils.generateQuads missing: " + e);

            return null;
        }
    }

    private static Method apiMethod(String className, String name, Class<?>... parameters)
    {
        if (!FabricLoader.getInstance().isModLoaded(MOD_ID))
        {
            return null;
        }

        try
        {
            Method method = Class.forName(className).getMethod(name, parameters);

            method.setAccessible(true);

            return method;
        }
        catch (Exception e)
        {
            System.out.println("[C&B structure] missing " + className + "." + name + ": " + e);

            return null;
        }
    }

    private static int bitsPerSide()
    {
        try
        {
            Class<?> type = Class.forName("mod.chiselsandbits.api.multistate.StateEntrySize");
            Object current = type.getMethod("current").invoke(null);

            return (Integer) current.getClass().getMethod("getBitsPerBlockSide").invoke(current);
        }
        catch (Exception e)
        {
            return 16;
        }
    }

    private static ChunkSectionLayer layerFor(BlockState state)
    {
        if (state != null)
        {
            List<BlockStateModelPart> parts = new ArrayList<>();

            Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state).collectParts(RandomSource.create(0L), parts);

            for (BlockStateModelPart part : parts)
            {
                for (Direction face : Direction.values())
                {
                    if (!part.getQuads(face).isEmpty())
                    {
                        return part.getQuads(face).getFirst().materialInfo().layer();
                    }
                }

                if (!part.getQuads(null).isEmpty())
                {
                    return part.getQuads(null).getFirst().materialInfo().layer();
                }
            }
        }

        return ChunkSectionLayer.SOLID;
    }

    private ChiseledStructureMesher()
    {}

    private static class QuadModel implements BlockStateModel, BlockStateModelPart
    {
        private final Map<Direction, List<BakedQuad>> faces = new EnumMap<>(Direction.class);
        private final Material.Baked material;
        private final int flags;

        private QuadModel(List<BakedQuad> quads)
        {
            this.material = new Material.Baked(quads.getFirst().materialInfo().sprite(), false);
            this.flags = quads.stream().mapToInt(quad -> quad.materialInfo().flags()).reduce(0, (left, right) -> left | right);

            for (BakedQuad quad : quads)
            {
                this.faces.computeIfAbsent(quad.direction(), direction -> new ArrayList<>()).add(quad);
            }
        }

        @Override
        public void collectParts(RandomSource random, List<BlockStateModelPart> parts)
        {
            parts.add(this);
        }

        @Override
        public Material.Baked particleMaterial()
        {
            return this.material;
        }

        @Override
        public int materialFlags()
        {
            return this.flags;
        }

        @Override
        public List<BakedQuad> getQuads(Direction direction)
        {
            return this.faces.getOrDefault(direction, List.of());
        }

        @Override
        public boolean useAmbientOcclusion()
        {
            return true;
        }
    }
}
