package mchorse.bbs_mod.cubic.ik;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.model.bobj.BOBJModel;
import mchorse.bbs_mod.cubic.render.CubicRenderer.PivotFrame;
import mchorse.bbs_mod.cubic.render.DebugOverlay;
import mchorse.bbs_mod.cubic.render.ModelPivotFrames;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.RenderState;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.MathUtils;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ModelIKDebug
{
    private static final float[] POLE = DebugOverlay.rgb(0xff8c26);

    /* Sizes are fractions of the rig's mean rest bone length (DebugOverlay.modelUnit). The
     * overlay and the pick stencil share them, so a handle is exactly as clickable as drawn. */
    private static final float LINE_THICKNESS = 0.05F;
    private static final float DASH = 0.12F;
    private static final float GOAL_RADIUS = 0.15F;
    private static final float POLE_RADIUS = 0.05F;

    public static boolean enabled;

    public static void render(PoseStack stack, IModel model, MapType ikData, String selectedTip)
    {
        if (!enabled || model == null || ikData == null)
        {
            return;
        }

        ModelIKCache.Compiled compiled = ModelIKCache.getFromData(model, ikData);

        if (compiled == null)
        {
            return;
        }

        Set<String> controllers = freeControllers(compiled);

        if (compiled.chains().isEmpty() && controllers.isEmpty())
        {
            return;
        }

        Map<String, PivotFrame> frames = collectFrames(model, compiled.chains(), controllers);
        float unit = DebugOverlay.modelUnit(model);

        try (RenderState state = new RenderState())
        {
            BBSRenderContext.current().setDepthTest(false);
            BBSRenderContext.current().setCull(false);
            BBSRenderContext.current().setBlend(BlendFunction.TRANSLUCENT);
            BBSRenderContext.current().setShader(BBSShaders.getColor());

            stack.pushPose();

            try
            {
                if (model instanceof BOBJModel)
                {
                    stack.rotate(Axis.YP.rotation(MathUtils.PI));
                }

                for (ModelIKCache.CompiledChain chain : compiled.chains())
                {
                    drawChain(stack, frames, chain, DebugOverlay.rgb(compiled.color(chain.tip())), selectedTip, unit);
                }

                if (!controllers.isEmpty())
                {
                    BufferBuilder builder = BBSRenderContext.current().begin(PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

                    for (String controller : controllers)
                    {
                        Vector3f point = position(frames, controller);

                        if (point != null)
                        {
                            DebugOverlay.marker(builder, stack, DebugOverlay.Shape.DIAMOND, point, goalRadius(unit), DebugOverlay.rgb(compiled.color(controller)), BBSSettings.ikHandleOpacity.get());
                        }
                    }

                    Draw.drawBuffer(builder);
                }
            }
            finally
            {
                stack.popPose();
            }
        }
    }

    public static void renderStencil(PoseStack stack, IModel model, MapType ikData, StencilMap stencilMap, Form form)
    {
        if (!enabled || model == null || ikData == null || stencilMap == null)
        {
            return;
        }

        ModelIKCache.Compiled compiled = ModelIKCache.getFromData(model, ikData);

        if (compiled == null)
        {
            return;
        }

        Set<String> controllers = freeControllers(compiled);

        if (compiled.chains().isEmpty() && controllers.isEmpty())
        {
            return;
        }

        Map<String, PivotFrame> frames = collectFrames(model, compiled.chains(), controllers);
        float unit = DebugOverlay.modelUnit(model);

        try (RenderState state = new RenderState())
        {
            BBSRenderContext.current().setDepthTest(false);
            BBSRenderContext.current().setCull(false);
            BBSRenderContext.current().setShader(BBSShaders.getColor());

            stack.pushPose();

            try
            {
                if (model instanceof BOBJModel)
                {
                    stack.rotate(Axis.YP.rotation(MathUtils.PI));
                }

                BufferBuilder builder = BBSRenderContext.current().begin(PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

                for (ModelIKCache.CompiledChain chain : compiled.chains())
                {
                    Vector3f goal = position(frames, chain.target());

                    if (goal != null)
                    {
                        pickMarker(builder, stack, stencilMap, form, DebugOverlay.Shape.DIAMOND, goal, goalRadius(unit), chain.target());
                    }

                    if (!chain.poleTarget().isEmpty())
                    {
                        Vector3f pole = position(frames, chain.poleTarget());

                        if (pole != null)
                        {
                            pickMarker(builder, stack, stencilMap, form, DebugOverlay.Shape.CUBE, pole, poleRadius(unit), chain.poleTarget());
                        }
                    }
                }

                for (String controller : controllers)
                {
                    Vector3f point = position(frames, controller);

                    if (point != null)
                    {
                        pickMarker(builder, stack, stencilMap, form, DebugOverlay.Shape.DIAMOND, point, goalRadius(unit), controller);
                    }
                }

                Draw.drawBuffer(builder);
            }
            finally
            {
                stack.popPose();
            }
        }
    }

    private static float goalRadius(float unit)
    {
        return unit * GOAL_RADIUS * BBSSettings.ikHandleSize.get();
    }

    private static float poleRadius(float unit)
    {
        return unit * POLE_RADIUS * BBSSettings.ikHandleSize.get();
    }

    /** Controller bones that no chain already draws as its goal or pole handle. */
    private static Set<String> freeControllers(ModelIKCache.Compiled compiled)
    {
        Set<String> controllers = new HashSet<>(compiled.controllers());

        for (ModelIKCache.CompiledChain chain : compiled.chains())
        {
            controllers.remove(chain.target());
            controllers.remove(chain.poleTarget());
        }

        return controllers;
    }

    private static Map<String, PivotFrame> collectFrames(IModel model, List<ModelIKCache.CompiledChain> chains, Set<String> controllers)
    {
        Set<String> wanted = new HashSet<>(controllers);

        for (ModelIKCache.CompiledChain chain : chains)
        {
            wanted.add(chain.target());
            wanted.addAll(chain.chainRootToEffector());

            if (!chain.poleTarget().isEmpty())
            {
                wanted.add(chain.poleTarget());
            }
        }

        Map<String, PivotFrame> frames = new HashMap<>(wanted.size() * 2);
        ModelPivotFrames.collect(model, wanted, frames);

        return frames;
    }

    /** Draws one pickable marker in the next stencil id's colour and claims it for {@code bone}, so a click selects that bone. */
    private static void pickMarker(BufferBuilder builder, PoseStack stack, StencilMap stencilMap, Form form, DebugOverlay.Shape shape, Vector3f p, float radius, String bone)
    {
        int id = stencilMap.objectIndex;
        float[] color = {(id & 0xFF) / 255F, (id >> 8 & 0xFF) / 255F, (id >> 16 & 0xFF) / 255F};

        DebugOverlay.marker(builder, stack, shape, p, radius, color, 1F);
        stencilMap.addPicking(form, bone);
    }

    private static void drawChain(PoseStack stack, Map<String, PivotFrame> frames, ModelIKCache.CompiledChain chain, float[] goalColor, String selectedTip, float unit)
    {
        List<String> ids = chain.chainRootToEffector();
        int n = ids.size();

        if (n < 2)
        {
            return;
        }

        List<Vector3f> pts = new ArrayList<>(n);

        for (int i = 0; i < n; i++)
        {
            Vector3f p = position(frames, ids.get(i));

            if (p == null)
            {
                return;
            }

            pts.add(p);
        }

        Vector3f target = position(frames, chain.target());

        if (target == null)
        {
            return;
        }

        Vector3f pole = chain.poleTarget().isEmpty() ? null : position(frames, chain.poleTarget());

        boolean sel = selectedTip == null || selectedTip.isEmpty() || chain.tip().equals(selectedTip);
        float a = (sel ? 1F : 0.4F) * BBSSettings.ikHandleOpacity.get();
        float thickness = unit * LINE_THICKNESS;
        float dash = unit * DASH;

        Matrix4f matrix = stack.last().pose();
        BufferBuilder builder = BBSRenderContext.current().begin(PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

        DebugOverlay.segment(builder, matrix, thickness, true, dash, pts.get(n - 1), target, goalColor, 0.4F * a);

        if (pole != null)
        {
            DebugOverlay.segment(builder, matrix, thickness, true, dash, pts.get(1), pole, POLE, 0.4F * a);
        }

        DebugOverlay.marker(builder, stack, DebugOverlay.Shape.DIAMOND, target, goalRadius(unit), goalColor, a);

        if (pole != null)
        {
            DebugOverlay.marker(builder, stack, DebugOverlay.Shape.CUBE, pole, poleRadius(unit), POLE, a);
        }

        Draw.drawBuffer(builder);
    }

    private static Vector3f position(Map<String, PivotFrame> frames, String bone)
    {
        PivotFrame frame = frames.get(bone);

        return frame == null ? null : new Vector3f(frame.position());
    }

    private ModelIKDebug()
    {}
}
