package mchorse.bbs_mod.cubic.physics;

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
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ModelPhysicsDebug
{
    private static final float[] WIRE = {0.90F, 0.92F, 0.95F};
    private static final float[] TIP = {0.30F, 0.64F, 1.00F};
    private static final float[] TARGET = {0.22F, 0.84F, 0.55F};
    private static final float[] ANCHOR = {1.00F, 0.55F, 0.15F};
    private static final float[] WIND = {0.55F, 0.95F, 1.00F};

    /* Same scale as ModelIKDebug: fractions of the rig's mean rest bone length (DebugOverlay.modelUnit). */
    private static final float LINE_THICKNESS = 0.05F;
    private static final float DASH = 0.12F;
    private static final float TARGET_RADIUS = 0.15F;
    private static final float END_RADIUS = 0.1F;
    private static final float JOINT_RADIUS = 0.07F;
    private static final float WIND_RADIUS = 0.05F;

    /** Arrow length per unit of wind force, in chain-segment lengths, so the arrows scale with the chain. */
    private static final float WIND_ARROW_GAIN = 1.5F;

    private static final float EPS = 1.0e-6f;

    public static boolean enabled;

    private ModelPhysicsDebug()
    {
    }

    public static void render(PoseStack stack, IModel model, MapType physicsData, int age, String selectedRoot)
    {
        if (!enabled || model == null || physicsData == null)
        {
            return;
        }

        ModelPhysicsCache.Compiled compiled = ModelPhysicsCache.getFromData(model, physicsData);

        if (compiled == null || compiled.chains() == null || compiled.chains().isEmpty())
        {
            return;
        }

        Map<String, PivotFrame> frames = collectFrames(model, compiled);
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

                /* The wind is one field for the whole model: resolve its world direction and base magnitude once,
                 * plus the inverse of the current draw matrix so the world-space force can be carried back into the
                 * overlay's local drawing space for each arrow. */
                Vector3f windDir = new Vector3f();
                float windMagnitude = PhysicsForces.prepareWind(compiled.wind(), 1F, windDir);
                Matrix4f matrix = new Matrix4f(stack.last().pose());
                Matrix4f inverse = windMagnitude > 0F ? new Matrix4f(matrix).invert() : null;
                BufferBuilder builder = BBSRenderContext.current().begin(PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

                for (ModelPhysicsCache.CompiledChain chain : compiled.chains())
                {
                    List<Vector3f> pts = chainPoints(model, frames, chain);

                    if (pts == null)
                    {
                        continue;
                    }

                    boolean sel = selectedRoot == null || selectedRoot.isEmpty() || chain.attach().equals(selectedRoot);
                    float a = (sel ? 1F : 0.4F) * BBSSettings.ikHandleOpacity.get();

                    drawChain(builder, stack, frames, chain, pts, unit, a);

                    if (inverse != null)
                    {
                        drawWind(builder, stack, chain, pts, unit, a, compiled.wind(), windDir, windMagnitude, age, matrix, inverse);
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

    private static Map<String, PivotFrame> collectFrames(IModel model, ModelPhysicsCache.Compiled compiled)
    {
        Set<String> wanted = new HashSet<>();

        for (ModelPhysicsCache.CompiledChain chain : compiled.chains())
        {
            wanted.addAll(chain.chainRootToEnd());

            if (chain.targetBone() != null && !chain.targetBone().isEmpty())
            {
                wanted.add(chain.targetBone());
            }
        }

        Map<String, PivotFrame> frames = new HashMap<>(wanted.size() * 2);
        ModelPivotFrames.collect(model, wanted, frames);

        return frames;
    }

    public static void renderStencil(PoseStack stack, IModel model, MapType physicsData, StencilMap stencilMap, Form form)
    {
        if (!enabled || model == null || physicsData == null || stencilMap == null)
        {
            return;
        }

        ModelPhysicsCache.Compiled compiled = ModelPhysicsCache.getFromData(model, physicsData);

        if (compiled == null || compiled.chains() == null || compiled.chains().isEmpty())
        {
            return;
        }

        Map<String, PivotFrame> frames = collectFrames(model, compiled);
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

                for (ModelPhysicsCache.CompiledChain chain : compiled.chains())
                {
                    if (chain.targetBone() == null || chain.targetBone().isEmpty())
                    {
                        continue;
                    }

                    Vector3f target = position(frames, chain.targetBone());

                    if (target != null)
                    {
                        pickMarker(builder, stack, stencilMap, form, target, radius(unit, TARGET_RADIUS), chain.targetBone());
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

    private static float radius(float unit, float factor)
    {
        return unit * factor * BBSSettings.ikHandleSize.get();
    }

    /** Draws one pickable diamond encoding the next stencil id and claims it for {@code bone}, so a click selects that bone. */
    private static void pickMarker(BufferBuilder builder, PoseStack stack, StencilMap stencilMap, Form form, Vector3f p, float radius, String bone)
    {
        int id = stencilMap.objectIndex;
        float[] color = {(id & 0xFF) / 255F, (id >> 8 & 0xFF) / 255F, (id >> 16 & 0xFF) / 255F};

        DebugOverlay.marker(builder, stack, DebugOverlay.Shape.DIAMOND, p, radius, color, 1F);
        stencilMap.addPicking(form, bone);
    }

    private static float segmentUnit(float[] lengths)
    {
        if (lengths == null || lengths.length == 0)
        {
            return 0.25F;
        }

        float total = 0F;

        for (float length : lengths)
        {
            total += length;
        }

        return Math.max(total / lengths.length, EPS);
    }

    /** The chain's drawn points: each bone's pivot, then the reconstructed virtual tip. Null if any is missing. */
    private static List<Vector3f> chainPoints(IModel model, Map<String, PivotFrame> frames, ModelPhysicsCache.CompiledChain chain)
    {
        List<String> ids = chain.chainRootToEnd();
        int n = ids.size();

        if (n < 1)
        {
            return null;
        }

        List<Vector3f> pts = new ArrayList<>(n + 1);

        for (int i = 0; i < n; i++)
        {
            Vector3f p = position(frames, ids.get(i));

            if (p == null)
            {
                return null;
            }

            pts.add(p);
        }

        Vector3f tip = tipPosition(model, ids, frames, chain.restLengths());

        if (tip == null)
        {
            return null;
        }

        pts.add(tip);

        return pts;
    }

    private static void drawChain(BufferBuilder builder, PoseStack stack, Map<String, PivotFrame> frames, ModelPhysicsCache.CompiledChain chain, List<Vector3f> pts, float unit, float a)
    {
        Vector3f tip = pts.get(pts.size() - 1);
        Vector3f target = chain.targetBone() == null || chain.targetBone().isEmpty() ? null : position(frames, chain.targetBone());
        Matrix4f matrix = stack.last().pose();
        float thickness = unit * LINE_THICKNESS;

        for (int i = 0; i < pts.size() - 1; i++)
        {
            DebugOverlay.segment(builder, matrix, thickness, false, 0F, pts.get(i), pts.get(i + 1), WIRE, 0.9F * a);
        }

        if (target != null)
        {
            DebugOverlay.segment(builder, matrix, thickness, true, unit * DASH, tip, target, TARGET, 0.4F * a);
        }

        DebugOverlay.marker(builder, stack, DebugOverlay.Shape.DIAMOND, pts.get(0), radius(unit, END_RADIUS), ANCHOR, a);

        for (int i = 1; i < pts.size() - 1; i++)
        {
            DebugOverlay.marker(builder, stack, DebugOverlay.Shape.DIAMOND, pts.get(i), radius(unit, JOINT_RADIUS), WIRE, a);
        }

        DebugOverlay.marker(builder, stack, DebugOverlay.Shape.DIAMOND, tip, radius(unit, END_RADIUS), TIP, a);

        if (target != null)
        {
            DebugOverlay.marker(builder, stack, DebugOverlay.Shape.DIAMOND, target, radius(unit, TARGET_RADIUS), TARGET, a);
        }
    }

    /**
     * Draws the wind arrow at each free point of a chain: the force it currently feels, sampled from the same
     * noise the solver uses, so the arrows pulse with the gusts and vary along the chain just like the ripple.
     * Each arrow points in the displayed-world wind direction. The pinned anchor (point 0) feels no wind, so
     * it is skipped. Length is proportional to the force, scaled to the chain's segment length.
     */
    private static void drawWind(BufferBuilder builder, PoseStack stack, ModelPhysicsCache.CompiledChain chain, List<Vector3f> pts, float unit, float a, ModelPhysicsConfig.Wind wind, Vector3f windDir, float windMagnitude, int age, Matrix4f matrix, Matrix4f inverse)
    {
        float gain = segmentUnit(chain.restLengths()) * WIND_ARROW_GAIN;
        float thickness = unit * LINE_THICKNESS;
        Vector3f world = new Vector3f();
        Vector3f force = new Vector3f();

        for (int i = 1; i < pts.size(); i++)
        {
            Vector3f p = pts.get(i);

            /* Sample in the solver's world space (carry the local point out through the draw matrix), then
             * carry the world-space force back into local space so the arrow points the right way on screen. */
            matrix.transformPosition(world.set(p));
            PhysicsForces.windForceAt(windDir, windMagnitude, wind, age, world, force);
            inverse.transformDirection(force).mul(gain);

            Vector3f end = new Vector3f(p).add(force);

            DebugOverlay.segment(builder, matrix, thickness, false, 0F, p, end, WIND, 0.85F * a);
            DebugOverlay.marker(builder, stack, DebugOverlay.Shape.DIAMOND, end, radius(unit, WIND_RADIUS), WIND, a);
        }
    }

    /**
     * The solver simulates one virtual point past the last bone, and the last bone is rotated toward
     * it. Rebuilds that point from the bone's solved world rotation and the same rest direction the
     * rotation appliers used, so the drawn tip is exactly where the bone is pointing.
     */
    private static Vector3f tipPosition(IModel model, List<String> ids, Map<String, PivotFrame> frames, float[] lengths)
    {
        int n = ids.size();
        PivotFrame frame = frames.get(ids.get(n - 1));

        if (frame == null || lengths == null || lengths.length < n)
        {
            return null;
        }

        Vector3f dir = PhysicsRig.tipRestDirectionLocal(model, ids);

        if (dir == null || dir.lengthSquared() < EPS * EPS)
        {
            return null;
        }

        Quaternionf rotation = new Quaternionf(frame.worldRotation());

        rotation.transform(dir.normalize()).mul(lengths[n - 1]);

        return new Vector3f(frame.position()).add(dir);
    }

    private static Vector3f position(Map<String, PivotFrame> frames, String bone)
    {
        PivotFrame frame = frames.get(bone);

        return frame == null ? null : new Vector3f(frame.position());
    }
}
