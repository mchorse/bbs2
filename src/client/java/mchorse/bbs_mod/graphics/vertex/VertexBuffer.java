package mchorse.bbs_mod.graphics.vertex;

import mchorse.bbs_mod.cubic.render.vao.ModelVAORenderer;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.graphics.MatrixStack;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

public class VertexBuffer implements AutoCloseable
{
    private final Usage usage;
    private final LegacyVertexBuffer legacy = new LegacyVertexBuffer();
    private int light = -1;
    private int buffer;
    private int array;
    private VertexFormat format;
    private int mode;
    private int count;

    public static void unbind()
    {
        GL30.glBindVertexArray(0);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
    }

    public VertexBuffer(Usage usage)
    {
        this.usage = usage;
        this.buffer = GL15.glGenBuffers();
        this.array = GL30.glGenVertexArrays();
    }

    public void bind()
    {
        GL30.glBindVertexArray(this.array);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.buffer);
    }

    public void upload(BufferBuilder.BuiltBuffer built)
    {
        try
        {
            this.bind();

            if (this.format != null)
            {
                this.format.endDrawing();
            }

            this.format = built.format;
            this.mode = built.mode;
            this.count = built.count;

            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, built.buffer, this.usage.gl);
            this.format.startDrawing();

            if (BBSRendering.isOptifinePresent())
            {
                this.legacy.upload(built, this.buffer, this.usage.gl);
            }
        }
        finally
        {
            built.release();
        }
    }

    public void setLight(int light)
    {
        this.light = light;
    }

    public void draw(Matrix4f modelView, Matrix4f projection, ShaderProgram shader)
    {
        if (BBSRendering.isWorldShadersEnabled() && !FormUtilsClient.isPicking())
        {
            this.legacy.draw(modelView, projection, this.mode, this.count, this.light, this.format);

            return;
        }

        ModelVAORenderer.setupUniforms(new MatrixStack(), shader);

        if (shader.modelViewMat != null) shader.modelViewMat.set(modelView);
        if (shader.projectionMat != null) shader.projectionMat.set(projection);
        if (shader.colorModulator != null) shader.colorModulator.set(RenderSystem.getShaderColor());

        int lightAttribute = this.light >= 0 ? this.format.getLightAttribute() : -1;
        /* NVIDIA aliases generic attribute 3 with gl_Color, so overriding the lightmap
         * attribute also corrupts the current color behind GlStateManager's cache */
        float[] color = lightAttribute >= 0 ? RenderSystem.getLegacyColor() : null;

        shader.bind();

        if (lightAttribute >= 0)
        {
            GL20.glDisableVertexAttribArray(lightAttribute);
            GL30.glVertexAttribI2i(lightAttribute, this.light & '￿', this.light >> 16 & '￿');
        }

        try
        {
            this.draw();
        }
        finally
        {
            if (lightAttribute >= 0)
            {
                GL20.glEnableVertexAttribArray(lightAttribute);
                GL11.glColor4f(color[0], color[1], color[2], color[3]);
            }

            shader.unbind();
        }
    }

    public void draw()
    {
        GL11.glDrawArrays(this.mode, 0, this.count);
    }

    public boolean isClosed()
    {
        return this.buffer == 0;
    }

    @Override
    public void close()
    {
        if (this.buffer != 0)
        {
            this.legacy.close();
            GL15.glDeleteBuffers(this.buffer);
            GL30.glDeleteVertexArrays(this.array);
            this.buffer = 0;
            this.array = 0;
        }
    }

    public enum Usage
    {
        STATIC(GL15.GL_STATIC_DRAW),
        DYNAMIC(GL15.GL_DYNAMIC_DRAW);

        private final int gl;

        Usage(int gl)
        {
            this.gl = gl;
        }
    }
}
