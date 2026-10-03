package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.graphics.shader.BBSGeometry;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

public final class UnitSphere
{
    private static final int RINGS = 16;
    private static final int SECTORS = 16;

    private static BBSGeometry geometry;

    public static void draw(PoseStack stack, float x, float y, float z, float radius, float r, float g, float b, float a)
    {
        BBSRenderContext context = BBSRenderContext.current();
        Matrix4f matrix = new Matrix4f(context.getModelViewStack().last().pose()).mul(stack.last().pose()).translate(x, y, z).scale(radius);

        try (RenderState state = new RenderState())
        {
            context.setColor(r, g, b, a);
            context.capture(get(), BBSShaders.getColor(), matrix, new Matrix3f());
        }
    }

    private static BBSGeometry get()
    {
        if (geometry == null)
        {
            geometry = BBSGeometry.create(PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR, builder -> Draw.sphere(builder, new PoseStack(), 1F, RINGS, SECTORS, 1F, 1F, 1F, 1F));
        }

        return geometry;
    }

    private UnitSphere()
    {}
}
