package mchorse.bbs_mod.forms.structure;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BasicBakedModel;
import net.minecraft.client.render.model.json.ModelOverrideList;
import net.minecraft.client.render.model.json.ModelTransformation;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;
import org.joml.Vector3f;

/**
 * Bakes Chisels and Bits voxels into a structure form.
 */
@Environment(EnvType.CLIENT)
public final class ChiseledStructureMesher
{
    public static final String MOD_ID = "chiselsandbits";

    private static final Identifier CHISELED_ITEM = Identifier.of(MOD_ID, "chiseled_block");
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

    private ChiseledStructureMesher()
    {}

    public static boolean isChiseled(BlockState state)
    {
        if (state == null)
        {
            return false;
        }

        Identifier id = Registries.BLOCK.getId(state.getBlock());

        if (!MOD_ID.equals(id.getNamespace()))
        {
            return false;
        }

        String path = id.getPath();

        return path.equals("chiseled") || (path.startsWith("chiseled") && !path.contains("printer"));
    }

    public static boolean tryEmit(
        BlockState state,
        BlockPos pos,
        NbtCompound blockEntityNbt,
        BlockRenderView world,
        BlockRenderManager dispatcher,
        MatrixStack matrices,
        Function<RenderLayer, VertexConsumer> source,
        Random random)
    {
        if (!isChiseled(state))
        {
            return false;
        }

        if (blockEntityNbt == null)
        {
            System.out.println("[C&B structure] " + pos.toShortString() + " " + Registries.BLOCK.getId(state.getBlock()) + " has no block-entity NBT");

            return false;
        }

        if (state.getRenderType() == BlockRenderType.INVISIBLE)
        {
            return true;
        }

        ItemStack stack = createStack(state, blockEntityNbt);

        if (stack.isEmpty())
        {
            System.out.println("[C&B structure] " + pos.toShortString() + " could not build item stack. nbt keys=" + blockEntityNbt.getKeys());

            return false;
        }

        Object multiState = createMultiState(stack);

        matrices.push();
        matrices.translate(pos.getX(), pos.getY(), pos.getZ());

        int faces = emitGreedyMesh(multiState, matrices, source, world, pos, state, dispatcher, random);

        matrices.pop();

        return faces > 0;
    }

    private static ItemStack createStack(BlockState state, NbtCompound blockEntityNbt)
    {
        Item item = state.getBlock().asItem();

        if (item == Items.AIR)
        {
            item = Registries.ITEM.get(CHISELED_ITEM);
        }

        if (item == Items.AIR)
        {
            return ItemStack.EMPTY;
        }

        NbtCompound payload = payloadFromBlockEntity(blockEntityNbt);

        if (payload.isEmpty())
        {
            return ItemStack.EMPTY;
        }

        ItemStack stack = new ItemStack(item);

        NbtCompound root = new NbtCompound();

        root.put(CHISELED_DATA, payload);
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(root));

        return stack;
    }

    private static NbtCompound payloadFromBlockEntity(NbtCompound nbt)
    {
        if (nbt.contains("version", NbtElement.INT_TYPE) && nbt.contains("data", NbtElement.COMPOUND_TYPE))
        {
            NbtCompound payload = new NbtCompound();

            payload.putInt("version", nbt.getInt("version"));
            payload.put("data", nbt.getCompound("data"));

            return payload;
        }

        if (nbt.contains(CHISELED_DATA, NbtElement.COMPOUND_TYPE))
        {
            return nbt.getCompound(CHISELED_DATA);
        }

        NbtCompound payload = nbt.copy();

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

    private static int emitGreedyMesh(Object multiState, MatrixStack matrices, Function<RenderLayer, VertexConsumer> source, BlockRenderView world, BlockPos pos, BlockState chiseledState, BlockRenderManager dispatcher, Random random)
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
                RenderLayer layer = bitState == null ? RenderLayer.getSolid() : RenderLayers.getBlockLayer(bitState);

                GENERATE_QUADS.invoke(null, faceQuads, 0L, layer, info, direction, from, to);

                if (!faceQuads.isEmpty())
                {
                    dispatcher.getModelRenderer().render(
                        world,
                        modelFor(faceQuads),
                        chiseledState,
                        pos,
                        matrices,
                        source.apply(layer),
                        true,
                        random,
                        0L,
                        OverlayTexture.DEFAULT_UV);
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

            Vec3d start = (Vec3d) GET_START_POINT.invoke(entry);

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
        try
        {
            Class<?> information = Class.forName("mod.chiselsandbits.api.blockinformation.IBlockInformation");
            Method method = Class.forName("mod.chiselsandbits.client.util.QuadGenerationUtils").getMethod(
                "generateQuads",
                List.class,
                long.class,
                RenderLayer.class,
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

    private static BakedModel modelFor(List<BakedQuad> quads)
    {
        Map<Direction, List<BakedQuad>> faces = new EnumMap<>(Direction.class);
        List<BakedQuad> general = new ArrayList<>();

        for (Direction direction : Direction.values())
        {
            faces.put(direction, new ArrayList<>());
        }

        for (BakedQuad quad : quads)
        {
            Direction face = quad.getFace();

            if (face == null)
            {
                general.add(quad);
            }
            else
            {
                faces.get(face).add(quad);
            }
        }

        return new BasicBakedModel(general, faces, true, true, false, quads.get(0).getSprite(), ModelTransformation.NONE, ModelOverrideList.EMPTY);
    }
}
