package mchorse.bbs_mod.cubic.render.vao;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.shader.BBSGeometry;
import mchorse.bbs_mod.bobj.BOBJArmature;
import mchorse.bbs_mod.bobj.BOBJLoader;
import mchorse.bbs_mod.cubic.render.IModelRenderPass;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import com.mojang.blaze3d.vertex.PoseStack;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

public class BOBJModelVAO
{
    private static final VertexFormat GEOMETRY = VertexFormat.builder(0).addAttribute("Position", GpuFormat.RGB32_FLOAT).addAttribute("UV0", GpuFormat.RG32_FLOAT).addAttribute("Normal", GpuFormat.RGB32_FLOAT).addAttribute("UV2", GpuFormat.RG32_SINT).build();
    private static final VertexFormat INSTANCE = VertexFormat.builder(1).addAttribute("Color", GpuFormat.RGBA32_FLOAT).addAttribute("UV1", GpuFormat.RG32_SINT).build();

    public final BOBJLoader.CompiledData data;
    public final BOBJArmature armature;

    private final int count;
    private final float[] tmpVertices;
    private final float[] tmpNormals;
    private final int[] tmpLight;
    private final boolean[] hiddenTriangles;
    private boolean deleted;

    public BOBJModelVAO(BOBJLoader.CompiledData data)
    {
        this.data = data;
        this.armature = data.mesh.armature;
        this.count = data.normData.length / 3;
        this.tmpVertices = data.posData.clone();
        this.tmpNormals = data.normData.clone();
        this.tmpLight = new int[this.count * 2];
        this.hiddenTriangles = new boolean[this.count / 3];
    }

    public void delete()
    {
        this.deleted = true;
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

    }

    protected void processData(float[] newVertices, float[] newNormals)
    {}

    public void render(BBSShader shader, PoseStack stack, float r, float g, float b, float a, StencilMap stencilMap, int light, int overlay)
    {
        if (this.deleted || this.count == 0)
        {
            return;
        }

        ByteBuffer vertices = ByteBuffer.allocate(Math.multiplyExact(this.count, GEOMETRY.getVertexSize())).order(ByteOrder.nativeOrder());

        for (int i = 0; i < this.count; i++)
        {
            vertices.putFloat(this.tmpVertices[i * 3]).putFloat(this.tmpVertices[i * 3 + 1]).putFloat(this.tmpVertices[i * 3 + 2]);
            vertices.putFloat(this.data.texData[i * 2]).putFloat(this.data.texData[i * 2 + 1]);
            vertices.putFloat(this.tmpNormals[i * 3]).putFloat(this.tmpNormals[i * 3 + 1]).putFloat(this.tmpNormals[i * 3 + 2]);
            vertices.putInt(stencilMap == null ? light & 0xFFFF : this.tmpLight[i * 2]);
            vertices.putInt(stencilMap == null ? light >>> 16 & 0xFFFF : this.tmpLight[i * 2 + 1]);
        }

        BBSGeometry geometry = BBSGeometry.triangles(vertices.flip(), GEOMETRY, false);
        BBSRenderContext context = BBSRenderContext.current();
        PoseStack.Pose view = context.getModelViewStack().last();
        Matrix4f modelView = new Matrix4f(view.pose()).mul(stack.last().pose());
        Matrix3f normal = new Matrix3f(view.normal()).mul(stack.last().normal());
        ByteBuffer instance = ByteBuffer.allocate(INSTANCE.getVertexSize()).order(ByteOrder.nativeOrder());

        instance.putFloat(r).putFloat(g).putFloat(b).putFloat(a).putInt(overlay & 0xFFFF).putInt(overlay >>> 16 & 0xFFFF).flip();
        context.capture(geometry, shader, modelView, normal, INSTANCE, instance, 0, this.count);
    }
}
