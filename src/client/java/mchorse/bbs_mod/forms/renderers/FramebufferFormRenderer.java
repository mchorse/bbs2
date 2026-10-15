package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.graphics.OverlayTexture;
import mchorse.bbs_mod.client.BBSShaders;

import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.VertexSorter;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.FramebufferForm;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.graphics.FramebufferPool;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.Quad;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.Minecraft;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import mchorse.bbs_mod.graphics.vertex.BufferBuilder;
import mchorse.bbs_mod.graphics.vertex.BufferRenderer;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import mchorse.bbs_mod.graphics.LightmapTextureManager;
import mchorse.bbs_mod.graphics.vertex.Tessellator;
import mchorse.bbs_mod.graphics.vertex.VertexConsumer;
import mchorse.bbs_mod.graphics.vertex.VertexFormat;
import mchorse.bbs_mod.graphics.vertex.VertexFormats;
import mchorse.bbs_mod.graphics.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import java.util.Map;
import java.util.function.Supplier;

public class FramebufferFormRenderer extends FormRenderer<FramebufferForm>
{
    private static final Quad quad = new Quad();
    private static final Quad uvQuad = new Quad();

    public FramebufferFormRenderer(FramebufferForm form)
    {
        super(form);
    }

    @Override
    protected void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        context.batcher.icon(Icons.CAMERA, (x1 + x2) / 2F, (y1 + y2) / 2F, 0.5F, 0.5F);
    }

    @Override
    public void renderBodyParts(FormRenderingContext context)
    {
        int width = MathUtils.clamp(this.form.width.get(), 2, 4096);
        int height = MathUtils.clamp(this.form.height.get(), 2, 4096);
        FramebufferPool pool = BBSModClient.getFramebuffers().getFormFramebuffers();
        Framebuffer framebuffer = pool.get(width, height);

        try
        {
            this.renderFramebuffer(context, framebuffer);
        }
        finally
        {
            pool.release(framebuffer);
        }
    }

    private void renderFramebuffer(FormRenderingContext context, Framebuffer framebuffer)
    {
        int prevDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int prevRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);

        int[] viewport = new int[4];

        RenderStates.getIntegers(GL11.GL_VIEWPORT, viewport);

        int cullFace = GL11.glGetInteger(GL11.GL_CULL_FACE_MODE);
        boolean scissorEnabled = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        boolean stencilEnabled = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        boolean depthEnabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int depthFunction = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        int[] scissorBox = new int[4];
        int[] colorMask = new int[4];

        RenderStates.getIntegers(GL11.GL_SCISSOR_BOX, scissorBox);
        RenderStates.getIntegers(GL11.GL_COLOR_WRITEMASK, colorMask);

        Vector3f light0 = RenderSystem.shaderLightDirections[0];
        Vector3f light1 = RenderSystem.shaderLightDirections[1];
        Matrix4f projectionMatrix = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorter vertexSorter = RenderSystem.getVertexSorting();
        int light = context.light;

        GlStateManager.cullFace(GlStateManager.CullFace.BACK);
        /* Opposite lights, so both sides of double-sided quads (billboards) are fully lit: without
         * culling their back side (normal -Z, drawn last at the same depth) wins, and two lights
         * along +Z shade it at the 0.4 ambient minimum */
        RenderSystem.setShaderLights(new Vector3f(0F, 0F, 1F), new Vector3f(0F, 0F, -1F));
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(-1F, 1F, -1F, 1F, -500F, 500F), VertexSorter.BY_Z);
        RenderSystem.getModelViewStack().push();
        RenderSystem.getModelViewStack().peek().getPositionMatrix().identity();
        RenderSystem.getModelViewStack().peek().getNormalMatrix().identity();
        RenderSystem.applyModelViewMatrix();

        context.stack.push();
        context.stack.peek().getPositionMatrix().identity();
        context.stack.peek().getNormalMatrix().identity();

        context.light = LightmapTextureManager.MAX_LIGHT_COORDINATE;

        /* Blending as GL really holds it, not as GlStateManager's cache believes. A shader pack's
         * per-draw-buffer blend modes are set by Iris with indexed GL calls the cache never sees,
         * and put back through the cache - which skips the real call when it already thinks the
         * default is in place. So after a pack's entity program the world runs with the alpha
         * factors ZERO/ONE (keep what the target already holds) on draw buffer 0, while the cache
         * says ONE/ZERO. This buffer is cleared to alpha 0, and every part's defaultBlendFunc()
         * was a no-op against that cache: the parts painted their colours, alpha stayed 0, and the
         * quad drew a fully transparent picture - only in the world pass, only under a pack (the
         * shadow pass and the UI carry no such override, and there the same buffer filled fine).
         * A raw reset puts GL at the default, the tracked calls put the cache there too, and from
         * here the parts' own blend calls mean what they say. Nothing is put back afterwards: the
         * pack re-applies its overrides on its next program bind, and a cache that agrees with GL
         * is the state everything else assumes. */
        GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GL11.glEnable(GL11.GL_BLEND);
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableBlend();

        try
        {
            RenderSystem.disableScissor();
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);

            /* glClear obeys write masks; force both GL and Minecraft's cache to allow the clear. */
            GL11.glDepthMask(true);
            GL11.glColorMask(true, true, true, true);
            RenderSystem.depthMask(true);
            RenderSystem.colorMask(true, true, true, true);
            framebuffer.apply();
            RenderStates.clearTransparent();
            context.light = LightmapTextureManager.MAX_LIGHT_COORDINATE;
            BBSRendering.renderOffscreen(() -> super.renderBodyParts(context));
        }
        finally
        {
            RenderSystem.depthMask(depthMask);
            RenderSystem.depthFunc(depthFunction);
            RenderSystem.colorMask(colorMask[0] != 0, colorMask[1] != 0, colorMask[2] != 0, colorMask[3] != 0);

            if (depthEnabled)
            {
                RenderSystem.enableDepthTest();
            }
            else
            {
                RenderSystem.disableDepthTest();
            }

            if (stencilEnabled)
            {
                GL11.glEnable(GL11.GL_STENCIL_TEST);
            }
            else
            {
                GL11.glDisable(GL11.GL_STENCIL_TEST);
            }

            context.light = light;
            context.stack.pop();

            RenderStates.bindDrawFramebuffer(prevDraw);
            RenderStates.bindReadFramebuffer(prevRead);
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);

            if (scissorEnabled)
            {
                RenderSystem.enableScissor(scissorBox[0], scissorBox[1], scissorBox[2], scissorBox[3]);
            }
            else
            {
                RenderSystem.disableScissor();
            }

            RenderSystem.setShaderLights(light0, light1);
            RenderSystem.getModelViewStack().pop();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projectionMatrix, vertexSorter);
            GlStateManager.cullFace(cullFace == GL11.GL_FRONT ? GlStateManager.CullFace.FRONT : cullFace == GL11.GL_BACK ? GlStateManager.CullFace.BACK : GlStateManager.CullFace.FRONT_AND_BACK);
        }

        /* The picture holds the children's stencil indices while picking, so it must reach the
         * stencil buffer unchanged: no lightmap (1.12.2's tops out below white and flickers every
         * tick, which shifted the indices of later bones) and no form tint */
        boolean picking = context.isPicking();
        VertexFormat format = picking ? VertexFormats.POSITION_TEXTURE_COLOR : VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL;
        Supplier<ShaderProgram> shader = picking ? BBSShaders::getPositionTexColorProgram : BBSShaders::getRenderTypeEntityTranslucentProgram;
        int color = picking ? Colors.WHITE : context.color;

        this.renderModel(framebuffer.getMainTexture(), format, shader, context.stack, context.overlay, context.light, color, context.getTransition());
    }

    private void renderModel(Texture texture, VertexFormat format, Supplier<ShaderProgram> shader, MatrixStack matrices, int overlay, int light, int overlayColor, float transition)
    {
        float w = texture.width;
        float h = texture.height;

        Vector4f crop = new Vector4f(0, 0, 0, 0);
        float uvTLx = crop.x / w;
        float uvTLy = crop.y / h;
        float uvBRx = 1 - crop.z / w;
        float uvBRy = 1 - crop.w / h;

        uvQuad.p1.set(uvTLx, 1F - uvTLy, 0);
        uvQuad.p2.set(uvBRx, 1F - uvTLy, 0);
        uvQuad.p3.set(uvTLx, 1F - uvBRy, 0);
        uvQuad.p4.set(uvBRx, 1F - uvBRy, 0);

        float scale = this.form.scale.get() * 2F;
        float ratioX = (w > h ? h / w : 1F) * scale;
        float ratioY = (h > w ? w / h : 1F) * scale;
        float TLx = (uvTLx - 0.5F) * ratioY;
        float TLy = -(uvTLy - 0.5F) * ratioX;
        float BRx = (uvBRx - 0.5F) * ratioY;
        float BRy = -(uvBRy - 0.5F) * ratioX;

        quad.p1.set(TLx, TLy, 0);
        quad.p2.set(BRx, TLy, 0);
        quad.p3.set(TLx, BRy, 0);
        quad.p4.set(BRx, BRy, 0);

        this.renderQuad(format, texture, shader, matrices, overlay, light, overlayColor, transition);
    }

    private void renderQuad(VertexFormat format, Texture texture, Supplier<ShaderProgram> shader, MatrixStack matrices, int overlay, int light, int overlayColor, float transition)
    {
        BufferBuilder builder = Tessellator.getInstance().getBuffer();
        Color color = Color.white();
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        /* A shader pack transforms the normal by the model view matrix, like the position, while
         * BBS's entity shader shades it directly against world space lights (in films the camera
         * rotation lives in the stack's position matrix, and its normal matrix stays world space) */
        Matrix3f normalMatrix = BBSRendering.isWorldShadersEnabled() ? matrix.normal(new Matrix3f()) : matrices.peek().getNormalMatrix();
        /* Normalized here, because vertex normals are packed as bytes, and the unnormalized
         * normal of a scaled position matrix overflows them into a random direction */
        Vector3f front = normalMatrix.transform(0F, 0F, 1F, new Vector3f()).normalize();
        Vector3f back = new Vector3f(front).negate();

        color.mul(overlayColor);

        EntityRenderer entityRenderer = Minecraft.getMinecraft().entityRenderer;

        entityRenderer.enableLightmap();
        RenderSystem.setShaderTexture(1, OverlayTexture.getTexture());

        BBSModClient.getTextures().bindTexture(texture);
        RenderSystem.setShader(shader);

        texture.bind();
        builder.begin(VertexFormat.DrawMode.TRIANGLES, format);

        this.fill(format, builder, matrix, quad.p3.x, quad.p3.y, color, uvQuad.p3.x, uvQuad.p3.y, overlay, light, front).next();
        this.fill(format, builder, matrix, quad.p2.x, quad.p2.y, color, uvQuad.p2.x, uvQuad.p2.y, overlay, light, front).next();
        this.fill(format, builder, matrix, quad.p1.x, quad.p1.y, color, uvQuad.p1.x, uvQuad.p1.y, overlay, light, front).next();

        this.fill(format, builder, matrix, quad.p3.x, quad.p3.y, color, uvQuad.p3.x, uvQuad.p3.y, overlay, light, front).next();
        this.fill(format, builder, matrix, quad.p4.x, quad.p4.y, color, uvQuad.p4.x, uvQuad.p4.y, overlay, light, front).next();
        this.fill(format, builder, matrix, quad.p2.x, quad.p2.y, color, uvQuad.p2.x, uvQuad.p2.y, overlay, light, front).next();

        this.fill(format, builder, matrix, quad.p1.x, quad.p1.y, color, uvQuad.p1.x, uvQuad.p1.y, overlay, light, back).next();
        this.fill(format, builder, matrix, quad.p2.x, quad.p2.y, color, uvQuad.p2.x, uvQuad.p2.y, overlay, light, back).next();
        this.fill(format, builder, matrix, quad.p3.x, quad.p3.y, color, uvQuad.p3.x, uvQuad.p3.y, overlay, light, back).next();

        this.fill(format, builder, matrix, quad.p2.x, quad.p2.y, color, uvQuad.p2.x, uvQuad.p2.y, overlay, light, back).next();
        this.fill(format, builder, matrix, quad.p4.x, quad.p4.y, color, uvQuad.p4.x, uvQuad.p4.y, overlay, light, back).next();
        this.fill(format, builder, matrix, quad.p3.x, quad.p3.y, color, uvQuad.p3.x, uvQuad.p3.y, overlay, light, back).next();

        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        int cullFace = GL11.glGetInteger(GL11.GL_CULL_FACE_MODE);

        /* Both sides share the depth, so without culling the back side (drawn last) wins and
         * a shader pack lights the picture as if it faced away from the camera */
        RenderStates.cullBlockFaces();
        GlStateManager.cullFace(GlStateManager.CullFace.BACK);
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableBlend();
        BufferRenderer.drawWithGlobalProgram(builder.end());

        if (cull)
        {
            RenderSystem.enableCull();
        }
        else
        {
            RenderSystem.disableCull();
        }

        GlStateManager.cullFace(cullFace == GL11.GL_FRONT ? GlStateManager.CullFace.FRONT : cullFace == GL11.GL_BACK ? GlStateManager.CullFace.BACK : GlStateManager.CullFace.FRONT_AND_BACK);
        entityRenderer.disableLightmap();
        RenderSystem.setShaderTexture(1, 0);
    }

    private VertexConsumer fill(VertexFormat format, VertexConsumer consumer, Matrix4f matrix, float x, float y, Color color, float u, float v, int overlay, int light, Vector3f normal)
    {
        if (format == VertexFormats.POSITION_TEXTURE_COLOR)
        {
            return consumer.vertex(matrix, x, y, 0F).texture(u, v).color(color.r, color.g, color.b, color.a);
        }

        return consumer.vertex(matrix, x, y, 0F).color(color.r, color.g, color.b, color.a).texture(u, v).overlay(overlay).light(light).normal(normal.x, normal.y, normal.z);
    }

    @Override
    public void collectMatrices(IEntity entity, MatrixStack stack, MatrixCache matrices, String prefix, float transition)
    {
        stack.push();
        this.applyTransforms(stack, true, transition);
        Matrix4f origin = new Matrix4f(stack.peek().getPositionMatrix());
        stack.pop();

        stack.push();
        this.applyTransforms(stack, false, transition);
        matrices.put(prefix, new Matrix4f(stack.peek().getPositionMatrix()), origin);

        float width = MathUtils.clamp(this.form.width.get(), 2, 4096);
        float height = MathUtils.clamp(this.form.height.get(), 2, 4096);
        float scale = this.form.scale.get();

        Matrix4f parent = new Matrix4f(stack.peek().getPositionMatrix());
        MatrixStack childStack = new MatrixStack();
        MatrixCache children = new MatrixCache();
        float scaleX = scale * (height > width ? width / height : 1F);
        float scaleY = scale * (width > height ? height / width : 1F);

        int i = 0;

        for (BodyPart part : this.form.parts.getAllTyped())
        {
            Form form = part.getForm();

            if (form != null)
            {
                childStack.push();
                MatrixStackUtils.applyTransform(childStack, part.transform.get());
                FormUtilsClient.getRenderer(form).collectMatrices(part.useTarget.get() ? entity : part.getEntity(), childStack, children, StringUtils.combinePaths(prefix, String.valueOf(i)), transition);
                childStack.pop();
            }

            i++;
        }

        stack.pop();

        for (Map.Entry<String, MatrixCacheEntry> entry : children.entrySet())
        {
            MatrixCacheEntry child = entry.getValue();

            matrices.put(entry.getKey(), this.projectOrigin(parent, child.matrix(), scaleX, scaleY), this.projectOrigin(parent, child.origin(), scaleX, scaleY));
        }
    }

    private Matrix4f projectOrigin(Matrix4f parent, Matrix4f child, float scaleX, float scaleY)
    {
        if (child == null)
        {
            return null;
        }

        /* Flatten positions only: gizmo orientation and rotation sampling need a full basis. */
        Matrix4f projected = new Matrix4f(child).setTranslation(child.m30() * scaleX, child.m31() * scaleY, 0F);

        return new Matrix4f(parent).mul(projected);
    }
}
