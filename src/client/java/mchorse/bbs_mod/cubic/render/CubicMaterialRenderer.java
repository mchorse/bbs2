package mchorse.bbs_mod.cubic.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.vertex.VertexFormat;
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
import net.minecraft.client.renderer.ShaderInstance;
import java.util.function.Function;

public class CubicMaterialRenderer extends CubicCubeRenderer
{
    private final ShaderInstance shader;
    private final Function<String, Link> textureResolver;
    private final IModelRenderPass pass;

    public CubicMaterialRenderer(ShaderInstance shader, int light, int overlay, StencilMap stencilMap, ShapeKeys shapeKeys, Function<String, Link> textureResolver, IModelRenderPass pass)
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
            if (this.pass.isVisible(cube) && this.begin(builder, "", cube))
            {
                this.renderCube(builder, stack, group, cube);
                Draw.drawBuffer(builder);
            }
        }

        for (ModelMesh mesh : group.meshes)
        {
            if (this.pass.isVisible(mesh) && this.begin(builder, mesh.material == null ? "" : mesh.material, mesh))
            {
                this.renderMesh(builder, stack, model, group, mesh);
                Draw.drawBuffer(builder);
            }
        }

        return false;
    }

    private boolean begin(BufferBuilder builder, String material, Object part)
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

        RenderSystem.setShader(() -> this.shader);
        builder.begin(PrimitiveTopology.TRIANGLES, DefaultVertexFormat.ENTITY);

        return true;
    }
}
