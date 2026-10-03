package mchorse.bbs_mod.cubic.render;

import mchorse.bbs_mod.graphics.BBSRenderContext;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelMesh;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import java.util.function.Function;

public class CubicMaterialRenderer extends CubicCubeRenderer
{
    private final BBSShader shader;
    private final Function<String, Link> textureResolver;
    private final IModelRenderPass pass;

    public CubicMaterialRenderer(BBSShader shader, int light, int overlay, StencilMap stencilMap, ShapeKeys shapeKeys, Function<String, Link> textureResolver, IModelRenderPass pass)
    {
        super(light, overlay, stencilMap, shapeKeys);

        this.shader = shader;
        this.textureResolver = textureResolver;
        this.pass = pass;
    }

    @Override
    public boolean renderGroup(BufferBuilder builder, PoseStack stack, ModelGroup group, Model model)
    {
        if (!this.pass.isVisible(group))
        {
            return false;
        }

        for (ModelCube cube : group.cubes)
        {
            if (this.pass.isVisible(cube) && this.prepare("", cube))
            {
                builder = BBSRenderContext.current().begin(PrimitiveTopology.TRIANGLES, this.shader.getVertexFormat());
                this.renderCube(builder, stack, group, cube);
                Draw.drawBuffer(builder);
            }
        }

        for (ModelMesh mesh : group.meshes)
        {
            if (this.pass.isVisible(mesh) && this.prepare(mesh.material == null ? "" : mesh.material, mesh))
            {
                builder = BBSRenderContext.current().begin(PrimitiveTopology.TRIANGLES, this.shader.getVertexFormat());
                this.renderMesh(builder, stack, model, group, mesh);
                Draw.drawBuffer(builder);
            }
        }

        return false;
    }

    private boolean prepare(String material, Object part)
    {
        if (!this.pass.prepare(material, part))
        {
            return false;
        }

        Link texture = this.textureResolver == null ? null : this.textureResolver.apply(material);

        if (texture != null)
        {
            BBSModClient.getTextures().bindTexture(texture);
        }

        BBSRenderContext.current().setShader(this.shader);

        return true;
    }
}
