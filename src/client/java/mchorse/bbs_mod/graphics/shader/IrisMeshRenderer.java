package mchorse.bbs_mod.graphics.shader;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.buffers.TransientMemory;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormatElement;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import mchorse.bbs_mod.utils.iris.IrisUtils;
import net.irisshaders.iris.pipeline.IrisPipelines;
import net.irisshaders.iris.pipeline.programs.ShaderKey;
import net.irisshaders.iris.vertices.IrisVertexFormats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class IrisMeshRenderer
{
    private static final VertexFormat STRUCTURE_LIGHT = instanceFormat("UV2");
    private static final VertexFormat STRUCTURE_FORMAT = vertexFormat(STRUCTURE_LIGHT);
    private static final VertexFormat MODEL_INSTANCE = instanceFormat("Color", "UV1", "UV2");
    private static final VertexFormat MODEL_FORMAT = vertexFormat(MODEL_INSTANCE);
    private static final Map<PipelineKey, RenderPipeline> PIPELINES = new HashMap<>();

    public static BBSMesh.Prepared prepare(BBSMesh mesh, CommandEncoder encoder, Map<String, TextureViewAndSampler> samplers)
    {
        if (!IrisUtils.shouldOverrideShaders())
        {
            return null;
        }

        String program = mesh.shader.getId().getPath();
        boolean model = program.equals("core/model") || program.equals("core/framebuffer");
        boolean unlit = program.equals("core/unlit") || program.equals("core/texture");
        boolean structure = program.equals("core/structure");
        boolean particles = program.equals("core/particles");

        if ((!model && !unlit && !structure && !particles) || (mesh.meshState.primitiveTopology() != PrimitiveTopology.TRIANGLES && mesh.meshState.primitiveTopology() != PrimitiveTopology.QUADS))
        {
            return null;
        }

        TransientMemory memory = encoder.transientMemory();
        boolean cachedStructure = structure && mesh.instanceData == null;
        boolean cachedModel = (model || unlit) && canCacheModel(mesh);
        boolean cached = cachedStructure || cachedModel;
        VertexFormat format = cachedStructure ? STRUCTURE_FORMAT : cachedModel ? MODEL_FORMAT : IrisVertexFormats.ENTITY;
        VertexFormat instanceFormat = cachedStructure ? STRUCTURE_LIGHT : cachedModel ? MODEL_INSTANCE : null;
        Matrix4f modelView = cached ? matrix(mesh, "ModelViewMat") : RenderSystem.getModelViewMatrixCopy();
        GpuBufferSlice vertexBuffer;
        GpuBufferSlice indexBuffer;
        GpuBufferSlice instance = null;

        if (cached)
        {
            BBSGeometry.Buffers buffers = (cachedStructure ? structureGeometry(mesh) : modelGeometry(mesh)).prepare(encoder);
            ByteBuffer attributes = memory.allocateCpu(instanceFormat.getVertexSize(), 4L).order(ByteOrder.nativeOrder());

            if (cachedStructure)
            {
                attributes.putInt(mesh.parameters.data().getInt(mesh.shader.getUniformOffsets().get("Light"))).flip();
            }
            else
            {
                modelInstance(mesh, unlit, attributes);
            }

            vertexBuffer = buffers.vertices();
            indexBuffer = buffers.indices();
            instance = memory.uploadGpu(attributes, 4L, GpuBuffer.USAGE_VERTEX);
        }
        else
        {
            ByteBuffer vertices = vertices(mesh, unlit, structure, modelView);
            ByteBuffer indices = mesh.geometry.indices();

            vertexBuffer = upload(memory, vertices, GpuBuffer.USAGE_VERTEX, 4L);
            indexBuffer = indices == null ? null : upload(memory, indices, GpuBuffer.USAGE_INDEX, 4L);
        }

        PipelineKey key = new PipelineKey(mesh.drawState, unlit, format, instanceFormat);
        RenderPipeline pipeline = PIPELINES.computeIfAbsent(key, (PipelineKey entry) -> new MeshPipeline(entry, PIPELINES.size()));
        Map<String, TextureViewAndSampler> textures = new HashMap<>(samplers);

        textures.putIfAbsent("Sampler1", new TextureViewAndSampler(Minecraft.getInstance().gameRenderer.overlayTexture().getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST)));
        textures.putIfAbsent("Sampler2", new TextureViewAndSampler(Minecraft.getInstance().gameRenderer.levelLightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST)));

        MeshData.DrawState state = new MeshData.DrawState(format, mesh.meshState.vertexCount(), mesh.meshState.indexCount(), mesh.meshState.primitiveTopology(), mesh.meshState.indexType());

        return new BBSMesh.Prepared(RenderSystem.getCompiledPipeline(pipeline), vertexBuffer, indexBuffer, null, state, Map.copyOf(textures), instance, mesh.first, mesh.count, uniforms(mesh, memory, modelView), cached ? modelView : null);
    }

    private static VertexFormat instanceFormat(String... attributes)
    {
        VertexFormat.Builder builder = VertexFormat.builder(1);

        for (String attribute : attributes)
        {
            builder.addAttribute(attribute, IrisVertexFormats.ENTITY.getElement(attribute).format());
        }

        return builder.build();
    }

    private static VertexFormat vertexFormat(VertexFormat instance)
    {
        VertexFormat format = IrisVertexFormats.ENTITY;
        VertexFormat.Builder builder = VertexFormat.builder(0);
        List<VertexFormatElement> elements = format.getElements();

        for (int i = 0; i < elements.size(); i++)
        {
            VertexFormatElement element = elements.get(i);

            if (instance.getElement(element.name()) == null)
            {
                int end = i + 1 < elements.size() ? elements.get(i + 1).offset() : format.getVertexSize();

                builder.addAttribute(element.name(), element.offset(), end - element.offset(), element.format(), 1);
            }
        }

        return builder.build();
    }

    static BBSGeometry structureGeometry(BBSMesh mesh)
    {
        return mesh.geometry.convert(STRUCTURE_FORMAT, () -> vertices(mesh, false, true, new Matrix4f(), new Matrix3f(), LightCoordsUtil.FULL_BRIGHT));
    }

    static boolean canCacheModel(BBSMesh mesh)
    {
        if (!mesh.geometry.isCached() || mesh.instanceData == null)
        {
            return false;
        }

        for (VertexFormatElement element : MODEL_INSTANCE.getElements())
        {
            if (mesh.meshState.format().getElement(element.name()) != null)
            {
                return false;
            }
        }

        for (VertexFormatElement element : mesh.formats.get(1).getElements())
        {
            if (MODEL_INSTANCE.getElement(element.name()) == null)
            {
                return false;
            }
        }

        return true;
    }

    static BBSGeometry modelGeometry(BBSMesh mesh)
    {
        return mesh.geometry.convert(MODEL_FORMAT, () -> vertices(mesh, false, false, new Matrix4f(), new Matrix3f(), LightCoordsUtil.FULL_BRIGHT));
    }

    static void modelInstance(BBSMesh mesh, boolean unlit, ByteBuffer output)
    {
        ByteBuffer instance = ByteBuffer.wrap(mesh.instanceData).order(ByteOrder.nativeOrder());

        for (int i = 0; i < 4; i++)
        {
            output.put((byte) Math.clamp(Math.round(attribute(mesh, null, instance, 0, "Color", i, 1F) * 255F), 0, 255));
        }

        for (int i = 0; i < 2; i++)
        {
            output.putShort((short) attribute(mesh, null, instance, 0, "UV1", i, i == 0 ? 0F : 10F));
        }

        for (int i = 0; i < 2; i++)
        {
            output.putShort((short) (unlit ? 240F : attribute(mesh, null, instance, 0, "UV2", i, 240F)));
        }

        output.flip();
    }

    private static GpuBufferSlice upload(TransientMemory memory, ByteBuffer source, int usage, long alignment)
    {
        ByteBuffer buffer = memory.allocateCpu(source.remaining(), Math.min(alignment, 16L));

        buffer.put(source).flip();

        return memory.uploadGpu(buffer, alignment, usage);
    }

    private static Map<String, GpuBufferSlice> uniforms(BBSMesh mesh, TransientMemory memory, Matrix4f modelView)
    {
        long alignment = RenderSystem.getDevice().getDeviceInfo().limits().minUniformOffsetAlignment();
        Vector4f tint = new Vector4f(value(mesh, "ColorModulator", 0, 1F), value(mesh, "ColorModulator", 1, 1F), value(mesh, "ColorModulator", 2, 1F), value(mesh, "ColorModulator", 3, 1F));
        ByteBuffer dynamic = memory.allocateCpu(DynamicGpuData.TRANSFORM_UBO_SIZE, 16L).order(ByteOrder.nativeOrder());

        new DynamicGpuData.Transform(modelView, tint, new Vector3f(), new Matrix4f()).write(dynamic);
        dynamic.position(0);

        ByteBuffer projection = Std140Builder.intoBuffer(memory.allocateCpu(RenderSystem.PROJECTION_MATRIX_UBO_SIZE, 16L).order(ByteOrder.nativeOrder())).putMat4f(matrix(mesh, "ProjMat")).get();
        Vector3f light0 = new Vector3f(value(mesh, "Light0_Direction", 0, 0.2F), value(mesh, "Light0_Direction", 1, 1F), value(mesh, "Light0_Direction", 2, -0.7F));
        Vector3f light1 = new Vector3f(value(mesh, "Light1_Direction", 0, -0.2F), value(mesh, "Light1_Direction", 1, 1F), value(mesh, "Light1_Direction", 2, 0.7F));
        ByteBuffer lighting = Std140Builder.intoBuffer(memory.allocateCpu(Lighting.UBO_SIZE, 16L).order(ByteOrder.nativeOrder())).putVec3(light0).putVec3(light1).get();
        float environmentalStart = value(mesh, "FogEnvironmentalStart", 0, Float.MAX_VALUE);
        float environmentalEnd = value(mesh, "FogEnvironmentalEnd", 0, Float.MAX_VALUE);
        float renderDistanceStart = value(mesh, "FogRenderDistanceStart", 0, Float.MAX_VALUE);
        float renderDistanceEnd = value(mesh, "FogRenderDistanceEnd", 0, Float.MAX_VALUE);
        Vector4f fogColor = new Vector4f(value(mesh, "FogColor", 0, 0F), value(mesh, "FogColor", 1, 0F), value(mesh, "FogColor", 2, 0F), value(mesh, "FogColor", 3, 0F));
        ByteBuffer fog = Std140Builder.intoBuffer(memory.allocateCpu(FogRenderer.FOG_UBO_SIZE, 16L).order(ByteOrder.nativeOrder())).putVec4(fogColor).putFloat(environmentalStart).putFloat(environmentalEnd).putFloat(renderDistanceStart).putFloat(renderDistanceEnd).putFloat(Float.MAX_VALUE).putFloat(Float.MAX_VALUE).get();

        return Map.of("DynamicTransforms", upload(memory, dynamic, GpuBuffer.USAGE_UNIFORM, alignment), "Projection", upload(memory, projection, GpuBuffer.USAGE_UNIFORM, alignment), "Lighting", upload(memory, lighting, GpuBuffer.USAGE_UNIFORM, alignment), "Fog", upload(memory, fog, GpuBuffer.USAGE_UNIFORM, alignment));
    }

    private static float value(BBSMesh mesh, String name, int component, float fallback)
    {
        Integer offset = mesh.shader.getUniformOffsets().get(name);

        return offset == null ? fallback : mesh.parameters.data().getFloat(offset + component * 4);
    }

    private static Matrix4f matrix(BBSMesh mesh, String name)
    {
        Integer offset = mesh.shader.getUniformOffsets().get(name);

        if (offset == null)
        {
            return new Matrix4f();
        }

        ByteBuffer data = mesh.parameters.data();
        float[] values = new float[16];

        for (int i = 0; i < values.length; i++)
        {
            values[i] = data.getFloat(offset + i * 4);
        }

        return new Matrix4f().set(values);
    }

    private static Matrix3f normalMatrix(BBSMesh mesh)
    {
        Integer offset = mesh.shader.getUniformOffsets().get("NormalMat");

        if (offset == null)
        {
            return matrix(mesh, "ModelViewMat").normal(new Matrix3f());
        }

        ByteBuffer data = mesh.parameters.data();
        float[] values = new float[9];

        for (int i = 0; i < values.length; i++)
        {
            values[i] = data.getFloat(offset + (i / 3 * 4 + i % 3) * 4);
        }

        return new Matrix3f().set(values);
    }

    static ByteBuffer vertices(BBSMesh mesh, boolean unlit, boolean structure, Matrix4f modelView)
    {
        int light = structure ? mesh.parameters.data().getInt(mesh.shader.getUniformOffsets().get("Light")) : LightCoordsUtil.FULL_BRIGHT;
        Matrix4f positionTransform = new Matrix4f(modelView).invert().mul(matrix(mesh, "ModelViewMat"));
        Matrix3f normalTransform = new Matrix3f(modelView).transpose().mul(normalMatrix(mesh));

        return vertices(mesh, unlit, structure, positionTransform, normalTransform, light);
    }

    private static ByteBuffer vertices(BBSMesh mesh, boolean unlit, boolean structure, Matrix4f positionTransform, Matrix3f normalTransform, int light)
    {
        VertexFormat format = IrisVertexFormats.ENTITY;
        int count = mesh.meshState.vertexCount();
        ByteBuffer output = ByteBuffer.allocate(Math.multiplyExact(count, format.getVertexSize())).order(ByteOrder.nativeOrder());
        ByteBuffer source = mesh.geometry.vertices();
        ByteBuffer instance = mesh.instanceData == null ? null : ByteBuffer.wrap(mesh.instanceData).order(ByteOrder.nativeOrder());
        int position = format.getElement("Position").offset();
        int color = format.getElement("Color").offset();
        int normal = format.getElement("Normal").offset();
        int uv = format.getElement("UV0").offset();
        int overlay = format.getElement("UV1").offset();
        int lightmap = format.getElement("UV2").offset();
        int entity = format.getElement(IrisVertexFormats.ENTITY_ID_ATTRIBUTE).offset();
        Vector3f point = new Vector3f();
        Vector3f direction = new Vector3f();
        boolean hasNormal = mesh.formats.stream().anyMatch((VertexFormat entry) -> entry.getElement("Normal") != null);

        for (int i = 0; i < count; i++)
        {
            int offset = i * format.getVertexSize();

            point.set(attribute(mesh, source, instance, i, "Position", 0, 0F), attribute(mesh, source, instance, i, "Position", 1, 0F), attribute(mesh, source, instance, i, "Position", 2, 0F)).mulPosition(positionTransform);
            output.putFloat(offset + position, point.x).putFloat(offset + position + 4, point.y).putFloat(offset + position + 8, point.z);

            direction.set(attribute(mesh, source, instance, i, "Normal", 0, 0F), attribute(mesh, source, instance, i, "Normal", 1, 1F), attribute(mesh, source, instance, i, "Normal", 2, 0F)).mul(normalTransform);

            if (!direction.isFinite() || direction.lengthSquared() < 1E-8F) direction.set(0F, 1F, 0F);
            direction.normalize();
            output.put(offset + normal, snorm(direction.x)).put(offset + normal + 1, snorm(direction.y)).put(offset + normal + 2, snorm(direction.z));

            for (int j = 0; j < 4; j++)
            {
                output.put(offset + color + j, (byte) Math.clamp(Math.round(attribute(mesh, source, instance, i, "Color", j, 1F) * 255F), 0, 255));
            }

            for (int j = 0; j < 2; j++)
            {
                output.putFloat(offset + uv + j * 4, attribute(mesh, source, instance, i, "UV0", j, 0F));
                output.putShort(offset + overlay + j * 2, (short) attribute(mesh, source, instance, i, "UV1", j, j == 0 ? 0F : 10F));
                output.putShort(offset + lightmap + j * 2, (short) (unlit || structure ? light >>> (j * 16) & 65535 : attribute(mesh, source, instance, i, "UV2", j, 240F)));
            }

            output.putLong(offset + entity, -1L);
        }

        tangents(output, count, format, mesh.meshState.primitiveTopology(), !hasNormal);

        return output;
    }

    private static float attribute(BBSMesh mesh, ByteBuffer vertices, ByteBuffer instance, int vertex, String name, int component, float fallback)
    {
        for (VertexFormat format : mesh.formats)
        {
            VertexFormatElement element = format.getElement(name);

            if (element == null)
            {
                continue;
            }

            ByteBuffer data = format.getStepRate() == 0 ? vertices : instance;
            int offset = (format.getStepRate() == 0 ? vertex * format.getVertexSize() : 0) + element.offset();

            return switch (element.format())
            {
                case R32_FLOAT, RG32_FLOAT, RGB32_FLOAT, RGBA32_FLOAT -> data.getFloat(offset + component * 4);
                case RGBA8_UNORM -> Byte.toUnsignedInt(data.get(offset + component)) / 255F;
                case RGBA8_SNORM -> Math.max(-1F, data.get(offset + component) / 127F);
                case RG16_SINT -> data.getShort(offset + component * 2);
                case RG16_UINT -> Short.toUnsignedInt(data.getShort(offset + component * 2));
                case RG32_SINT -> data.getInt(offset + component * 4);
                default -> throw new IllegalArgumentException("Unsupported BBS vertex attribute: " + element);
            };
        }

        return fallback;
    }

    private static byte snorm(float value)
    {
        return (byte) Math.clamp(Math.round(value * 127F), -127, 127);
    }

    private static void tangents(ByteBuffer vertices, int count, VertexFormat format, PrimitiveTopology topology, boolean faceNormals)
    {
        int stride = format.getVertexSize();
        int group = topology == PrimitiveTopology.QUADS ? 4 : 3;
        int position = format.getElement("Position").offset();
        int normal = format.getElement("Normal").offset();
        int uv = format.getElement("UV0").offset();
        int tangent = format.getElement(IrisVertexFormats.TANGENT_ATTRIBUTE).offset();
        int mid = format.getElement(IrisVertexFormats.MID_TEXTURE_ATTRIBUTE).offset();
        Vector3f edge1 = new Vector3f();
        Vector3f edge2 = new Vector3f();
        Vector3f direction = new Vector3f();
        Vector3f bitangent = new Vector3f();
        Vector3f n = new Vector3f();
        Vector3f t = new Vector3f();
        Vector3f faceNormal = new Vector3f();
        Vector2f middle = new Vector2f();

        for (int i = 0; i + group <= count; i += group)
        {
            int first = i * stride;
            Vector3f p0 = new Vector3f(vertices.getFloat(first + position), vertices.getFloat(first + position + 4), vertices.getFloat(first + position + 8));

            edge1.set(vertices.getFloat(first + stride + position), vertices.getFloat(first + stride + position + 4), vertices.getFloat(first + stride + position + 8)).sub(p0);
            edge2.set(vertices.getFloat(first + 2 * stride + position), vertices.getFloat(first + 2 * stride + position + 4), vertices.getFloat(first + 2 * stride + position + 8)).sub(p0);
            edge1.cross(edge2, faceNormal);

            if (!faceNormal.isFinite() || faceNormal.lengthSquared() < 1E-8F) faceNormal.set(0F, 1F, 0F);
            faceNormal.normalize();

            float u = vertices.getFloat(first + uv);
            float v = vertices.getFloat(first + uv + 4);
            float u1 = vertices.getFloat(first + stride + uv) - u;
            float v1 = vertices.getFloat(first + stride + uv + 4) - v;
            float u2 = vertices.getFloat(first + 2 * stride + uv) - u;
            float v2 = vertices.getFloat(first + 2 * stride + uv + 4) - v;
            float determinant = u1 * v2 - u2 * v1;

            if (Math.abs(determinant) > 1E-8F)
            {
                direction.set(edge1).mul(v2).sub(new Vector3f(edge2).mul(v1)).div(determinant);
                bitangent.set(edge2).mul(u1).sub(new Vector3f(edge1).mul(u2)).div(determinant);
            }
            else
            {
                direction.set(1F, 0F, 0F);
                bitangent.set(0F, 0F, 1F);
            }

            middle.zero();

            for (int j = 0; j < group; j++)
            {
                middle.add(vertices.getFloat(first + j * stride + uv), vertices.getFloat(first + j * stride + uv + 4));
            }

            middle.div(group);

            for (int j = 0; j < group; j++)
            {
                int offset = first + j * stride;

                if (faceNormals)
                {
                    n.set(faceNormal);
                    vertices.put(offset + normal, snorm(n.x)).put(offset + normal + 1, snorm(n.y)).put(offset + normal + 2, snorm(n.z));
                }
                else
                {
                    n.set(vertices.get(offset + normal) / 127F, vertices.get(offset + normal + 1) / 127F, vertices.get(offset + normal + 2) / 127F);
                }

                if (n.lengthSquared() < 1E-8F) n.set(0F, 1F, 0F);
                n.normalize();
                t.set(direction).sub(new Vector3f(n).mul(n.dot(direction)));

                if (!t.isFinite() || t.lengthSquared() < 1E-8F) t.set(Math.abs(n.y) < 0.9F ? new Vector3f(0F, 1F, 0F) : new Vector3f(1F, 0F, 0F)).cross(n);
                t.normalize();

                vertices.putFloat(offset + mid, middle.x).putFloat(offset + mid + 4, middle.y);
                vertices.put(offset + tangent, snorm(t.x)).put(offset + tangent + 1, snorm(t.y)).put(offset + tangent + 2, snorm(t.z)).put(offset + tangent + 3, snorm(new Vector3f(t).cross(n).dot(bitangent) < 0F ? -1F : 1F));
            }
        }
    }

    private record PipelineKey(BBSShader.DrawState state, boolean unlit, VertexFormat format, VertexFormat instanceFormat)
    {}

    private static final class MeshPipeline extends RenderPipeline
    {
        private MeshPipeline(PipelineKey key, int index)
        {
            super(Identifier.fromNamespaceAndPath("bbs", "pipeline/iris_mesh/" + index), RenderPipelines.ENTITY_TRANSLUCENT_CULL.getShaders(), RenderPipelines.ENTITY_TRANSLUCENT_CULL.getShaderDefines(), RenderPipelines.ENTITY_TRANSLUCENT_CULL.getBindGroupLayouts(), new ColorTargetState[] {new ColorTargetState(key.state().blend(), key.state().colorFormat(), key.state().colorMask())}, key.state().depth().orElse(null), RenderPipelines.ENTITY_TRANSLUCENT_CULL.getPolygonMode(), key.state().cull(), key.instanceFormat() == null ? new VertexFormat[] {key.format()} : new VertexFormat[] {key.format(), key.instanceFormat()}, key.state().topology(), 0, RenderPipelines.ENTITY_TRANSLUCENT_CULL.getSortKey());

            IrisPipelines.copyPipeline(RenderPipelines.ENTITY_TRANSLUCENT_CULL, this);

            if (key.unlit())
            {
                IrisPipelines.assignPipeline(this, ShaderKey.ENTITIES_EYES_TRANS);
            }
        }
    }
}
