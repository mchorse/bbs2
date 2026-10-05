package mchorse.bbs_mod.graphics;

import mchorse.bbs_mod.client.BBSShaders;

import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.vertex.VertexBuffer;
import mchorse.bbs_mod.graphics.vertex.BufferBuilder;
import net.minecraft.client.renderer.EntityRenderer;
import mchorse.bbs_mod.graphics.vertex.VertexFormat;
import mchorse.bbs_mod.graphics.vertex.VertexFormats;
import mchorse.bbs_mod.graphics.MatrixStack;
import org.joml.Matrix4f;

public final class UnitSphere
{
    private static final int RINGS = 16;
    private static final int SECTORS = 16;

    private static VertexBuffer vbo;

    private UnitSphere()
    {}

    public static void draw(MatrixStack stack, float x, float y, float z, float radius, float r, float g, float b, float a)
    {
        VertexBuffer buffer = get();

        Matrix4f matrix = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(stack.peek().getPositionMatrix());

        matrix.translate(x, y, z);
        matrix.scale(radius);

        RenderSystem.setShaderColor(r, g, b, a);

        buffer.bind();
        buffer.draw(matrix, RenderSystem.getProjectionMatrix(), BBSShaders.getPositionColorProgram());
        VertexBuffer.unbind();

        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    private static VertexBuffer get()
    {
        if (vbo == null)
        {
            vbo = new VertexBuffer(VertexBuffer.Usage.STATIC);

            BufferBuilder builder = new BufferBuilder(RINGS * SECTORS * 6 * VertexFormats.POSITION_COLOR.getVertexSizeByte());

            builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
            Draw.sphere(builder, new MatrixStack(), 1F, RINGS, SECTORS, 1F, 1F, 1F, 1F);

            vbo.bind();
            vbo.upload(builder.end());
            VertexBuffer.unbind();
        }

        return vbo;
    }
}
