package mchorse.bbs_mod.cubic.render;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.render.vao.ModelVAO;
import mchorse.bbs_mod.cubic.render.vao.ModelVAORenderer;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import mchorse.bbs_mod.graphics.vertex.BufferBuilder;
import mchorse.bbs_mod.graphics.LightmapTextureManager;
import mchorse.bbs_mod.graphics.MatrixStack;

import java.util.Map;
import java.util.function.Function;

public class CubicVAORenderer extends CubicCubeRenderer
{
    private ShaderProgram program;
    private ModelInstance model;
    private Function<String, Link> textureResolver;
    private IModelRenderPass pass;

    public CubicVAORenderer(ShaderProgram program, ModelInstance model, int light, int overlay, StencilMap stencilMap, ShapeKeys shapeKeys, Function<String, Link> textureResolver)
    {
        this(program, model, light, overlay, stencilMap, shapeKeys, textureResolver, null);
    }

    public CubicVAORenderer(ShaderProgram program, ModelInstance model, int light, int overlay, StencilMap stencilMap, ShapeKeys shapeKeys, Function<String, Link> textureResolver, IModelRenderPass pass)
    {
        super(light, overlay, stencilMap, shapeKeys);

        this.program = program;
        this.model = model;
        this.textureResolver = textureResolver;
        this.pass = pass;
    }

    @Override
    public boolean renderGroup(BufferBuilder builder, MatrixStack stack, ModelGroup group, Model model)
    {
        Map<String, ModelVAO> groupVaos = this.model.getVaos().get(group);

        if (groupVaos == null || groupVaos.isEmpty() || !group.visible || this.pass != null && !this.pass.isVisible(group))
        {
            return false;
        }

        float r = this.r * group.color.r;
        float g = this.g * group.color.g;
        float b = this.b * group.color.b;
        float a = this.a * group.color.a;
        int light = this.light;

        if (this.stencilMap != null)
        {
            light = this.stencilMap.increment ? group.index : 0;
        }
        else
        {
            int u = (int) Lerps.lerp(light & '\uffff', LightmapTextureManager.MAX_BLOCK_LIGHT_COORDINATE, MathUtils.clamp(group.lighting, 0F, 1F));
            int v = light >> 16 & '\uffff';

            light = u | v << 16;
        }

        /* One draw per material; bind that material's resolved texture before each. */
        for (Map.Entry<String, ModelVAO> entry : groupVaos.entrySet())
        {
            if (this.textureResolver != null)
            {
                Link link = this.textureResolver.apply(entry.getKey());

                if (link != null)
                {
                    BBSModClient.getTextures().bindTexture(link);
                }
            }

            ModelVAO vao = entry.getValue();

            if (this.pass != null && !vao.getParts().isEmpty())
            {
                this.renderParts(entry.getKey(), group, vao, stack, r, g, b, a, light);
            }
            else if (this.pass == null || this.pass.prepare(entry.getKey(), group))
            {
                ModelVAORenderer.render(this.program, vao, stack, r, g, b, a, light, this.overlay);
            }
        }

        return false;
    }

    private void renderParts(String material, ModelGroup group, ModelVAO vao, MatrixStack stack, float r, float g, float b, float a, int light)
    {
        boolean preparesParts = this.pass.preparesParts();

        if (!preparesParts && !this.pass.prepare(material, group))
        {
            return;
        }

        ModelVAORenderer.begin(this.program, stack);
        vao.bind(this.program.getFormat(), r, g, b, a, light, this.overlay);

        if (preparesParts)
        {
            for (ModelVAO.Part part : vao.getParts())
            {
                if (this.pass.isVisible(part.element) && this.pass.prepare(material, part.element))
                {
                    ModelVAORenderer.uploadUniforms(this.program);
                    vao.draw(part.first, part.count);
                }
            }
        }
        else
        {
            int start = 0;
            int end = 0;

            for (ModelVAO.Part part : vao.getParts())
            {
                if (!this.pass.isVisible(part.element))
                {
                    continue;
                }

                if (part.first != end)
                {
                    this.drawRange(vao, start, end);

                    start = part.first;
                }

                end = part.first + part.count;
            }

            this.drawRange(vao, start, end);
        }

        vao.unbind();
        ModelVAORenderer.end(this.program);
    }

    private void drawRange(ModelVAO vao, int start, int end)
    {
        if (end > start)
        {
            vao.draw(start, end - start);
        }
    }
}
