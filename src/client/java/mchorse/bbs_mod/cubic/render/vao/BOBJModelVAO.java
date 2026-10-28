package mchorse.bbs_mod.cubic.render.vao;

import org.lwjgl.opengl.GL20;

import org.lwjgl.opengl.GL11;

import mchorse.bbs_mod.bobj.BOBJArmature;
import mchorse.bbs_mod.bobj.BOBJLoader;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.graphics.LegacyModelRenderer;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.cubic.render.IModelRenderPass;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import mchorse.bbs_mod.graphics.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;

import java.util.Arrays;

public class BOBJModelVAO
{
    public BOBJLoader.CompiledData data;
    public BOBJArmature armature;

    private int vao;
    private int count;

    /* GL buffers */
    public int vertexBuffer;
    public int normalBuffer;
    public int lightBuffer;
    public int texCoordBuffer;
    public int tangentBuffer;
    public int midTextureBuffer;

    private float[] tmpVertices;
    private float[] tmpNormals;
    private int[] tmpLight;
    private float[] tmpTangents;
    private boolean[] hiddenTriangles;

    public BOBJModelVAO(BOBJLoader.CompiledData data)
    {
        this.data = data;
        this.armature = this.data.mesh.armature;

        this.initBuffers();
    }

    /**
     * Initiate buffers. This method is responsible for allocating 
     * buffers for the data to be passed to VBOs and also generating the 
     * VBOs themselves. 
     */
    private void initBuffers()
    {
        int currentVAO = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int currentArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);

        try
        {
            this.vao = GL30.glGenVertexArrays();

            GL30.glBindVertexArray(this.vao);

            this.vertexBuffer = GL15.glGenBuffers();
            this.normalBuffer = GL15.glGenBuffers();
            this.lightBuffer = GL15.glGenBuffers();
            this.texCoordBuffer = GL15.glGenBuffers();
            this.tangentBuffer = GL15.glGenBuffers();
            this.midTextureBuffer = GL15.glGenBuffers();

            this.count = this.data.normData.length / 3;
            this.tmpVertices = new float[this.data.posData.length];
            this.tmpNormals = new float[this.data.normData.length];
            this.tmpLight = new int[this.data.posData.length];
            this.tmpTangents = new float[this.count * 4];
            this.hiddenTriangles = new boolean[this.count / 3];

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.vertexBuffer);
            RenderStates.upload(GL15.GL_ARRAY_BUFFER, this.data.posData, GL15.GL_DYNAMIC_DRAW);
            GL20.glVertexAttribPointer(Attributes.POSITION, 3, GL11.GL_FLOAT, false, 0, 0);

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.normalBuffer);
            RenderStates.upload(GL15.GL_ARRAY_BUFFER, this.data.normData, GL15.GL_DYNAMIC_DRAW);
            GL20.glVertexAttribPointer(Attributes.NORMAL, 3, GL11.GL_FLOAT, false, 0, 0);

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.lightBuffer);
            RenderStates.upload(GL15.GL_ARRAY_BUFFER, this.tmpLight, GL15.GL_DYNAMIC_DRAW);
            GL30.glVertexAttribIPointer(Attributes.LIGHTMAP_UV, 2, GL11.GL_INT, 0, 0);

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.texCoordBuffer);
            RenderStates.upload(GL15.GL_ARRAY_BUFFER, this.data.texData, GL15.GL_STATIC_DRAW);
            GL20.glVertexAttribPointer(Attributes.TEXTURE_UV, 2, GL11.GL_FLOAT, false, 0, 0);

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.tangentBuffer);
            RenderStates.upload(GL15.GL_ARRAY_BUFFER, this.tmpTangents, GL15.GL_STATIC_DRAW);
            GL20.glVertexAttribPointer(Attributes.TANGENTS, 4, GL11.GL_FLOAT, false, 0, 0);

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.midTextureBuffer);
            RenderStates.upload(GL15.GL_ARRAY_BUFFER, RenderStates.middleTextureCoordinates(this.data.texData), GL15.GL_STATIC_DRAW);
            GL20.glVertexAttribPointer(Attributes.MID_TEXTURE_UV, 2, GL11.GL_FLOAT, false, 0, 0);
        }
        finally
        {
            GL30.glBindVertexArray(currentVAO);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, currentArrayBuffer);
        }
    }

    /**
     * Clean up resources which were used by this  
     */
    public void delete()
    {
        GL30.glDeleteVertexArrays(this.vao);

        GL15.glDeleteBuffers(this.vertexBuffer);
        GL15.glDeleteBuffers(this.normalBuffer);
        GL15.glDeleteBuffers(this.lightBuffer);
        GL15.glDeleteBuffers(this.texCoordBuffer);
        GL15.glDeleteBuffers(this.tangentBuffer);
        GL15.glDeleteBuffers(this.midTextureBuffer);
    }

    /**
     * Update this mesh. This method is responsible for applying 
     * matrix transformations to vertices and normals according to its 
     * bone owners and these bone influences.
     */
    public void updateMesh(StencilMap stencilMap)
    {
        this.updateMesh(stencilMap, null);
    }

    public void updateMesh(StencilMap stencilMap, IModelRenderPass pass)
    {
        if (pass != null)
        {
            Arrays.fill(this.hiddenTriangles, false);
        }

        Vector4f sum = new Vector4f();
        Vector4f result = new Vector4f(0F, 0F, 0F, 0F);
        Vector3f sumNormal = new Vector3f();
        Vector3f resultNormal = new Vector3f();

        float[] oldVertices = this.data.posData;
        float[] newVertices = this.tmpVertices;
        float[] oldNormals = this.data.normData;
        float[] newNormals = this.tmpNormals;

        Matrix4f[] matrices = this.armature.matrices;

        for (int i = 0, c = this.count; i < c; i++)
        {
            int count = 0;
            float maxWeight = -1;
            int lightBone = -1;

            for (int w = 0; w < 4; w++)
            {
                float weight = this.data.weightData[i * 4 + w];

                if (weight > 0)
                {
                    int index = this.data.boneIndexData[i * 4 + w];

                    sum.set(oldVertices[i * 3], oldVertices[i * 3 + 1], oldVertices[i * 3 + 2], 1F);
                    matrices[index].transform(sum);
                    result.add(sum.mul(weight));

                    sumNormal.set(oldNormals[i * 3], oldNormals[i * 3 + 1], oldNormals[i * 3 + 2]);
                    Matrices.TEMP_3F.set(matrices[index]).transform(sumNormal);
                    resultNormal.add(sumNormal.mul(weight));

                    count++;

                    if (weight > maxWeight)
                    {
                        lightBone = index;
                        maxWeight = weight;
                    }
                }
            }

            if (count == 0)
            {
                result.set(oldVertices[i * 3], oldVertices[i * 3 + 1], oldVertices[i * 3 + 2], 1F);
                resultNormal.set(oldNormals[i * 3], oldNormals[i * 3 + 1], oldNormals[i * 3 + 2]);
            }

            result.x /= result.w;
            result.y /= result.w;
            result.z /= result.w;

            newVertices[i * 3] = result.x;
            newVertices[i * 3 + 1] = result.y;
            newVertices[i * 3 + 2] = result.z;

            newNormals[i * 3] = resultNormal.x;
            newNormals[i * 3 + 1] = resultNormal.y;
            newNormals[i * 3 + 2] = resultNormal.z;

            result.set(0F, 0F, 0F, 0F);
            resultNormal.set(0F, 0F, 0F);

            if (pass != null && lightBone >= 0 && !pass.isVisible(this.armature.orderedBones.get(lightBone)))
            {
                this.hiddenTriangles[i / 3] = true;
            }

            if (stencilMap != null)
            {
                this.tmpLight[i * 2] = Math.max(0, stencilMap.increment ? lightBone : 0);
                this.tmpLight[i * 2 + 1] = 0;
            }
        }

        this.processData(newVertices, newNormals);

        if (pass != null)
        {
            for (int i = 0; i < this.hiddenTriangles.length; i++)
            {
                if (this.hiddenTriangles[i])
                {
                    Arrays.fill(newVertices, i * 9, i * 9 + 9, 0F);
                }
            }
        }

        int currentArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);

        try
        {
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.vertexBuffer);
            RenderStates.upload(GL15.GL_ARRAY_BUFFER, newVertices, GL15.GL_DYNAMIC_DRAW);

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.normalBuffer);
            RenderStates.upload(GL15.GL_ARRAY_BUFFER, newNormals, GL15.GL_DYNAMIC_DRAW);

            if (BBSRendering.isShaderPackEnabled())
            {
                BBSRendering.calculateTangents(this.tmpTangents, newVertices, newNormals, this.data.texData);

                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.tangentBuffer);
                RenderStates.upload(GL15.GL_ARRAY_BUFFER, this.tmpTangents, GL15.GL_DYNAMIC_DRAW);
            }

            if (stencilMap != null)
            {
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.lightBuffer);
                RenderStates.upload(GL15.GL_ARRAY_BUFFER, this.tmpLight, GL15.GL_DYNAMIC_DRAW);
            }
        }
        finally
        {
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, currentArrayBuffer);
        }
    }

    protected void processData(float[] newVertices, float[] newNormals)
    {}

    public void render(ShaderProgram shader, MatrixStack stack, float r, float g, float b, float a, StencilMap stencilMap, int light, int overlay)
    {
        if (BBSRendering.isWorldShadersEnabled() && stencilMap == null)
        {
            LegacyModelRenderer.draw(stack, this.vertexBuffer, this.normalBuffer, this.texCoordBuffer, this.tangentBuffer, this.midTextureBuffer, 0, this.count, r, g, b, a, light);

            return;
        }

        boolean hasShaders = BBSRendering.isShaderPackEnabled();
        /* NVIDIA aliases generic attribute 3 with gl_Color, so the overlay attribute
         * corrupts the current color behind GlStateManager's cache */
        float[] color = RenderSystem.getLegacyColor();

        GL20.glVertexAttrib4f(Attributes.COLOR, r, g, b, a);
        GL30.glVertexAttribI2i(Attributes.OVERLAY_UV, overlay & '\uffff', overlay >> 16 & '\uffff');
        GL30.glVertexAttribI2i(Attributes.LIGHTMAP_UV, light & '\uffff', light >> 16 & '\uffff');

        int currentVAO = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int currentElementArrayBuffer = GL11.glGetInteger(GL15.GL_ELEMENT_ARRAY_BUFFER_BINDING);

        ModelVAORenderer.setupUniforms(stack, shader);

        shader.bind();

        GL30.glBindVertexArray(this.vao);

        GL20.glEnableVertexAttribArray(Attributes.POSITION);
        GL20.glEnableVertexAttribArray(Attributes.TEXTURE_UV);
        GL20.glEnableVertexAttribArray(Attributes.NORMAL);

        if (stencilMap != null) GL20.glEnableVertexAttribArray(Attributes.LIGHTMAP_UV);
        if (hasShaders) GL20.glEnableVertexAttribArray(Attributes.TANGENTS);
        if (hasShaders) GL20.glEnableVertexAttribArray(Attributes.MID_TEXTURE_UV);

        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, this.count);

        GL20.glDisableVertexAttribArray(Attributes.POSITION);
        GL20.glDisableVertexAttribArray(Attributes.TEXTURE_UV);
        GL20.glDisableVertexAttribArray(Attributes.NORMAL);

        if (stencilMap != null) GL20.glDisableVertexAttribArray(Attributes.LIGHTMAP_UV);
        if (hasShaders) GL20.glDisableVertexAttribArray(Attributes.TANGENTS);
        if (hasShaders) GL20.glDisableVertexAttribArray(Attributes.MID_TEXTURE_UV);

        shader.unbind();

        GL30.glBindVertexArray(currentVAO);
        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, currentElementArrayBuffer);
        GL11.glColor4f(color[0], color[1], color[2], color[3]);
    }
}
