package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;

/**
 * One unit-radius sphere living on the GPU, drawn anywhere by matrix.
 *
 * <p>Overlay markers (IK goals, poles, joints) used to tessellate a fresh sphere into
 * the immediate-mode buffer every frame, for every marker — thousands of sin/cos and
 * vertex writes per frame for geometry that never changes. This uploads the sphere
 * ONCE and reduces each marker to a transform plus a draw call: position and radius
 * ride the model-view matrix, and the tint rides the shader's colour modulator.
 *
 * <p>The vertices are white, so the modulator <em>is</em> the resulting colour. That is
 * what lets a single shared buffer also serve the picking pass, where every marker has
 * to come out in a different colour (its stencil id) — the same trick {@code Gizmo}
 * uses for its trackball sphere.
 *
 * <p>A sphere is its own billboard: its silhouette is a screen-space circle from every
 * angle, so as a pick shape it needs no orientation and behaves the same whichever way
 * the viewport is turned — unlike a box, whose corners swing in and out of the cursor.
 */
public final class UnitSphere
{
    private static final int RINGS = 16;
    private static final int SECTORS = 16;

    private static VertexBuffer vbo;

    private UnitSphere()
    {
    }

    /**
     * Draws the shared sphere at {@code (x, y, z)} in {@code stack}'s space, scaled to
     * {@code radius} and tinted {@code (r, g, b, a)}. The caller owns the surrounding
     * render state (blending, depth, culling) exactly as with the immediate-mode helpers.
     */
    public static void draw(MatrixStack stack, float x, float y, float z, float radius, float r, float g, float b, float a)
    {
        VertexBuffer buffer = get();

        /* Same pair BufferRenderer.drawWithGlobalProgram would have fed the shader, with
         * the marker's own placement appended — so a VBO draw lands exactly where the
         * immediate-mode vertices used to, whatever the caller left on the stack. */
        Matrix4f matrix = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(stack.peek().getPositionMatrix());

        matrix.translate(x, y, z);
        matrix.scale(radius);

        RenderSystem.setShaderColor(r, g, b, a);

        buffer.bind();
        buffer.draw(matrix, RenderSystem.getProjectionMatrix(), GameRenderer.getPositionColorProgram());
        VertexBuffer.unbind();

        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    /**
     * Uploads the sphere on first use. Built through a private {@link BufferBuilder}
     * rather than the shared {@link net.minecraft.client.render.Tessellator} one, so a
     * first draw that happens to land between someone else's {@code begin}/{@code end}
     * can't corrupt their batch.
     */
    private static VertexBuffer get()
    {
        if (vbo == null)
        {
            vbo = new VertexBuffer(VertexBuffer.Usage.STATIC);

            BufferBuilder builder = new BufferBuilder(RINGS * SECTORS * 6 * VertexFormats.POSITION_COLOR.getVertexSizeByte());

            builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
            Draw.sphere(builder, new MatrixStack(), 1F, RINGS, SECTORS, 1F, 1F, 1F, 1F);

            vbo.bind();
            vbo.upload(builder.end());
            VertexBuffer.unbind();
        }

        return vbo;
    }
}
