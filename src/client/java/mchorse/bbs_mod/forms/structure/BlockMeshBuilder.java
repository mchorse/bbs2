package mchorse.bbs_mod.forms.structure;

import mchorse.bbs_mod.graphics.MatrixStack;
import mchorse.bbs_mod.graphics.vertex.VertexConsumer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.client.model.pipeline.LightUtil;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;

public class BlockMeshBuilder
{
    private final BufferBuilder buffer = new StructureBufferBuilder();

    public static void emitModel(IBlockState state, MatrixStack matrices, VertexConsumer consumer, int light)
    {
        IBakedModel model = Minecraft.getMinecraft().getBlockRendererDispatcher().getModelForState(state);

        for (EnumFacing side : EnumFacing.values())
        {
            emitQuads(state, model.getQuads(state, side, 0L), matrices, consumer, light);
        }

        emitQuads(state, model.getQuads(state, null, 0L), matrices, consumer, light);
    }

    private static void emitQuads(IBlockState state, List<BakedQuad> quads, MatrixStack matrices, VertexConsumer consumer, int light)
    {
        /* Vertex normals must share the space of the baked positions, because both block shaders
         * transform them with the model view matrix (in films the camera rotation lives in the
         * stack's position matrix, while its normal matrix stays in world space for shading) */
        Matrix3f positionNormal = matrices.peek().getPositionMatrix().normal(new Matrix3f());
        Vector3f vertexNormal = new Vector3f();

        for (BakedQuad quad : quads)
        {
            VertexFormat format = quad.getFormat();
            int[] data = quad.getVertexData();
            /* OptiFine can expand a quad without replacing its stored format. */
            int stride = data.length / 4;
            int uv = format.getUvOffsetById(0) / 4;
            int tint = quad.hasTintIndex() ? Minecraft.getMinecraft().getBlockColors().colorMultiplier(state, null, null, quad.getTintIndex()) : 0xffffff;
            Vector3f normal = new Vector3f();

            for (int i = 0; i < 4; i++)
            {
                int offset = i * stride;
                int color = format.hasColor() ? data[offset + format.getColorOffset() / 4] : -1;
                int packedNormal = format.hasNormal() ? data[offset + format.getNormalOffset() / 4] : 0;

                normal.set((byte) packedNormal, (byte) (packedNormal >> 8), (byte) (packedNormal >> 16));

                if (normal.lengthSquared() == 0F)
                {
                    normal.set(quad.getFace().getXOffset(), quad.getFace().getYOffset(), quad.getFace().getZOffset());
                }

                positionNormal.transform(normal, vertexNormal).normalize();
                matrices.peek().getNormalMatrix().transform(normal).normalize();

                float shade = quad.shouldApplyDiffuseLighting() ? LightUtil.diffuseLight(normal.x, normal.y, normal.z) : 1F;

                consumer.vertex(matrices.peek().getPositionMatrix(), Float.intBitsToFloat(data[offset]), Float.intBitsToFloat(data[offset + 1]), Float.intBitsToFloat(data[offset + 2]));
                consumer.color((int) ((color & 255) * (tint >> 16 & 255) * shade / 255F), (int) ((color >> 8 & 255) * (tint >> 8 & 255) * shade / 255F), (int) ((color >> 16 & 255) * (tint & 255) * shade / 255F), color >>> 24);
                consumer.texture(Float.intBitsToFloat(data[offset + uv]), Float.intBitsToFloat(data[offset + uv + 1]));
                consumer.light(light);
                consumer.normal(vertexNormal.x, vertexNormal.y, vertexNormal.z);
                consumer.next();
            }
        }
    }

    public void emit(IBlockState state, BlockPos pos, IBlockAccess world, MatrixStack matrices, VertexConsumer consumer)
    {
        this.buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);

        try
        {
            Minecraft.getMinecraft().getBlockRendererDispatcher().renderBlock(state, pos, world, this.buffer);
        }
        finally
        {
            this.buffer.finishDrawing();
        }

        VertexFormat format = this.buffer.getVertexFormat();
        ByteBuffer data = this.buffer.getByteBuffer().duplicate().order(ByteOrder.nativeOrder());
        int stride = format.getSize();
        int colorOffset = format.getColorOffset();
        int uvOffset = format.getUvOffsetById(0);
        int lightOffset = format.getUvOffsetById(1);
        Vector3f normal = new Vector3f();
        Vector3f edge = new Vector3f();

        for (int i = 0; i < this.buffer.getVertexCount(); i++)
        {
            int offset = i * stride;

            if (i % 4 == 0 && i + 2 < this.buffer.getVertexCount())
            {
                normal.set(data.getFloat(offset + stride) - data.getFloat(offset), data.getFloat(offset + stride + 4) - data.getFloat(offset + 4), data.getFloat(offset + stride + 8) - data.getFloat(offset + 8));
                edge.set(data.getFloat(offset + stride * 2) - data.getFloat(offset), data.getFloat(offset + stride * 2 + 4) - data.getFloat(offset + 4), data.getFloat(offset + stride * 2 + 8) - data.getFloat(offset + 8));
                normal.cross(edge);

                if (normal.lengthSquared() > 0F)
                {
                    normal.normalize();
                }
            }

            consumer.vertex(matrices.peek().getPositionMatrix(), data.getFloat(offset), data.getFloat(offset + 4), data.getFloat(offset + 8));
            consumer.color(data.get(offset + colorOffset) & 255, data.get(offset + colorOffset + 1) & 255, data.get(offset + colorOffset + 2) & 255, data.get(offset + colorOffset + 3) & 255);
            consumer.texture(data.getFloat(offset + uvOffset), data.getFloat(offset + uvOffset + 4));
            consumer.light(data.getShort(offset + lightOffset) & 65535, data.getShort(offset + lightOffset + 2) & 65535);
            consumer.normal(matrices.peek().getNormalMatrix(), normal.x, normal.y, normal.z);
            consumer.next();
        }

        this.buffer.reset();
    }

    private static class StructureBufferBuilder extends BufferBuilder
    {
        public StructureBufferBuilder()
        {
            super(65536);
        }

        public void putColorMultiplierRgba(float red, float green, float blue, float ambientOcclusion, int vertexIndex)
        {
            /* OptiFine's terrain AO belongs in RGB when the mesh is drawn with entity or UI shaders. */
            this.putColorMultiplier(red * ambientOcclusion, green * ambientOcclusion, blue * ambientOcclusion, vertexIndex);
        }
    }
}
