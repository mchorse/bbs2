package mchorse.bbs_mod.cubic.render.vao;

import mchorse.bbs_mod.graphics.InverseView;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.graphics.SpecularCapture;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL30;

public class ModelVAORenderer
{
    private static final String[] SAMPLERS = new String[12];

    private static int savedVAO;
    private static int savedElementArrayBuffer;

    static
    {
        for (int i = 0; i < SAMPLERS.length; i++)
        {
            SAMPLERS[i] = "Sampler" + i;
        }
    }

    public static void render(ShaderProgram shader, IModelVAO modelVAO, MatrixStack stack, float r, float g, float b, float a, int light, int overlay)
    {
        begin(shader, stack);
        modelVAO.render(shader.getFormat(), r, g, b, a, light, overlay);
        end(shader);
    }

    /**
     * Binds the shader for one or more VAO draws with the same matrices. Every begin()
     * must be closed with {@link #end(ShaderProgram)} before the next begin().
     */
    public static void begin(ShaderProgram shader, MatrixStack stack)
    {
        savedVAO = GL30.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        savedElementArrayBuffer = GL30.glGetInteger(GL30.GL_ELEMENT_ARRAY_BUFFER_BINDING);

        setupUniforms(stack, shader);
        shader.bind();
    }

    /**
     * Uploads the uniforms that changed since the shader was bound. The shader must be the
     * bound one, because glUniform writes to the current program.
     */
    public static void uploadUniforms(ShaderProgram shader)
    {
        boolean substituted = SpecularCapture.restore(shader);

        for (GlUniform uniform : shader.uniforms)
        {
            uniform.upload();
        }

        if (substituted)
        {
            SpecularCapture.substitute(shader);
        }
    }

    public static void end(ShaderProgram shader)
    {
        shader.unbind();

        GL30.glBindVertexArray(savedVAO);
        GL30.glBindBuffer(GL30.GL_ELEMENT_ARRAY_BUFFER, savedElementArrayBuffer);
    }

    public static void setupUniforms(MatrixStack stack, ShaderProgram shader)
    {
        for (int i = 0; i < SAMPLERS.length; i++)
        {
            shader.addSampler(SAMPLERS[i], RenderSystem.getShaderTexture(i));
        }

        if (shader.projectionMat != null)
        {
            shader.projectionMat.set(RenderSystem.getProjectionMatrix());
        }

        if (shader.modelViewMat != null)
        {
            shader.modelViewMat.set(new Matrix4f(RenderSystem.getModelViewMatrix()).mul(stack.peek().getPositionMatrix()));
        }

        /* NormalMat is present by default in Iris' shaders, but when there is no Iris,
         * the BBS mod's model.json shader is being used instead that provides NormalMat
         * uniform.
         */
        GlUniform normalUniform = shader.getUniform("NormalMat");

        if (normalUniform != null)
        {
            normalUniform.set(stack.peek().getNormalMatrix());
        }

        GlUniform viewRotationUniform = shader.getUniform("ViewRotationMat");

        if (viewRotationUniform != null)
        {
            viewRotationUniform.set(InverseView.get());
        }

        if (shader.fogStart != null)
        {
            shader.fogStart.set(RenderSystem.getShaderFogStart());
        }

        if (shader.fogEnd != null)
        {
            shader.fogEnd.set(RenderSystem.getShaderFogEnd());
        }

        if (shader.fogColor != null)
        {
            shader.fogColor.set(RenderSystem.getShaderFogColor());
        }

        if (shader.fogShape != null)
        {
            shader.fogShape.set(RenderSystem.getShaderFogShape().getId());
        }

        if (shader.colorModulator != null)
        {
            shader.colorModulator.set(1F, 1F, 1F, 1F);
        }

        if (shader.gameTime != null)
        {
            shader.gameTime.set(RenderSystem.getShaderGameTime());
        }

        if (shader.textureMat != null)
        {
            shader.textureMat.set(RenderSystem.getTextureMatrix());
        }

        RenderSystem.setupShaderLights(shader);
    }
}