package mchorse.bbs_mod.cubic.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import mchorse.bbs_mod.bobj.BOBJBone;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.model.bobj.BOBJModel;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.AreaViewport;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Shared drawing of the model debug overlays: hairline or volumetric, solid or dashed
 * lines, and markers. Everything is emitted through the given matrix from raw vertices
 * and cross-product bases, because {@code Draw.fillBoxTo}'s camera-convention angles
 * diverge under the model stack.
 *
 * <p>In the world pass, the overlay is collected into one buffer and an editor viewport
 * draws it later in the UI pass ({@link #renderInterface}), in the same space as the
 * gizmo. When no viewport drew it in the previous frame, it draws in the world.</p>
 */
public final class DebugOverlay
{
    private static final float FALLBACK_UNIT = 0.25F;
    private static final float EPS = 1.0e-6F;

    private static final BufferAllocator DEFERRED_ALLOCATOR = new BufferAllocator(4096);
    private static final Matrix4f DEFERRED_PROJECTION = new Matrix4f();

    private static BufferBuilder deferred;
    private static boolean deferring;
    private static boolean claimed;

    private DebugOverlay()
    {}

    /**
     * Called at the start of the world pass. The overlay is deferred to the UI pass
     * only when a viewport drew it in the previous frame.
     */
    public static void startFrame()
    {
        discard();

        deferring = claimed;
        claimed = false;
    }

    /** A POSITION_COLOR triangles buffer to emit overlay geometry into. Finish it with {@link #end}. */
    public static BufferBuilder begin()
    {
        if (deferring && BBSRendering.isRenderingWorld())
        {
            if (deferred == null)
            {
                DEFERRED_PROJECTION.set(RenderSystem.getProjectionMatrix());
                deferred = new BufferBuilder(DEFERRED_ALLOCATOR, VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
            }

            return deferred;
        }

        return Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
    }

    public static void end(BufferBuilder builder)
    {
        if (builder != deferred)
        {
            Draw.drawBuffer(builder);
        }
    }

    /**
     * Draw the overlay collected in this frame's world pass over the viewport {@code area},
     * with the projection the world was rendered with. A viewport must call this every
     * frame (also when it has nothing to draw), else the overlay goes back to the world pass.
     */
    public static void renderInterface(UIContext context, Area area)
    {
        claimed = true;

        BuiltBuffer built = deferred == null ? null : deferred.endNullable();

        deferred = null;

        if (built == null)
        {
            return;
        }

        context.batcher.flush();

        MatrixStackUtils.cacheMatrices();
        RenderSystem.setProjectionMatrix(DEFERRED_PROJECTION, VertexSorter.BY_Z);
        AreaViewport.apply(context, area);

        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        BufferRenderer.drawWithGlobalProgram(built);

        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();

        AreaViewport.restore();
        MatrixStackUtils.restoreMatrices();

        /* Leave the depth state the UI expects after a 3D interlude, same as the gizmo */
        RenderStates.depthAlways();
    }

    private static void discard()
    {
        if (deferred == null)
        {
            return;
        }

        BuiltBuffer built = deferred.endNullable();

        deferred = null;

        if (built != null)
        {
            built.close();
        }
    }

    /**
     * The average REST bone length of the whole rig, so every marker on a model has the
     * same size that does not change with the pose or the chain's length. Cubic pivots
     * are in pixels, BOBJ rest matrices are already in blocks.
     */
    public static float modelUnit(IModel model)
    {
        float total = 0F;
        int bones = 0;

        if (model instanceof Model cubic)
        {
            for (ModelGroup group : cubic.getAllGroups())
            {
                float length = group.initial.translate.length() / 16F;

                if (length > EPS)
                {
                    total += length;
                    bones++;
                }
            }
        }
        else if (model instanceof BOBJModel bobj)
        {
            Vector3f translation = new Vector3f();

            for (BOBJBone bone : bobj.getArmature().bones.values())
            {
                float length = bone.relBoneMat.getTranslation(translation).length();

                if (length > EPS)
                {
                    total += length;
                    bones++;
                }
            }
        }

        return bones > 0 ? total / bones : FALLBACK_UNIT;
    }

    public static float[] rgb(int color)
    {
        return new float[] {Colors.getR(color), Colors.getG(color), Colors.getB(color)};
    }

    /** A hairline when {@code thickness} is zero (DEBUG_LINES buffer), a prism otherwise (TRIANGLES buffer). */
    public static void segment(BufferBuilder builder, Matrix4f matrix, float thickness, boolean dashed, float dash, Vector3f p1, Vector3f p2, float[] col, float a)
    {
        if (!dashed || dash <= 0F)
        {
            solid(builder, matrix, thickness, p1, p2, col, a);

            return;
        }

        int count = Math.max(1, Math.round(p1.distance(p2) / dash));

        /* An odd dash count keeps both endpoints solid. */
        if (count % 2 == 0)
        {
            count++;
        }

        for (int i = 0; i < count; i += 2)
        {
            Vector3f d1 = new Vector3f(p1).lerp(p2, i / (float) count);
            Vector3f d2 = new Vector3f(p1).lerp(p2, (i + 1) / (float) count);

            solid(builder, matrix, thickness, d1, d2, col, a);
        }
    }

    /** A marker of the given shape at {@code p}. The factors even out the shapes' visual footprint at equal sizes. */
    public static void marker(BufferBuilder builder, MatrixStack stack, Shape shape, Vector3f p, float radius, float[] col, float a)
    {
        stack.push();
        stack.translate(p.x, p.y, p.z);

        if (shape == Shape.CUBE)
        {
            float s = radius * 0.8F;

            Draw.fillBox(builder, stack, -s, -s, -s, s, s, s, col[0], col[1], col[2], a);
        }
        else
        {
            diamond(builder, stack.peek().getPositionMatrix(), radius * 1.3F, col, a);
        }

        stack.pop();
    }

    private static void solid(BufferBuilder builder, Matrix4f matrix, float thickness, Vector3f p1, Vector3f p2, float[] col, float a)
    {
        if (thickness > 0F)
        {
            prism(builder, matrix, p1, p2, thickness, col, a);
        }
        else
        {
            builder.vertex(matrix, p1.x, p1.y, p1.z).color(col[0], col[1], col[2], a);
            builder.vertex(matrix, p2.x, p2.y, p2.z).color(col[0], col[1], col[2], a);
        }
    }

    private static void prism(BufferBuilder builder, Matrix4f matrix, Vector3f p1, Vector3f p2, float thickness, float[] col, float a)
    {
        Vector3f d = new Vector3f(p2).sub(p1);
        float len2 = d.lengthSquared();

        if (len2 < 1e-12F)
        {
            return;
        }

        Vector3f ref = d.y * d.y > 0.98F * len2 ? new Vector3f(1F, 0F, 0F) : new Vector3f(0F, 1F, 0F);
        Vector3f u = new Vector3f(d).cross(ref).normalize().mul(thickness * 0.5F);
        Vector3f v = new Vector3f(d).cross(u).normalize().mul(thickness * 0.5F);

        Vector3f c1 = new Vector3f(p1).add(u).add(v);
        Vector3f c2 = new Vector3f(p1).sub(u).add(v);
        Vector3f c3 = new Vector3f(p1).sub(u).sub(v);
        Vector3f c4 = new Vector3f(p1).add(u).sub(v);
        Vector3f c5 = new Vector3f(p2).add(u).add(v);
        Vector3f c6 = new Vector3f(p2).sub(u).add(v);
        Vector3f c7 = new Vector3f(p2).sub(u).sub(v);
        Vector3f c8 = new Vector3f(p2).add(u).sub(v);

        quad(builder, matrix, c1, c2, c6, c5, col, a);
        quad(builder, matrix, c2, c3, c7, c6, col, a);
        quad(builder, matrix, c3, c4, c8, c7, col, a);
        quad(builder, matrix, c4, c1, c5, c8, col, a);
        quad(builder, matrix, c1, c2, c3, c4, col, a);
        quad(builder, matrix, c5, c6, c7, c8, col, a);
    }

    /** An octahedron with apexes at {@code s} along every axis. */
    private static void diamond(BufferBuilder builder, Matrix4f m, float s, float[] col, float a)
    {
        tri(builder, m, 0, s, 0, s, 0, 0, 0, 0, s, col, a);
        tri(builder, m, 0, s, 0, 0, 0, s, -s, 0, 0, col, a);
        tri(builder, m, 0, s, 0, -s, 0, 0, 0, 0, -s, col, a);
        tri(builder, m, 0, s, 0, 0, 0, -s, s, 0, 0, col, a);
        tri(builder, m, 0, -s, 0, 0, 0, s, s, 0, 0, col, a);
        tri(builder, m, 0, -s, 0, -s, 0, 0, 0, 0, s, col, a);
        tri(builder, m, 0, -s, 0, 0, 0, -s, -s, 0, 0, col, a);
        tri(builder, m, 0, -s, 0, s, 0, 0, 0, 0, -s, col, a);
    }

    private static void quad(BufferBuilder builder, Matrix4f matrix, Vector3f p1, Vector3f p2, Vector3f p3, Vector3f p4, float[] col, float a)
    {
        tri(builder, matrix, p1.x, p1.y, p1.z, p2.x, p2.y, p2.z, p3.x, p3.y, p3.z, col, a);
        tri(builder, matrix, p1.x, p1.y, p1.z, p3.x, p3.y, p3.z, p4.x, p4.y, p4.z, col, a);
    }

    private static void tri(BufferBuilder builder, Matrix4f matrix, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float[] col, float a)
    {
        builder.vertex(matrix, x1, y1, z1).color(col[0], col[1], col[2], a);
        builder.vertex(matrix, x2, y2, z2).color(col[0], col[1], col[2], a);
        builder.vertex(matrix, x3, y3, z3).color(col[0], col[1], col[2], a);
    }

    public enum Shape
    {
        CUBE, DIAMOND
    }
}
