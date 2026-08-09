package mchorse.bbs_mod.forms.structure;

import java.util.LinkedHashMap;
import java.util.Map;

import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.resources.Link;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.fluid.FluidState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3i;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.biome.Biome;

@Environment(EnvType.CLIENT)
public class StructureRenderer
{
    public static int renderTimes = 0;

    public StructureStatus status = StructureStatus.UNLOADED;
    public StructureData data;
    public FakeBlockRenderView world;
    public BlockPos size;
    public long lastModified;

    private final Map<BlockPos, BlockEntity> blockEntities = new LinkedHashMap<>();
    private final Random random = Random.create();

    public StructureRenderer(StructureData data, long lastModified)
    {
        this.data = data;
        this.lastModified = lastModified;
        Vec3i s = data.size;
        this.size = new BlockPos(s.getX(), s.getY(), s.getZ());
        this.world = new FakeBlockRenderView(data);
        this.status = StructureStatus.LOADED;
    }

    public void render(MatrixStack matrices, VertexConsumerProvider consumers, StructureForm form, int light, int overlay)
    {
        if (this.status != StructureStatus.LOADED || this.data == null)
        {
            return;
        }

        this.world.setLight(light);
        this.world.biome = resolveBiome(form);

        BlockRenderManager dispatcher = MinecraftClient.getInstance().getBlockRenderManager();
        int w = this.size.getX();
        int d = this.size.getZ();

        matrices.push();
        matrices.translate(-w / 2F, 0F, -d / 2F);

        for (Map.Entry<BlockPos, BlockState> entry : this.data.blocks.entrySet())
        {
            BlockPos pos = entry.getKey();
            BlockState state = entry.getValue();
            FluidState fluid = state.getFluidState();

            if (!fluid.isEmpty())
            {
                this.renderFluid(dispatcher, matrices, consumers, pos, state, fluid);
            }

            if (state.getRenderType() == BlockRenderType.INVISIBLE)
            {
                continue;
            }

            RenderLayer layer = RenderLayers.getBlockLayer(state);
            VertexConsumer consumer = consumers.getBuffer(layer);

            matrices.push();
            matrices.translate(pos.getX(), pos.getY(), pos.getZ());
            dispatcher.renderBlock(state, pos, this.world, matrices, consumer, true, this.random);
            matrices.pop();
        }

        matrices.pop();
    }

    private void renderFluid(BlockRenderManager dispatcher, MatrixStack matrices, VertexConsumerProvider consumers, BlockPos pos, BlockState state, FluidState fluid)
    {
        RenderLayer layer = RenderLayers.getFluidLayer(fluid);

        matrices.push();
        matrices.translate(pos.getX() & ~15, pos.getY() & ~15, pos.getZ() & ~15);

        VertexConsumer consumer = new MatrixVertexConsumer(consumers.getBuffer(layer), matrices.peek());

        dispatcher.renderFluid(pos, this.world, consumer, state, fluid);
        matrices.pop();
    }

    private static Biome resolveBiome(StructureForm form)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc == null || mc.world == null)
        {
            return null;
        }

        Registry<Biome> registry = mc.world.getRegistryManager().get(RegistryKeys.BIOME);
        Link link = form.biome.get();
        Identifier id = link == null ? null : new Identifier(link.source, link.path);
        Biome biome = id == null ? null : registry.get(id);

        if (biome == null)
        {
            Link fallback = StructureForm.DEFAULT_BIOME;

            biome = registry.get(new Identifier(fallback.source, fallback.path));
        }

        return biome;
    }

    public void renderTEs(MatrixStack matrices, VertexConsumerProvider consumers, StructureForm form, float tickDelta, int light, int overlay)
    {
        if (renderTimes >= 10 || this.data == null || this.data.blockEntities.isEmpty())
        {
            return;
        }

        renderTimes++;

        try
        {
            int w = this.size.getX();
            int d = this.size.getZ();
            MinecraftClient mc = MinecraftClient.getInstance();
            BlockEntityRenderDispatcher dispatcher = mc.getBlockEntityRenderDispatcher();

            for (Map.Entry<BlockPos, NbtCompound> entry : this.data.blockEntities.entrySet())
            {
                BlockPos pos = entry.getKey();
                BlockEntity te = this.blockEntities.get(pos);

                if (te == null)
                {
                    BlockState state = this.data.blocks.get(pos);

                    if (state == null)
                    {
                        continue;
                    }

                    te = BlockEntity.createFromNbt(pos, state, entry.getValue());

                    if (te == null)
                    {
                        continue;
                    }

                    this.blockEntities.put(pos, te);
                }

                BlockEntityRenderer<BlockEntity> renderer = dispatcher.get(te);

                if (renderer == null)
                {
                    continue;
                }

                if (te.getWorld() != mc.world)
                {
                    te.setWorld(mc.world);
                }

                matrices.push();
                matrices.translate(pos.getX() - w / 2.0, pos.getY(), pos.getZ() - d / 2.0);

                try
                {
                    renderer.render(te, tickDelta, matrices, consumers, light, overlay);
                }
                catch (Exception ignored)
                {}

                matrices.pop();
            }
        }
        finally
        {
            renderTimes--;
        }
    }

    public void delete()
    {
        if (this.data != null)
        {
            this.data = null;
            this.world = null;
            this.blockEntities.clear();
            this.status = StructureStatus.UNLOADED;
            this.lastModified = 0L;
        }
    }
}
