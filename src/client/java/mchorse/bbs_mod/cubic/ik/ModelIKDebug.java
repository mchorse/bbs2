package mchorse.bbs_mod.cubic.ik;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.model.bobj.BOBJModel;
import mchorse.bbs_mod.cubic.render.CubicRenderer.PivotFrame;
import mchorse.bbs_mod.cubic.render.ModelPivotFrames;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.UnitSphere;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.MathUtils;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Minimal IK overlay: each chain is a clean run of thin wires through round
 * joint dots, the effector picked out in a warm accent, and the target shown as
 * a small dot inside a caged sphere. It reads the model-local pivot frames the
 * renderer already produced — IK is applied to the rig before this runs, so the
 * frames are the solved chain (re-solving would double-apply the pole angle).
 * Gated globally by {@link #enabled}.
 *
 * <p>{@link #renderStencil} mirrors the goal markers into the picking pass so a
 * click on a green target selects its bone, exactly as if its (often mesh-less)
 * bone had been clicked directly.
 */
public final class ModelIKDebug
{
    private static final float[] WIRE = {0.90F, 0.92F, 0.95F};
    private static final float[] EFFECTOR = {0.30F, 0.64F, 1.00F};
    /* Controller green — package-private: also the default color of phantom controller
     * groups (ModelIKPhantoms), so proxies read as controllers by default. */
    static final float[] GOAL = {0.22F, 0.84F, 0.55F};
    private static final float[] POLE = {1.00F, 0.55F, 0.15F};

    /* Handle radii as a fraction of the chain's mean bone length (chainUnit). The
     * visual overlay and the pick stencil both size their spheres from these, so a
     * controller's clickable sphere is exactly the sphere that's drawn. */
    private static final float JOINT_RADIUS = 0.07F;
    private static final float EFFECTOR_RADIUS = 0.1F;
    private static final float GOAL_RADIUS = 0.12F;
    private static final float POLE_RADIUS = 0.1F;

    public static boolean enabled;

    /**
     * True while the IK configuration panel ({@code UIModelIKFormPanel}) is open in the form
     * editor. The full chain (wires, joints, effector) is drawn only then; everywhere else the
     * overlay shows just the goal (controller) and pole handles, so the solved skeleton doesn't
     * clutter the scene.
     */
    public static boolean editing;

    private ModelIKDebug()
    {
    }

    public static void render(MatrixStack stack, IModel model, MapType ikData, String selectedTip)
    {
        if (!enabled || model == null || ikData == null)
        {
            return;
        }

        ModelIKCache.Compiled compiled = ModelIKCache.getFromData(model, ikData);

        if (compiled == null || compiled.chains() == null || compiled.chains().isEmpty())
        {
            return;
        }

        Map<String, PivotFrame> frames = collectFrames(model, compiled);

        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        stack.push();

        if (model instanceof BOBJModel)
        {
            stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
        }

        boolean controllersOnly = !editing;

        for (ModelIKCache.CompiledChain chain : compiled.chains())
        {
            drawChain(stack, frames, chain, selectedTip, controllersOnly);
        }

        stack.pop();

        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }

    private static Map<String, PivotFrame> collectFrames(IModel model, ModelIKCache.Compiled compiled)
    {
        Set<String> wanted = new HashSet<>();

        for (ModelIKCache.CompiledChain chain : compiled.chains())
        {
            wanted.add(chain.target());
            wanted.addAll(chain.chainRootToEffector());

            if (chain.poleTarget() != null && !chain.poleTarget().isEmpty())
            {
                wanted.add(chain.poleTarget());
            }
        }

        Map<String, PivotFrame> frames = new HashMap<>(wanted.size() * 2);
        ModelPivotFrames.collect(model, wanted, frames);

        return frames;
    }

    /**
     * Mirrors the goals into the picking pass: a pickable sphere at each goal,
     * registered under the chain's target bone. Must run after the model's bones
     * are registered so the goal ids fall right after them — the sphere is drawn in
     * {@code stencilMap.objectIndex}'s colour and {@code addPicking} then claims that
     * same id. The matrix matches the visual overlay's.
     *
     * <p>Round, not boxed: the handles read as dots on screen, so a box made the
     * clickable area disagree with them — its corners stuck out past the dot in some
     * views and its flat faces fell short in others, and which it did changed as the
     * viewport turned. A sphere's silhouette is the same circle from every angle.
     */
    public static void renderStencil(MatrixStack stack, IModel model, MapType ikData, StencilMap stencilMap, Form form)
    {
        if (!enabled || model == null || ikData == null || stencilMap == null)
        {
            return;
        }

        ModelIKCache.Compiled compiled = ModelIKCache.getFromData(model, ikData);

        if (compiled == null || compiled.chains() == null || compiled.chains().isEmpty())
        {
            return;
        }

        Map<String, PivotFrame> frames = collectFrames(model, compiled);

        RenderSystem.disableDepthTest();

        stack.push();

        if (model instanceof BOBJModel)
        {
            stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
        }

        for (ModelIKCache.CompiledChain chain : compiled.chains())
        {
            float unit = chainUnit(frames, chain.chainRootToEffector());
            Vector3f goal = position(frames, chain.target());

            if (goal != null)
            {
                pickMarker(stack, stencilMap, form, goal, unit * GOAL_RADIUS, chain.target());
            }

            if (chain.poleTarget() != null && !chain.poleTarget().isEmpty())
            {
                Vector3f pole = position(frames, chain.poleTarget());

                if (pole != null)
                {
                    pickMarker(stack, stencilMap, form, pole, unit * POLE_RADIUS, chain.poleTarget());
                }
            }
        }

        stack.pop();

        RenderSystem.enableDepthTest();
    }

    /** Draws one pickable sphere in the next stencil id's colour and claims it for {@code bone}, so a click selects that bone. */
    private static void pickMarker(MatrixStack stack, StencilMap stencilMap, Form form, Vector3f p, float s, String bone)
    {
        int id = stencilMap.objectIndex;

        UnitSphere.draw(stack, p.x, p.y, p.z, s, (id & 0xFF) / 255F, (id >> 8 & 0xFF) / 255F, (id >> 16 & 0xFF) / 255F, 1F);

        stencilMap.addPicking(form, bone);
    }

    /** Mean bone length of the chain: the summed segment length over the segment count.
     *  This is the scale the goal and pole handles are sized against, shared by the visual
     *  overlay and the pick stencil so a handle is exactly as clickable as it is drawn.
     *  Returns {@code 0} for a degenerate or unresolved chain. */
    private static float chainUnit(Map<String, PivotFrame> frames, List<String> ids)
    {
        int n = ids.size();

        if (n < 2)
        {
            return 0F;
        }

        float total = 0F;

        for (int i = 0; i < n - 1; i++)
        {
            Vector3f a = position(frames, ids.get(i));
            Vector3f b = position(frames, ids.get(i + 1));

            if (a == null || b == null)
            {
                return 0F;
            }

            total += a.distance(b);
        }

        return total / (n - 1);
    }

    private static void drawChain(MatrixStack stack, Map<String, PivotFrame> frames, ModelIKCache.CompiledChain chain, String selectedTip, boolean controllersOnly)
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

        Vector3f pole = chain.poleTarget() == null || chain.poleTarget().isEmpty() ? null : position(frames, chain.poleTarget());
        Vector3f tip = pts.get(n - 1);

        float unit = chainUnit(frames, ids);
        boolean sel = selectedTip == null || selectedTip.isEmpty() || chain.tip().equals(selectedTip);
        float a = sel ? 1F : 0.4F;

        /* Lines (chain wires + faint goal/pole bridges) and the joint/effector
         * dots make up the skeleton — skipped in controllers-only mode, where
         * only the goal and pole handles are wanted. */
        if (!controllersOnly)
        {
            Matrix4f matrix = stack.peek().getPositionMatrix();

            BufferBuilder lines = Tessellator.getInstance().getBuffer();
            lines.begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);

            for (int i = 0; i < n - 1; i++)
            {
                addLine(lines, matrix, pts.get(i), pts.get(i + 1), WIRE, 0.9F * a);
            }

            addLine(lines, matrix, tip, target, GOAL, 0.4F * a);

            if (pole != null)
            {
                addLine(lines, matrix, pts.get(1), pole, POLE, 0.4F * a);
            }

            Draw.drawBuffer(lines);
        }

        /* Solid spheres: the goal (controller) and pole are always drawn; the
         * chain joints and the accented effector only with the full skeleton. Each
         * is one draw of the shared GPU sphere, so no geometry is built per frame —
         * and the pick pass draws that same sphere, so what is clickable is exactly
         * what is visible. */
        if (!controllersOnly)
        {
            for (int i = 0; i < n - 1; i++)
            {
                orb(stack, pts.get(i), unit * JOINT_RADIUS, WIRE, a);
            }

            orb(stack, tip, unit * EFFECTOR_RADIUS, EFFECTOR, a);
        }

        orb(stack, target, unit * GOAL_RADIUS, GOAL, a);

        if (pole != null)
        {
            orb(stack, pole, unit * POLE_RADIUS, POLE, a);
        }
    }

    private static void orb(MatrixStack stack, Vector3f p, float radius, float[] col, float a)
    {
        UnitSphere.draw(stack, p.x, p.y, p.z, radius, col[0], col[1], col[2], a);
    }

    private static Vector3f position(Map<String, PivotFrame> frames, String bone)
    {
        PivotFrame frame = frames.get(bone);

        return frame == null ? null : new Vector3f(frame.position());
    }

    private static void addLine(BufferBuilder builder, Matrix4f matrix, Vector3f p1, Vector3f p2, float[] col, float a)
    {
        builder.vertex(matrix, p1.x, p1.y, p1.z).color(col[0], col[1], col[2], a).next();
        builder.vertex(matrix, p2.x, p2.y, p2.z).color(col[0], col[1], col[2], a).next();
    }
}
