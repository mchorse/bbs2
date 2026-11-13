package mchorse.bbs_mod.cubic.render.vao;

import org.lwjgl.opengl.GL20;

import org.lwjgl.opengl.GL15;

import org.lwjgl.opengl.GL11;

import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.graphics.LegacyModelRenderer;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.vertex.VertexFormat;
import mchorse.bbs_mod.graphics.MatrixStack;
import mchorse.bbs_mod.graphics.vertex.VertexFormats;
import org.lwjgl.opengl.GL30;

import java.util.ArrayList;
import java.util.List;

public class ModelVAO implements IModelVAO
{
    private int vao;
    private int vao2;
    private int count;
    private int vertexBuffer;
    private int normalBuffer;
    private int tangentsBuffer;
    private int texCoordBuffer;
    private int midTexCoordBuffer;
    private final List<Part> parts = new ArrayList<>();

    private boolean legacy;
    private final float[] legacyColor = new float[4];
    private int legacyLight;
    private float[] savedColor;

    public static boolean isShadersEnabled()
    {
        return BBSRendering.isShaderPackEnabled();
    }

    public ModelVAO(ModelVAOData data)
    {
        this.upload(data);
    }

    public void delete()
    {
        GL30.glDeleteVertexArrays(this.vao);
        GL30.glDeleteVertexArrays(this.vao2);
        GL15.glDeleteBuffers(this.vertexBuffer);
        GL15.glDeleteBuffers(this.normalBuffer);
        GL15.glDeleteBuffers(this.tangentsBuffer);
        GL15.glDeleteBuffers(this.texCoordBuffer);
        GL15.glDeleteBuffers(this.midTexCoordBuffer);
    }

    public List<Part> getParts()
    {
        return this.parts;
    }

    public void addPart(Object element, int first, int count)
    {
        if (count > 0)
        {
            this.parts.add(new Part(element, first, count));
        }
    }

    public void upload(ModelVAOData data)
    {
        int currentVAO = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int currentArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);

        try
        {
            this.vao = GL30.glGenVertexArrays();
            this.vao2 = GL30.glGenVertexArrays();

            GL30.glBindVertexArray(this.vao);

            this.vertexBuffer = GL15.glGenBuffers();
            this.normalBuffer = GL15.glGenBuffers();
            this.tangentsBuffer = GL15.glGenBuffers();
            this.texCoordBuffer = GL15.glGenBuffers();
            this.midTexCoordBuffer = GL15.glGenBuffers();

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.vertexBuffer);
            RenderStates.upload(GL15.GL_ARRAY_BUFFER, data.vertices(), GL15.GL_STATIC_DRAW);
            GL20.glVertexAttribPointer(Attributes.POSITION, 3, GL11.GL_FLOAT, false, 0, 0);

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.normalBuffer);
            RenderStates.upload(GL15.GL_ARRAY_BUFFER, data.normals(), GL15.GL_STATIC_DRAW);
            GL20.glVertexAttribPointer(Attributes.NORMAL, 3, GL11.GL_FLOAT, false, 0, 0);

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.texCoordBuffer);
            RenderStates.upload(GL15.GL_ARRAY_BUFFER, data.texCoords(), GL15.GL_STATIC_DRAW);
            GL20.glVertexAttribPointer(Attributes.TEXTURE_UV, 2, GL11.GL_FLOAT, false, 0, 0);

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.tangentsBuffer);
            RenderStates.upload(GL15.GL_ARRAY_BUFFER, data.tangents(), GL15.GL_STATIC_DRAW);
            GL20.glVertexAttribPointer(Attributes.TANGENTS, 4, GL11.GL_FLOAT, false, 0, 0);

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.midTexCoordBuffer);
            RenderStates.upload(GL15.GL_ARRAY_BUFFER, RenderStates.middleTextureCoordinates(data.texCoords()), GL15.GL_STATIC_DRAW);
            GL20.glVertexAttribPointer(Attributes.MID_TEXTURE_UV, 2, GL11.GL_FLOAT, false, 0, 0);

            GL20.glEnableVertexAttribArray(Attributes.POSITION);
            GL20.glEnableVertexAttribArray(Attributes.TEXTURE_UV);
            GL20.glEnableVertexAttribArray(Attributes.NORMAL);

            GL20.glDisableVertexAttribArray(Attributes.COLOR);
            GL20.glDisableVertexAttribArray(Attributes.OVERLAY_UV);
            GL20.glDisableVertexAttribArray(Attributes.LIGHTMAP_UV);
            GL20.glDisableVertexAttribArray(Attributes.TANGENTS);
            GL20.glDisableVertexAttribArray(Attributes.MID_TEXTURE_UV);

            /* VertexFormats.POSITION_TEXTURE_LIGHT_COLOR */
            GL30.glBindVertexArray(this.vao2);

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.vertexBuffer);
            GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 0, 0);

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.texCoordBuffer);
            GL20.glVertexAttribPointer(1, 2, GL11.GL_FLOAT, false, 0, 0);

            GL20.glEnableVertexAttribArray(0);
            GL20.glEnableVertexAttribArray(1);
            GL20.glDisableVertexAttribArray(2);
            GL20.glDisableVertexAttribArray(3);

            this.count = data.vertices().length / 3;
        }
        finally
        {
            GL30.glBindVertexArray(currentVAO);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, currentArrayBuffer);
        }
    }

    @Override
    public void render(VertexFormat format, float r, float g, float b, float a, int light, int overlay)
    {
        this.render(format, r, g, b, a, light, overlay, 0, this.count);
    }

    private void render(VertexFormat format, float r, float g, float b, float a, int light, int overlay, int first, int count)
    {
        this.bind(format, r, g, b, a, light, overlay);
        this.draw(first, count);
        this.unbind();
    }

    public void bind(VertexFormat format, float r, float g, float b, float a, int light, int overlay)
    {
        this.legacy = BBSRendering.isWorldShadersEnabled();

        if (this.legacy)
        {
            this.legacyColor[0] = r;
            this.legacyColor[1] = g;
            this.legacyColor[2] = b;
            this.legacyColor[3] = a;
            this.legacyLight = light;

            return;
        }

        boolean hasShaders = isShadersEnabled();
        int vao = hasShaders || format == VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL ? this.vao : this.vao2;

        /* NVIDIA aliases generic attribute 3 with gl_Color, so the attributes below
         * corrupt the current color behind GlStateManager's cache */
        this.savedColor = RenderSystem.getLegacyColor();

        GL30.glBindVertexArray(vao);

        if (vao == this.vao)
        {
            GL20.glVertexAttrib4f(Attributes.COLOR, r, g, b, a);
            GL30.glVertexAttribI2i(Attributes.OVERLAY_UV, overlay & '￿', overlay >> 16 & '￿');
            GL30.glVertexAttribI2i(Attributes.LIGHTMAP_UV, light & '￿', light >> 16 & '￿');
        }
        else
        {
            GL30.glVertexAttribI2i(2, light & '￿', light >> 16 & '￿');
            GL20.glVertexAttrib4f(3, r, g, b, a);
        }

        if (hasShaders) GL20.glEnableVertexAttribArray(Attributes.MID_TEXTURE_UV);
        else GL20.glDisableVertexAttribArray(Attributes.MID_TEXTURE_UV);

        if (hasShaders) GL20.glEnableVertexAttribArray(Attributes.TANGENTS);
        else GL20.glDisableVertexAttribArray(Attributes.TANGENTS);
    }

    public void draw(int first, int count)
    {
        if (this.legacy)
        {
            LegacyModelRenderer.draw(new MatrixStack(), this.vertexBuffer, this.normalBuffer, this.texCoordBuffer, this.tangentsBuffer, this.midTexCoordBuffer, first, count, this.legacyColor[0], this.legacyColor[1], this.legacyColor[2], this.legacyColor[3], this.legacyLight);

            return;
        }

        GL11.glDrawArrays(GL11.GL_TRIANGLES, first, count);
    }

    public void unbind()
    {
        if (this.legacy)
        {
            return;
        }

        GL30.glBindVertexArray(0);
        GL11.glColor4f(this.savedColor[0], this.savedColor[1], this.savedColor[2], this.savedColor[3]);
    }


    public class Part implements IModelVAO
    {
        public final Object element;
        public final int first;
        public final int count;

        private Part(Object element, int first, int count)
        {
            this.element = element;
            this.first = first;
            this.count = count;
        }

        @Override
        public void render(VertexFormat format, float r, float g, float b, float a, int light, int overlay)
        {
            ModelVAO.this.render(format, r, g, b, a, light, overlay, this.first, this.count);
        }
    }
}
