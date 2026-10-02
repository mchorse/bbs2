package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

public final class UnitSphere
{
    private static final int RINGS = 16;
    private static final int SECTORS = 16;

    private static VertexBuffer vbo;

    private UnitSphere()
    {}

    public static void draw(PoseStack stack, float x, float y, float z, float radius, float r, float g, float b, float a)
    {
        VertexBuffer buffer = get();

        Matrix4f matrix = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(stack.last().pose());

        matrix.translate(x, y, z);
        matrix.scale(radius);

        RenderSystem.setShaderColor(r, g, b, a);

        buffer.bind();
        buffer.drawWithShader(matrix, RenderSystem.getProjectionMatrix(), GameRenderer.getPositionColorShader());
        VertexBuffer.unbind();

        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    private static VertexBuffer get()
    {
        if (vbo == null)
        {
            vbo = new VertexBuffer(VertexBuffer.Usage.STATIC);

            BufferBuilder builder = new BufferBuilder(RINGS * SECTORS * 6 * DefaultVertexFormat.POSITION_COLOR.getVertexSize());

            builder.begin(PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            Draw.sphere(builder, new PoseStack(), 1F, RINGS, SECTORS, 1F, 1F, 1F, 1F);

            vbo.bind();
            vbo.upload(builder.end());
            VertexBuffer.unbind();
        }

        return vbo;
    }
}
