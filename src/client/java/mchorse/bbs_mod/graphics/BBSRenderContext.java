package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.graphics.shader.BBSMesh;
import mchorse.bbs_mod.graphics.shader.BBSGeometry;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import mchorse.bbs_mod.graphics.shader.BBSUniform;
import mchorse.bbs_mod.graphics.texture.Texture;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import mchorse.bbs_mod.utils.colors.Color;
import org.joml.Matrix3f;
import org.joml.Matrix3fc;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;

import java.util.ArrayList;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class BBSRenderContext implements AutoCloseable
{
    private static final ThreadLocal<BBSRenderContext> CURRENT = new ThreadLocal<>();

    private final BBSRenderContext previous;
    private final GpuFormat colorFormat;
    private final PoseStack modelView = new PoseStack();
    private final List<BBSRenderCommand> meshes = new ArrayList<>();
    private final Map<BufferBuilder, ByteBufferBuilder> buffers = new IdentityHashMap<>();
    private final Deque<State> savedStates = new ArrayDeque<>();
    private State state = new State();
    private boolean closed;
    private Consumer<Vector3fc> bounds;

    public static BBSRenderContext current()
    {
        BBSRenderContext context = CURRENT.get();

        if (context == null)
        {
            throw new IllegalStateException("BBS geometry must be captured inside a render context");
        }

        return context;
    }

    public static boolean isActive()
    {
        return CURRENT.get() != null;
    }

    public static void render(List<? extends BBSRenderCommand> meshes, CommandEncoder encoder, GpuTextureView color, GpuTextureView depth)
    {
        render(meshes, encoder, color, depth, null);
    }

    public static void render(List<? extends BBSRenderCommand> commands, CommandEncoder encoder, GpuTextureView color, GpuTextureView depth, ScreenRectangle scissor)
    {
        List<BBSMesh> meshes = new ArrayList<>();

        for (BBSRenderCommand command : commands)
        {
            if (command instanceof BBSMesh mesh)
            {
                meshes.add(mesh);
            }
            else
            {
                renderMeshes(meshes, encoder, color, depth, scissor);
                meshes.clear();
                command.render(encoder, color, depth, scissor);
            }
        }

        renderMeshes(meshes, encoder, color, depth, scissor);
    }

    public static void renderMeshes(List<BBSMesh> meshes, CommandEncoder encoder, GpuTextureView color, GpuTextureView depth, ScreenRectangle scissor)
    {
        if (meshes.isEmpty())
        {
            return;
        }

        List<BBSMesh.Prepared> prepared = new ArrayList<>(meshes.size());

        for (BBSMesh mesh : meshes)
        {
            if (mesh.shouldRender())
            {
                prepared.add(mesh.prepare(encoder));
            }
        }

        if (prepared.isEmpty())
        {
            return;
        }

        try (RenderPass pass = BBSTransparency.createPass(encoder, () -> "BBS geometry", color, depth))
        {
            if (scissor != null)
            {
                pass.enableScissor(scissor.left(), scissor.top(), scissor.width(), scissor.height());
            }

            for (BBSMesh.Prepared mesh : prepared)
            {
                mesh.render(pass);
            }
        }
    }

    public BBSRenderContext(Matrix4fc projection, Matrix4fc modelView, GpuFormat colorFormat, boolean depth)
    {
        this.previous = CURRENT.get();
        this.colorFormat = colorFormat;
        this.state.projection.set(projection);
        this.state.depthTest = depth;
        this.modelView.last().pose().set(modelView);
        this.modelView.last().normal().set(modelView).invert().transpose();

        CURRENT.set(this);
    }

    public PoseStack getModelViewStack()
    {
        return this.modelView;
    }

    public Matrix4f getProjectionMatrix()
    {
        return new Matrix4f(this.state.projection);
    }

    public void setProjectionMatrix(Matrix4fc projection)
    {
        this.state.projection.set(projection);
    }

    public void setProjectionTransform(Matrix4fc transform)
    {
        this.state.projectionTransform.set(transform);
    }

    public Matrix3f getInverseViewRotation()
    {
        return new Matrix3f(this.state.inverseViewRotation);
    }

    public void setInverseViewRotation(Matrix3fc inverseViewRotation)
    {
        this.state.inverseViewRotation.set(inverseViewRotation);
    }

    public void setShader(BBSShader shader)
    {
        this.state.shader = shader;
    }

    public BBSShader getShader()
    {
        return this.state.shader;
    }

    public void setTexture(int unit, Texture texture)
    {
        this.state.samplers.put("Sampler" + unit, texture::getSamplerBinding);
    }

    public void setTexture(String name, TextureViewAndSampler texture)
    {
        this.state.samplers.put(name, () -> texture);
    }

    public void setColor(float r, float g, float b, float a)
    {
        this.state.color.set(r, g, b, a);
    }

    public void setLights(Vector3fc first, Vector3fc second)
    {
        this.state.light0.set(first);
        this.state.light1.set(second);
    }

    public void setFog(float environmentalStart, float environmentalEnd, float renderDistanceStart, float renderDistanceEnd, Vector4fc color)
    {
        this.state.fogEnvironmentalStart = environmentalStart;
        this.state.fogEnvironmentalEnd = environmentalEnd;
        this.state.fogRenderDistanceStart = renderDistanceStart;
        this.state.fogRenderDistanceEnd = renderDistanceEnd;
        this.state.fogColor.set(color);
    }

    public void setCull(boolean cull)
    {
        this.state.cull = cull;
    }

    public void setDepthTest(boolean enabled)
    {
        this.state.depthTest = enabled;
    }

    public void setDepthWrite(boolean enabled)
    {
        this.state.depthWrite = enabled;
    }

    public void setDepthFunction(CompareOp function)
    {
        this.state.depthFunction = function;
    }

    public void setBlend(BlendFunction blend)
    {
        this.state.blend = blend;
    }

    public void setColorMask(int mask)
    {
        this.state.colorMask = mask;
    }

    public BufferBuilder begin(PrimitiveTopology topology, VertexFormat format)
    {
        this.checkCurrent();

        ByteBufferBuilder memory = new ByteBufferBuilder(1536);

        try
        {
            BufferBuilder builder = new BufferBuilder(memory, topology, format);

            this.buffers.put(builder, memory);

            return builder;
        }
        catch (RuntimeException | Error e)
        {
            memory.close();

            throw e;
        }
    }

    public void draw(BufferBuilder builder)
    {
        this.draw(builder, this.state.shader);
    }

    public void draw(BufferBuilder builder, BBSShader shader)
    {
        this.checkCurrent();

        ByteBufferBuilder memory = this.buffers.remove(builder);

        if (memory == null)
        {
            throw new IllegalArgumentException("Vertex builder belongs to a different render context");
        }

        try (memory; MeshData mesh = builder.build())
        {
            if (mesh != null && mesh.drawState().indexCount() > 0)
            {
                this.capture(mesh, shader, this.modelView.last().pose(), this.modelView.last().normal());
            }
        }
    }

    public void capture(MeshData mesh, BBSShader shader, Matrix4fc modelView, Matrix3fc normal)
    {
        this.capture(new BBSGeometry(mesh, false), shader, modelView, normal);
    }

    public void capture(BBSGeometry geometry, BBSShader shader, Matrix4fc modelView, Matrix3fc normal)
    {
        this.checkCurrent();
        this.applyUniforms(shader, modelView, normal);
        this.includeBounds(geometry, modelView);
        this.meshes.add(new BBSMesh(geometry, shader, this.drawState(geometry.getState().primitiveTopology()), this.samplers(shader)));
    }

    public void capture(BBSGeometry geometry, BBSShader shader, Matrix4fc modelView, Matrix3fc normal, VertexFormat instanceFormat, ByteBuffer instanceData, int first, int count)
    {
        this.checkCurrent();
        this.applyUniforms(shader, modelView, normal);
        this.includeBounds(geometry, modelView);
        this.meshes.add(new BBSMesh(geometry, shader, this.drawState(geometry.getState().primitiveTopology()), this.samplers(shader), instanceFormat, instanceData, first, count));
    }

    public void collectBounds(Consumer<Vector3fc> bounds)
    {
        this.bounds = bounds;
    }

    private void includeBounds(BBSGeometry geometry, Matrix4fc modelView)
    {
        if (this.bounds != null)
        {
            geometry.visitBounds(modelView, this.bounds);
        }
    }

    public void includeBounds(PoseStack pose, Consumer<Consumer<Vector3fc>> extents)
    {
        if (this.bounds != null)
        {
            Matrix4f transform = new Matrix4f(this.modelView.last().pose()).mul(pose.last().pose());
            Vector3f point = new Vector3f();

            extents.accept((Vector3fc vertex) -> this.bounds.accept(point.set(vertex).mulPosition(transform)));
        }
    }

    public void includeBounds(PoseStack pose, float x1, float y1, float z1, float x2, float y2, float z2)
    {
        if (this.bounds != null)
        {
            BBSBounds.visit(new Matrix4f(this.modelView.last().pose()).mul(pose.last().pose()), x1, y1, z1, x2, y2, z2, this.bounds);
        }
    }

    private BBSShader.DrawState drawState(PrimitiveTopology topology)
    {
        Optional<DepthStencilState> depth = this.state.depthTest ? Optional.of(new DepthStencilState(this.state.depthFunction, this.state.depthWrite)) : Optional.empty();

        return new BBSShader.DrawState(topology, this.state.cull, Optional.ofNullable(this.state.blend), depth, this.colorFormat, this.state.colorMask);
    }

    private Map<String, TextureViewAndSampler> samplers(BBSShader shader)
    {
        Map<String, TextureViewAndSampler> samplers = new HashMap<>();

        for (String name : shader.getSamplers())
        {
            Supplier<TextureViewAndSampler> sampler = this.state.samplers.get(name);

            if (sampler != null)
            {
                samplers.put(name, sampler.get());
            }
            else if (name.equals("Sampler1") || name.equals("Sampler2"))
            {
                GameRenderer renderer = Minecraft.getInstance().gameRenderer;
                GpuTextureView texture = name.equals("Sampler1") ? renderer.overlayTexture().getTextureView() : renderer.levelLightmap();

                samplers.put(name, new TextureViewAndSampler(texture, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST)));
            }
        }

        return samplers;
    }

    public void applyUniforms(BBSShader shader, Matrix4fc modelView, Matrix3fc normal)
    {
        BBSUniform uniform = shader.getUniform("ModelViewMat");

        if (uniform != null) uniform.set(modelView);
        uniform = shader.getUniform("ProjMat");
        if (uniform != null) uniform.set(new Matrix4f(this.state.projectionTransform).mul(this.state.projection));
        uniform = shader.getUniform("NormalMat");
        if (uniform != null) uniform.set(normal);
        uniform = shader.getUniform("IViewRotMat");
        if (uniform != null) uniform.set(this.state.inverseViewRotation);
        uniform = shader.getUniform("ColorModulator");
        if (uniform != null) uniform.set(this.state.color);
        uniform = shader.getUniform("Light0_Direction");
        if (uniform != null) uniform.set(this.state.light0);
        uniform = shader.getUniform("Light1_Direction");
        if (uniform != null) uniform.set(this.state.light1);
        uniform = shader.getUniform("FogEnvironmentalStart");
        if (uniform != null) uniform.set(this.state.fogEnvironmentalStart);
        uniform = shader.getUniform("FogEnvironmentalEnd");
        if (uniform != null) uniform.set(this.state.fogEnvironmentalEnd);
        uniform = shader.getUniform("FogRenderDistanceStart");
        if (uniform != null) uniform.set(this.state.fogRenderDistanceStart);
        uniform = shader.getUniform("FogRenderDistanceEnd");
        if (uniform != null) uniform.set(this.state.fogRenderDistanceEnd);
        uniform = shader.getUniform("FogColor");
        if (uniform != null) uniform.set(this.state.fogColor);
    }

    public void captureNative(PoseStack pose, BiConsumer<PoseStack, SubmitNodeCollector> submit, Color tint, int target)
    {
        this.captureNative(pose, submit, tint, target, new BBSNativeDraw.Settings(null, false, null));
    }

    public void captureFramebuffer(FramebufferPool pool, int width, int height, List<BBSRenderCommand> children, MeshData quad, BBSShader shader)
    {
        this.checkCurrent();
        this.applyUniforms(shader, this.modelView.last().pose(), this.modelView.last().normal());

        if (this.bounds != null)
        {
            new BBSGeometry(quad, false).visitBounds(this.modelView.last().pose(), this.bounds);
        }

        BBSMesh composite = new BBSMesh(quad, shader, this.drawState(quad.drawState().primitiveTopology()), this.samplers(shader), Set.of("Sampler0"));

        this.meshes.add(new BBSFramebufferDraw(pool, width, height, children, composite));
    }

    public void captureNative(PoseStack pose, BiConsumer<PoseStack, SubmitNodeCollector> submit, Color tint, int target, BBSNativeDraw.Settings settings)
    {
        this.checkCurrent();

        if (this.bounds != null)
        {
            try (BBSRenderContext child = new BBSRenderContext(this.state.projection, this.modelView.last().pose(), this.colorFormat, this.state.depthTest))
            {
                child.state = new State(this.state);
                child.bounds = this.bounds;
                BBSNativeBounds.collect(pose, this.modelView.last().pose(), submit, settings, this.bounds);
            }
        }

        Color color = new Color(tint.r * this.state.color.x, tint.g * this.state.color.y, tint.b * this.state.color.z, tint.a * this.state.color.w);
        BBSNativeDraw.Environment environment = new BBSNativeDraw.Environment(new Matrix4f(this.state.projectionTransform).mul(this.state.projection), this.modelView.last().pose(), this.state.light0, this.state.light1, this.state.fogColor, this.state.fogEnvironmentalStart, this.state.fogEnvironmentalEnd, this.state.fogRenderDistanceStart, this.state.fogRenderDistanceEnd, this.state.inverseViewRotation);

        this.meshes.add(new BBSNativeDraw(pose.last(), submit, environment, this.drawState(PrimitiveTopology.TRIANGLES), color, target, settings));
    }

    public List<BBSRenderCommand> snapshot()
    {
        return List.copyOf(this.meshes);
    }

    public void addAll(List<? extends BBSRenderCommand> commands)
    {
        this.checkCurrent();
        this.meshes.addAll(commands);
    }

    public void captureLocal(PoseStack local, Consumer<PoseStack> extract)
    {
        this.checkCurrent();

        PoseStack pose = new PoseStack();
        List<BBSRenderCommand> commands;

        pose.mulPose(this.modelView.last().pose());
        pose.mulPose(local.last().pose());

        try (BBSRenderContext child = new BBSRenderContext(this.state.projection, new Matrix4f(), this.colorFormat, this.state.depthTest))
        {
            child.state = new State(this.state);
            child.bounds = this.bounds;
            extract.accept(pose);
            commands = child.snapshot();
        }

        this.addAll(commands);
    }

    /**
     * A nested context with this context's projection, model-view and state. Its commands
     * are not added here: the caller takes them with {@link #snapshot()} before it closes it.
     */
    public BBSRenderContext child()
    {
        this.checkCurrent();

        BBSRenderContext child = new BBSRenderContext(this.state.projection, this.modelView.last().pose(), this.colorFormat, this.state.depthTest);

        child.state = new State(this.state);

        return child;
    }

    State pushState()
    {
        this.checkCurrent();

        State previous = this.state;

        this.state = new State(previous);
        this.savedStates.addLast(previous);
        this.modelView.pushPose();

        return previous;
    }

    void popState(State state)
    {
        this.checkCurrent();

        if (this.savedStates.peekLast() != state)
        {
            throw new IllegalStateException("BBS render state scopes must be closed in nesting order");
        }

        this.savedStates.removeLast();
        this.modelView.popPose();
        this.state = state;
    }

    private void checkCurrent()
    {
        if (this.closed || CURRENT.get() != this)
        {
            throw new IllegalStateException("BBS render contexts must be used and closed in nesting order");
        }
    }

    @Override
    public void close()
    {
        if (this.closed)
        {
            return;
        }

        this.checkCurrent();
        this.closed = true;

        for (ByteBufferBuilder buffer : this.buffers.values())
        {
            buffer.close();
        }

        this.buffers.clear();
        this.meshes.clear();
        this.savedStates.clear();

        if (this.previous == null)
        {
            CURRENT.remove();
        }
        else
        {
            CURRENT.set(this.previous);
        }
    }

    static final class State
    {
        private final Matrix4f projection = new Matrix4f();
        private final Matrix4f projectionTransform = new Matrix4f();
        private final Matrix3f inverseViewRotation = new Matrix3f();
        private final Vector4f color = new Vector4f(1F);
        private final Vector3f light0 = new Vector3f(0.2F, 1F, -0.7F).normalize();
        private final Vector3f light1 = new Vector3f(-0.2F, 1F, 0.7F).normalize();
        private final Vector4f fogColor = new Vector4f();
        private final Map<String, Supplier<TextureViewAndSampler>> samplers = new HashMap<>();
        private BBSShader shader = BBSShaders.getColor();
        private BlendFunction blend = BlendFunction.TRANSLUCENT;
        private CompareOp depthFunction = CompareOp.GREATER_THAN_OR_EQUAL;
        private boolean depthTest = true;
        private boolean depthWrite = true;
        private boolean cull = true;
        private int colorMask = 15;
        private float fogEnvironmentalStart = Float.MAX_VALUE;
        private float fogEnvironmentalEnd = Float.MAX_VALUE;
        private float fogRenderDistanceStart = Float.MAX_VALUE;
        private float fogRenderDistanceEnd = Float.MAX_VALUE;

        private State()
        {}

        private State(State state)
        {
            this.projection.set(state.projection);
            this.projectionTransform.set(state.projectionTransform);
            this.inverseViewRotation.set(state.inverseViewRotation);
            this.color.set(state.color);
            this.light0.set(state.light0);
            this.light1.set(state.light1);
            this.fogColor.set(state.fogColor);
            this.samplers.putAll(state.samplers);
            this.shader = state.shader;
            this.blend = state.blend;
            this.depthFunction = state.depthFunction;
            this.depthTest = state.depthTest;
            this.depthWrite = state.depthWrite;
            this.cull = state.cull;
            this.colorMask = state.colorMask;
            this.fogEnvironmentalStart = state.fogEnvironmentalStart;
            this.fogEnvironmentalEnd = state.fogEnvironmentalEnd;
            this.fogRenderDistanceStart = state.fogRenderDistanceStart;
            this.fogRenderDistanceEnd = state.fogRenderDistanceEnd;
        }
    }
}
