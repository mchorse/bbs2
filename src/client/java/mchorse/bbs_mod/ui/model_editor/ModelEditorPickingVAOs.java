package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelData;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelMesh;
import mchorse.bbs_mod.cubic.data.model.ModelQuad;
import mchorse.bbs_mod.cubic.data.model.ModelVertex;
import mchorse.bbs_mod.cubic.render.CubicCubeRenderer;
import mchorse.bbs_mod.cubic.render.CubicRenderer;
import mchorse.bbs_mod.cubic.render.ICubicRenderer;
import mchorse.bbs_mod.cubic.render.vao.ModelVAO;
import mchorse.bbs_mod.cubic.render.vao.ModelVAOData;
import mchorse.bbs_mod.utils.CollectionUtils;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-element render buffers for the model editor's viewport picking. The game's
 * shared VAOs bake one buffer per group per material, so a whole group can only
 * carry a single stencil id; this instead bakes ONE {@link ModelVAO} per cube and
 * per mesh, letting each element be drawn into the picking stencil with its own
 * index. That is what lets a viewport click resolve to an individual cube or mesh
 * (see {@link UIModelEditorRenderer}) at VAO speed, with no per-frame CPU
 * re-tessellation.
 *
 * <p>Geometry is baked in group-local space — only the element's own pivot
 * rotation applied, exactly like {@code CubicVAOBuilderRenderer} — and the owning
 * group's transform is layered on by the render walk.</p>
 */
public class ModelEditorPickingVAOs
{
    /** One pickable element: a cube or mesh (exactly one non-null), its group and its baked buffer. */
    public static class Element
    {
        public final ModelGroup group;
        public final ModelCube cube;
        public final ModelMesh mesh;
        public final ModelVAO vao;

        public Element(ModelGroup group, ModelCube cube, ModelMesh mesh, ModelVAO vao)
        {
            this.group = group;
            this.cube = cube;
            this.mesh = mesh;
            this.vao = vao;
        }
    }

    /** Elements in render-walk order — the same order the picking stencil assigns indices in. */
    private final List<Element> elements = new ArrayList<>();
    private final Map<ModelGroup, List<Element>> byGroup = new HashMap<>();

    public boolean isEmpty()
    {
        return this.elements.isEmpty();
    }

    public List<Element> get(ModelGroup group)
    {
        return this.byGroup.getOrDefault(group, Collections.emptyList());
    }

    /** Rebuild every element's buffer from the model, deleting the previous ones first. */
    public void build(Model model)
    {
        this.delete();

        CubicRenderer.processRenderModel(new Builder(), null, new MatrixStack(), model);
    }

    /** Free all GPU buffers and forget the elements. */
    public void delete()
    {
        for (Element element : this.elements)
        {
            element.vao.delete();
        }

        this.elements.clear();
        this.byGroup.clear();
    }

    private void add(ModelGroup group, ModelCube cube, ModelMesh mesh, List<Float> vertices, List<Float> normals, List<Float> uvs)
    {
        if (vertices.isEmpty())
        {
            return;
        }

        float[] v = CollectionUtils.toArray(vertices);
        float[] n = CollectionUtils.toArray(normals);
        float[] u = CollectionUtils.toArray(uvs);
        float[] t = BBSRendering.calculateTangents(v, n, u);

        Element element = new Element(group, cube, mesh, new ModelVAO(new ModelVAOData(v, n, t, u)));

        this.elements.add(element);
        this.byGroup.computeIfAbsent(group, (k) -> new ArrayList<>()).add(element);
    }

    /**
     * Bakes one VAO per element in group-local space, mirroring the geometry
     * baking of {@code CubicVAOBuilderRenderer} but without merging elements by
     * material — every cube and mesh keeps its own buffer for per-element picking.
     */
    private class Builder implements ICubicRenderer
    {
        private final Vector3f normal = new Vector3f();
        private final Vector4f vertex = new Vector4f();
        private final ModelVertex modelVertex = new ModelVertex();

        @Override
        public void applyGroupTransformations(MatrixStack stack, ModelGroup group)
        {
            /* Bake in group-local space; the group transform is applied at render time. */
        }

        @Override
        public boolean renderGroup(BufferBuilder builder, MatrixStack stack, ModelGroup group, Model model)
        {
            for (ModelCube cube : group.cubes)
            {
                this.bakeCube(stack, group, cube);
            }

            for (ModelMesh mesh : group.meshes)
            {
                this.bakeMesh(stack, group, model, mesh);
            }

            return false;
        }

        private void bakeCube(MatrixStack stack, ModelGroup group, ModelCube cube)
        {
            List<Float> vertices = new ArrayList<>();
            List<Float> normals = new ArrayList<>();
            List<Float> uvs = new ArrayList<>();

            stack.push();
            CubicCubeRenderer.moveToPivot(stack, cube.pivot);
            CubicCubeRenderer.rotate(stack, cube.rotate);
            CubicCubeRenderer.moveBackFromPivot(stack, cube.pivot);

            for (ModelQuad quad : cube.quads)
            {
                this.normal.set(quad.normal.x, quad.normal.y, quad.normal.z);
                stack.peek().getNormalMatrix().transform(this.normal);

                if (quad.vertices.size() == 4)
                {
                    this.write(stack, vertices, normals, uvs, quad.vertices.get(0), this.normal);
                    this.write(stack, vertices, normals, uvs, quad.vertices.get(1), this.normal);
                    this.write(stack, vertices, normals, uvs, quad.vertices.get(2), this.normal);
                    this.write(stack, vertices, normals, uvs, quad.vertices.get(0), this.normal);
                    this.write(stack, vertices, normals, uvs, quad.vertices.get(2), this.normal);
                    this.write(stack, vertices, normals, uvs, quad.vertices.get(3), this.normal);
                }
            }

            stack.pop();

            ModelEditorPickingVAOs.this.add(group, cube, null, vertices, normals, uvs);
        }

        private void bakeMesh(MatrixStack stack, ModelGroup group, Model model, ModelMesh mesh)
        {
            List<Float> vertices = new ArrayList<>();
            List<Float> normals = new ArrayList<>();
            List<Float> uvs = new ArrayList<>();

            stack.push();
            CubicCubeRenderer.moveToPivot(stack, mesh.origin);
            CubicCubeRenderer.rotate(stack, mesh.rotate);
            CubicCubeRenderer.moveBackFromPivot(stack, mesh.origin);

            ModelData baseData = mesh.baseData;

            for (int i = 0, c = baseData.vertices.size(); i < c; i++)
            {
                Vector3f v = baseData.vertices.get(i);
                Vector3f n = baseData.normals.get(i);
                Vector2f uv = baseData.uvs.get(i);

                this.normal.set(n.x, n.y, n.z);
                stack.peek().getNormalMatrix().transform(this.normal);
                this.modelVertex.set(v, uv, model);
                this.write(stack, vertices, normals, uvs, this.modelVertex, this.normal);
            }

            stack.pop();

            ModelEditorPickingVAOs.this.add(group, null, mesh, vertices, normals, uvs);
        }

        private void write(MatrixStack stack, List<Float> vertices, List<Float> normals, List<Float> uvs, ModelVertex vertex, Vector3f normal)
        {
            this.vertex.set(vertex.vertex.x, vertex.vertex.y, vertex.vertex.z, 1F);
            stack.peek().getPositionMatrix().transform(this.vertex);

            vertices.add(this.vertex.x);
            vertices.add(this.vertex.y);
            vertices.add(this.vertex.z);
            normals.add(normal.x);
            normals.add(normal.y);
            normals.add(normal.z);
            uvs.add(vertex.uv.x);
            uvs.add(vertex.uv.y);
        }
    }
}
