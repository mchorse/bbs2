package mchorse.bbs_mod.cubic.render.vao;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.shader.BBSGeometry;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

public class ModelVAO implements IModelVAO
{
    private static final VertexFormat GEOMETRY = VertexFormat.builder(0).addAttribute("Position", GpuFormat.RGB32_FLOAT).addAttribute("UV0", GpuFormat.RG32_FLOAT).addAttribute("Normal", GpuFormat.RGB32_FLOAT).build();
    private static final VertexFormat INSTANCE = VertexFormat.builder(1).addAttribute("Color", GpuFormat.RGBA32_FLOAT).addAttribute("UV1", GpuFormat.RG32_SINT).addAttribute("UV2", GpuFormat.RG32_SINT).build();

    private final List<Part> parts = new ArrayList<>();
    private BBSGeometry geometry;

    public ModelVAO(ModelVAOData data)
    {
        this.upload(data);
    }

    public void delete()
    {
        if (this.geometry != null)
        {
            this.geometry.close();
            this.geometry = null;
        }
    }

    public List<Part> getParts()
    {
        return this.parts;
    }

    public void addPart(Object element, int first, int count)
    {
        if (count > 0)
        {
            if (first < 0 || first % 3 != 0 || count % 3 != 0 || first > this.geometry.getState().vertexCount() - count)
            {
                throw new IllegalArgumentException("Model part is outside the triangle geometry");
            }

            this.parts.add(new Part(element, first, count));
        }
    }

    public void upload(ModelVAOData data)
    {
        int count = data.vertices().length / 3;

        if (data.vertices().length % 9 != 0 || data.normals().length != data.vertices().length || data.texCoords().length != count * 2)
        {
            throw new IllegalArgumentException("Model vertex attributes have inconsistent lengths");
        }

        ByteBuffer vertices = ByteBuffer.allocate(Math.multiplyExact(count, GEOMETRY.getVertexSize())).order(ByteOrder.nativeOrder());

        for (int i = 0; i < count; i++)
        {
            vertices.putFloat(data.vertices()[i * 3]).putFloat(data.vertices()[i * 3 + 1]).putFloat(data.vertices()[i * 3 + 2]);
            vertices.putFloat(data.texCoords()[i * 2]).putFloat(data.texCoords()[i * 2 + 1]);
            vertices.putFloat(data.normals()[i * 3]).putFloat(data.normals()[i * 3 + 1]).putFloat(data.normals()[i * 3 + 2]);
        }

        BBSGeometry geometry = BBSGeometry.triangles(vertices.flip(), GEOMETRY, true);

        this.delete();
        this.geometry = geometry;
    }

    @Override
    public void render(BBSShader shader, PoseStack stack, float r, float g, float b, float a, int light, int overlay)
    {
        if (this.geometry != null)
        {
            this.render(shader, stack, r, g, b, a, light, overlay, 0, this.geometry.getState().vertexCount());
        }
    }

    private void render(BBSShader shader, PoseStack stack, float r, float g, float b, float a, int light, int overlay, int first, int count)
    {
        if (this.geometry == null || count == 0)
        {
            return;
        }

        BBSRenderContext context = BBSRenderContext.current();
        PoseStack.Pose view = context.getModelViewStack().last();
        Matrix4f modelView = new Matrix4f(view.pose()).mul(stack.last().pose());
        Matrix3f normal = new Matrix3f(view.normal()).mul(stack.last().normal());
        ByteBuffer instance = ByteBuffer.allocate(INSTANCE.getVertexSize()).order(ByteOrder.nativeOrder());

        instance.putFloat(r).putFloat(g).putFloat(b).putFloat(a).putInt(overlay & 0xFFFF).putInt(overlay >>> 16 & 0xFFFF).putInt(light & 0xFFFF).putInt(light >>> 16 & 0xFFFF).flip();
        context.capture(this.geometry, shader, modelView, normal, INSTANCE, instance, first, count);
    }

    public class Part implements IModelVAO
    {
        public final Object element;
        private final int first;
        private final int count;

        private Part(Object element, int first, int count)
        {
            this.element = element;
            this.first = first;
            this.count = count;
        }

        @Override
        public void render(BBSShader shader, PoseStack stack, float r, float g, float b, float a, int light, int overlay)
        {
            ModelVAO.this.render(shader, stack, r, g, b, a, light, overlay, this.first, this.count);
        }
    }
}
