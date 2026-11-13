package mchorse.bbs_mod.cubic.render.vao;

import org.lwjgl.opengl.GL15;

import org.lwjgl.opengl.GL11;

import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.utils.NativeBufferStack;
import java.nio.FloatBuffer;
import mchorse.bbs_mod.graphics.shaders.Uniform;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import mchorse.bbs_mod.graphics.vertex.VertexFormats;
import mchorse.bbs_mod.graphics.MatrixStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL30;

public class ModelVAORenderer
{
    private static final String[] SAMPLERS = new String[12];

    private static int savedVAO;
    private static int savedElementArrayBuffer;
    private static int savedMatrixMode;
    private static boolean legacy;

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
     * must be closed with {@link #end(ShaderProgram)} before the next begin(). With world
     * shaders, the shader is not bound: the matrices go to the fixed-function stack instead.
     */
    public static void begin(ShaderProgram shader, MatrixStack stack)
    {
        savedVAO = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        savedElementArrayBuffer = GL11.glGetInteger(GL15.GL_ELEMENT_ARRAY_BUFFER_BINDING);
        legacy = BBSRendering.isWorldShadersEnabled();

        if (legacy)
        {
            savedMatrixMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE);

            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPushMatrix();

            try (NativeBufferStack buffers = NativeBufferStack.stackPush())
            {
                FloatBuffer matrix = buffers.mallocFloat(16);

                stack.peek().getPositionMatrix().get(matrix);
                GL11.glMultMatrix(matrix);
            }

            return;
        }

        setupUniforms(stack, shader);
        shader.bind();
    }

    /**
     * Uploads the uniforms that changed since the shader was bound. The shader must be the
     * bound one, because glUniform writes to the current program.
     */
    public static void uploadUniforms(ShaderProgram shader)
    {
        if (!legacy)
        {
            shader.uploadUniforms();
        }
    }

    public static void end(ShaderProgram shader)
    {
        if (legacy)
        {
            GL11.glPopMatrix();
            GL11.glMatrixMode(savedMatrixMode);
        }
        else
        {
            shader.unbind();
        }

        GL30.glBindVertexArray(savedVAO);
        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, savedElementArrayBuffer);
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
        Uniform normalUniform = shader.getUniform("NormalMat");

        if (normalUniform != null)
        {
            normalUniform.set(stack.peek().getNormalMatrix());
        }

        if (shader.viewRotationMat != null)
        {
            shader.viewRotationMat.set(RenderSystem.getInverseViewRotationMatrix());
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