package mchorse.bbs_mod.graphics.gui;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.resources.Identifier;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.EnumMap;
import java.util.Map;
import java.util.Locale;

public final class BBSGuiMesh implements GuiElementRenderState
{
    private static final Map<PrimitiveTopology, RenderPipeline> COLOR_PIPELINES = new EnumMap<>(PrimitiveTopology.class);
    private static final Map<PrimitiveTopology, RenderPipeline> TEXTURE_PIPELINES = new EnumMap<>(PrimitiveTopology.class);

    private final float[] positions;
    private final float[] uvs;
    private final int[] colors;
    private final RenderPipeline pipeline;
    private final TextureSetup texture;
    private final ScreenRectangle scissor;
    private final ScreenRectangle bounds;

    private static RenderPipeline pipeline(PrimitiveTopology topology, boolean textured)
    {
        Map<PrimitiveTopology, RenderPipeline> pipelines = textured ? TEXTURE_PIPELINES : COLOR_PIPELINES;

        return pipelines.computeIfAbsent(topology, mode -> RenderPipelines.register(RenderPipeline.builder(textured ? RenderPipelines.GUI_TEXTURED_SNIPPET : RenderPipelines.GUI_SNIPPET).withLocation(Identifier.fromNamespaceAndPath("bbs", "pipeline/gui/" + (textured ? "texture/" : "color/") + mode.name().toLowerCase(Locale.ROOT))).withPrimitiveTopology(mode).withCull(false).build()));
    }

    public BBSGuiMesh(MeshData mesh, TextureSetup texture, ScreenRectangle scissor)
    {
        VertexFormat format = mesh.drawState().format();
        boolean textured = format.equals(DefaultVertexFormat.POSITION_TEX_COLOR);

        if ((!textured && !format.equals(DefaultVertexFormat.POSITION_COLOR)) || mesh.indexBuffer() != null)
        {
            throw new IllegalArgumentException("Unsupported GUI vertex layout");
        }

        int count = mesh.drawState().vertexCount();
        int stride = format.getVertexSize();
        int positionOffset = format.getElement("Position").offset();
        int colorOffset = format.getElement("Color").offset();
        int uvOffset = textured ? format.getElement("UV0").offset() : 0;
        ByteBuffer data = mesh.vertexBuffer().duplicate().order(ByteOrder.nativeOrder());
        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;

        this.positions = new float[count * 3];
        this.uvs = textured ? new float[count * 2] : null;
        this.colors = new int[count];
        this.pipeline = pipeline(mesh.drawState().primitiveTopology(), textured);
        this.texture = texture;
        this.scissor = scissor;

        for (int i = 0; i < count; i++)
        {
            int offset = data.position() + i * stride;
            float x = data.getFloat(offset + positionOffset);
            float y = data.getFloat(offset + positionOffset + 4);
            float z = data.getFloat(offset + positionOffset + 8);

            if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z))
            {
                throw new IllegalArgumentException("Non-finite GUI vertex");
            }

            this.positions[i * 3] = x;
            this.positions[i * 3 + 1] = y;
            this.positions[i * 3 + 2] = z;
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);

            int r = Byte.toUnsignedInt(data.get(offset + colorOffset));
            int g = Byte.toUnsignedInt(data.get(offset + colorOffset + 1));
            int b = Byte.toUnsignedInt(data.get(offset + colorOffset + 2));
            int a = Byte.toUnsignedInt(data.get(offset + colorOffset + 3));

            this.colors[i] = a << 24 | r << 16 | g << 8 | b;

            if (textured)
            {
                this.uvs[i * 2] = data.getFloat(offset + uvOffset);
                this.uvs[i * 2 + 1] = data.getFloat(offset + uvOffset + 4);
            }
        }

        int left = (int) Math.floor(minX);
        int top = (int) Math.floor(minY);
        ScreenRectangle bounds = count == 0 ? null : new ScreenRectangle(left, top, (int) Math.ceil(maxX) - left, (int) Math.ceil(maxY) - top);

        this.bounds = bounds != null && scissor != null ? bounds.intersection(scissor) : bounds;
    }

    @Override
    public void buildVertices(VertexConsumer consumer)
    {
        for (int i = 0; i < this.colors.length; i++)
        {
            consumer.addVertex(this.positions[i * 3], this.positions[i * 3 + 1], this.positions[i * 3 + 2]).setColor(this.colors[i]);

            if (this.uvs != null)
            {
                consumer.setUv(this.uvs[i * 2], this.uvs[i * 2 + 1]);
            }
        }
    }

    @Override
    public RenderPipeline pipeline()
    {
        return this.pipeline;
    }

    @Override
    public TextureSetup textureSetup()
    {
        return this.texture;
    }

    @Override
    public ScreenRectangle scissorArea()
    {
        return this.scissor;
    }

    @Override
    public ScreenRectangle bounds()
    {
        return this.bounds;
    }
}
