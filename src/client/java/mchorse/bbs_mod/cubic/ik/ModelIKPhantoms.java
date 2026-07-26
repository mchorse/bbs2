package mchorse.bbs_mod.cubic.ik;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelVertex;
import mchorse.bbs_mod.cubic.model.config.BoneConfig;
import mchorse.bbs_mod.cubic.render.CubicCubeRenderer;
import mchorse.bbs_mod.cubic.render.CubicRenderer;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Draws the model config's phantom controller groups in the IK debug view: their
 * cubes/meshes walked with the regular render transforms, but written as solid
 * UNLIT color through the position-color shader — deliberately outside the
 * texture/material pipeline, so a phantom looks the same on a single-texture
 * cube model, a multi-material OBJ, with or without a per-replay skin override.
 *
 * <p>Phantom groups stay invisible in EVERY pass of the main model render — the
 * picking pass included, whose picker shader alpha-discards against the bound
 * texture and would silently drop a phantom whose UVs land on transparent texels.
 * Instead this overlay draws both sides itself, the {@code ModelIKDebug} way:
 * {@link #render} the visuals, {@link #renderStencil} the same geometry flat-colored
 * with freshly claimed picking ids (resolved through the config's picking
 * overrides). Both walk the same matrices and geometry, so a phantom is clickable
 * exactly where it is drawn; both are depth-tested — unlike the IK wires — so what
 * occludes the pixel occludes the click too.
 */
public final class ModelIKPhantoms
{
    private ModelIKPhantoms()
    {
    }

    public static void render(MatrixStack stack, ModelInstance instance)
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

    /**
     * Mirrors the phantoms into the picking pass: each group claims the next stencil
     * id — registered under its picking-override bone, so the click selects the
     * mapped control — and its geometry is drawn in that id's color. Same walk and
     * colorless shader as the visuals, so no texture can discard the pixels.
     */
    public static void renderStencil(MatrixStack stack, ModelInstance instance, StencilMap stencilMap, Form form)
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
    private static void draw(MatrixStack stack, ModelInstance instance, Model model, Map<String, float[]> colors)
    {
        /* The walk skips invisible groups, and phantoms are kept invisible outside
         * sanctioned passes — flip them on just for this draw. */
        instance.setPhantomGroupsVisible(true);

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        CubicRenderer.processRenderModel(new PhantomRenderer(colors), builder, stack, model);
        Draw.drawBuffer(builder);

        instance.setPhantomGroupsVisible(false);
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

    /** The default phantom color (the IK overlay's controller green) as an RGB int, for the editor's picker. */
    public static int defaultColor()
    {
        return Math.round(ModelIKDebug.GOAL[0] * 255F) << 16
            | Math.round(ModelIKDebug.GOAL[1] * 255F) << 8
            | Math.round(ModelIKDebug.GOAL[2] * 255F);
    }

    /**
     * Walks only the phantom groups and writes their vertices as bare
     * position+color — the geometry loops and matrix handling are inherited from
     * {@link CubicCubeRenderer}, only the vertex format and per-group flat color
     * differ.
     */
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
        public boolean renderGroup(BufferBuilder builder, MatrixStack stack, ModelGroup group, Model model)
        {
            this.color = this.colors.get(group.id);

            if (this.color == null)
            {
                return false;
            }

            return super.renderGroup(builder, stack, group, model);
        }

        @Override
        protected void writeVertex(BufferBuilder builder, MatrixStack stack, ModelGroup group, ModelVertex vertex, Vector3f normal)
        {
            this.vertex.set(vertex.vertex.x, vertex.vertex.y, vertex.vertex.z, 1);
            stack.peek().getPositionMatrix().transform(this.vertex);

            builder.vertex(this.vertex.x, this.vertex.y, this.vertex.z).color(this.color[0], this.color[1], this.color[2], 1F).next();
        }
    }
}
