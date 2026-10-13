package mchorse.bbs_mod.cubic.ik;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelVertex;
import mchorse.bbs_mod.cubic.model.config.BoneConfig;
import mchorse.bbs_mod.cubic.render.CubicCubeRenderer;
import mchorse.bbs_mod.cubic.render.CubicRenderer;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.RenderState;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
public final class ModelIKPhantoms
{

    public static void render(PoseStack stack, ModelInstance instance)
    {
        if (!ModelIKDebug.enabled || instance == null || !(instance.model instanceof Model model))
        {
            return;
        }

        Map<String, BoneConfig> phantoms = getPhantoms(instance);

        if (phantoms.isEmpty())
        {
            return;
        }

        Map<String, float[]> colors = new HashMap<>(phantoms.size() * 2);

        for (Map.Entry<String, BoneConfig> entry : phantoms.entrySet())
        {
            colors.put(entry.getKey(), toColor(entry.getValue().phantomColor));
        }

        draw(stack, instance, model, colors);
    }

    public static void renderStencil(PoseStack stack, ModelInstance instance, StencilMap stencilMap, Form form)
    {
        if (!ModelIKDebug.enabled || instance == null || stencilMap == null || !(instance.model instanceof Model model))
        {
            return;
        }

        Map<String, BoneConfig> phantoms = getPhantoms(instance);

        if (phantoms.isEmpty())
        {
            return;
        }

        Map<String, float[]> colors = new HashMap<>(phantoms.size() * 2);

        for (String id : phantoms.keySet())
        {
            int index = stencilMap.objectIndex;

            colors.put(id, new float[] {(index & 0xFF) / 255F, (index >> 8 & 0xFF) / 255F, (index >> 16 & 0xFF) / 255F});
            stencilMap.addPicking(form, instance.getPickingBone(id));
        }

        draw(stack, instance, model, colors);
    }

    /** The model config's phantom-flagged bones, by name. */
    private static Map<String, BoneConfig> getPhantoms(ModelInstance instance)
    {
        Map<String, BoneConfig> phantoms = new HashMap<>();

        for (Map.Entry<String, BoneConfig> entry : instance.config.bones.get().entrySet())
        {
            if (entry.getValue().phantom)
            {
                phantoms.put(entry.getKey(), entry.getValue());
            }
        }

        return phantoms;
    }

    /** One flat-colored draw of the phantom groups: flip them visible for the walk, emit through the position-color shader, hide them again. */
    private static void draw(PoseStack stack, ModelInstance instance, Model model, Map<String, float[]> colors)
    {
        instance.setPhantomGroupsVisible(true);

        try (RenderState state = new RenderState())
        {
            BBSRenderContext render = BBSRenderContext.current();
            BufferBuilder builder = render.begin(PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

            render.setShader(BBSShaders.getColor());
            CubicRenderer.processRenderModel(new PhantomRenderer(colors), builder, stack, model);
            Draw.drawBuffer(builder);
        }
        finally
        {
            instance.setPhantomGroupsVisible(false);
        }
    }

    /** An RGB int as render floats. */
    private static float[] toColor(int rgb)
    {
        return new float[] {(rgb >> 16 & 0xFF) / 255F, (rgb >> 8 & 0xFF) / 255F, (rgb & 0xFF) / 255F};
    }

    /** Parses a phantom color value into an RGB int; {@code null} when empty or malformed (= use the default). */
    public static Integer parseHex(String value)
    {
        if (value == null)
        {
            return null;
        }

        String hex = value.trim();

        if (hex.startsWith("#"))
        {
            hex = hex.substring(1);
        }

        if (hex.isEmpty())
        {
            return null;
        }

        try
        {
            return (int) (Long.parseLong(hex, 16) & 0xFFFFFF);
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    /** The default phantom color (the IK overlay's controller colour) as an RGB int, for the editor's picker. */
    public static int defaultColor()
    {
        return Math.round(ModelIKDebug.GOAL[0] * 255F) << 16
            | Math.round(ModelIKDebug.GOAL[1] * 255F) << 8
            | Math.round(ModelIKDebug.GOAL[2] * 255F);
    }

    private ModelIKPhantoms()
    {}

    private static class PhantomRenderer extends CubicCubeRenderer
    {
        private final Map<String, float[]> colors;
        private float[] color;

        public PhantomRenderer(Map<String, float[]> colors)
        {
            super(0, 0, null, new ShapeKeys());

            this.colors = colors;
        }

        @Override
        public boolean renderGroup(BufferBuilder builder, PoseStack stack, ModelGroup group, Model model)
        {
            this.color = this.colors.get(group.id);

            if (this.color == null)
            {
                return false;
            }

            return super.renderGroup(builder, stack, group, model);
        }

        @Override
        protected void writeVertex(BufferBuilder builder, PoseStack stack, ModelGroup group, ModelVertex vertex, Vector3f normal)
        {
            this.vertex.set(vertex.vertex.x, vertex.vertex.y, vertex.vertex.z, 1);
            stack.last().pose().transform(this.vertex);

            builder.addVertex(this.vertex.x, this.vertex.y, this.vertex.z).setColor(this.color[0], this.color[1], this.color[2], 1F);
        }
    }
}
