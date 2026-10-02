package mchorse.bbs_mod.ui.film;

import com.mojang.renderpearl.backend.opengl.GlStateManager;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.misc.Image;
import mchorse.bbs_mod.camera.clips.misc.Overlay;
import mchorse.bbs_mod.camera.clips.misc.Subtitle;
import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

public class UIClipDataRenderer
{
    private static Framebuffer getTextFramebuffer()
    {
        return BBSModClient.getFramebuffers().getFramebuffer(Link.bbs("camera_subtitles"), (f) ->
        {
            Texture texture = BBSModClient.getTextures().createTexture(Link.bbs("test"));

            texture.setFilter(TextureFilter.NEAREST);
            texture.setWrap(TextureWrap.CLAMP_TO_EDGE);

            f.deleteTextures();
            f.attach(texture);

            f.unbind();
        });
    }

    public static void renderData(PoseStack stack, Batcher2D batcher, CameraClipContext context)
    {
        List<Overlay> overlays = Overlay.get(context);

        if (overlays.isEmpty())
        {
            return;
        }

        MatrixStackUtils.cacheMatrices();

        RenderStates.depthAlways();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);

        com.mojang.blaze3d.pipeline.RenderTarget fb = Minecraft.getInstance().getMainRenderTarget();
        float width = fb.width * Placement.HEIGHT / Math.max(1, fb.height);
        float height = Placement.HEIGHT;
        Matrix4f cache = new Matrix4f(RenderSystem.getProjectionMatrix());
        ShaderInstance program = null;
        Uniform blur = null;
        Uniform textureSize = null;
        Supplier<ShaderInstance> supplier = null;
        Framebuffer framebuffer = null;
        Texture subtitleTexture = null;
        FontRenderer font = null;

        for (Overlay overlay : overlays)
        {
            if (overlay instanceof Image image)
            {
                renderImage(stack, batcher, image, width, height);
            }
            else if (overlay instanceof Subtitle subtitle)
            {
                if (program == null)
                {
                    program = BBSShaders.getSubtitlesProgram();
                    blur = program.getUniform("Blur");
                    textureSize = program.getUniform("TextureSize");
                    ShaderInstance current = program;
                    supplier = () -> current;
                    framebuffer = getTextFramebuffer();
                    subtitleTexture = framebuffer.getMainTexture();
                    font = Batcher2D.getDefaultTextRenderer();
                }

                renderSubtitle(stack, batcher, subtitle, fb, framebuffer, subtitleTexture, font, blur, textureSize, supplier, width, height);
            }
        }

        RenderSystem.setProjectionMatrix(cache, VertexSorting.ORTHOGRAPHIC_Z);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        MatrixStackUtils.restoreMatrices();
    }

    private static void renderImage(PoseStack stack, Batcher2D batcher, Image image, float width, float height)
    {
        image.box.unitWidth = 0F;

        if (image.texture == null || Colors.getA(image.color) <= 0F)
        {
            return;
        }

        RenderSystem.setProjectionMatrix(new Matrix4f().ortho(0, width, height, 0, -10000F, 10000F), VertexSorting.ORTHOGRAPHIC_Z);

        Texture texture = BBSModClient.getTextures().getTexture(image.texture);

        if (texture == BBSModClient.getTextures().getError())
        {
            return;
        }

        Placement placement = image.placement;
        float w = image.fullscreen ? width : texture.width * placement.scaleX;
        float h = image.fullscreen ? height : texture.height * placement.scaleY;
        float x = image.fullscreen ? 0F : width * placement.windowX + placement.offsetX - w * placement.anchorX;
        float y = image.fullscreen ? 0F : height * placement.windowY + placement.offsetY - h * placement.anchorY;

        if (w <= 0F || h <= 0F)
        {
            return;
        }

        float pivotX = image.fullscreen ? width / 2F : width * placement.windowX + placement.offsetX;
        float pivotY = image.fullscreen ? height / 2F : height * placement.windowY + placement.offsetY;
        float rotation = image.fullscreen ? 0F : placement.rotation;

        image.box.set(x, y, w, h, width, pivotX, pivotY, rotation);

        TextureFilter filter = texture.getFilter();

        batcher.flush();
        texture.bind();
        texture.setFilter(image.smooth ? TextureFilter.LINEAR : TextureFilter.NEAREST);
        stack.pushPose();
        stack.translate(pivotX, pivotY, 0F);
        stack.rotate(Axis.ZP.rotationDegrees(rotation));
        batcher.texturedBox(texture, image.color, x - pivotX, y - pivotY, w, h, 0F, 0F, texture.width, texture.height, texture.width, texture.height);
        batcher.flush();
        stack.popPose();
        texture.bind();
        texture.setFilter(filter);
    }

    private static void renderSubtitle(PoseStack stack, Batcher2D batcher, Subtitle subtitle, com.mojang.blaze3d.pipeline.RenderTarget fb, Framebuffer framebuffer, Texture texture, FontRenderer font, Uniform blur, Uniform textureSize, Supplier<ShaderInstance> supplier, float width, float height)
    {
        subtitle.box.unitWidth = 0F;

        float alpha = Colors.getA(subtitle.color);
        Placement placement = subtitle.placement;

        if (alpha <= 0F || placement.scaleX <= 0F || placement.scaleY <= 0F)
        {
            return;
        }

        String label = StringUtils.processColoredText(subtitle.label);
        int w = 0;
        int h = 0;
        float x = width * placement.windowX + placement.offsetX;
        float y = height * placement.windowY + placement.offsetY;
        int subColor = subtitle.color;

        List<String> strings = subtitle.maxWidth <= 10 ? Arrays.asList(label) : font.wrap(label, subtitle.maxWidth);

        for (String string : strings)
        {
            w = Math.max(w, font.getWidth(string.trim()));
        }

        h = (strings.size() - 1) * subtitle.lineHeight + font.getHeight();

        Texture imgTex = null;
        float gap = 6F;
        float imgW = 0F;
        float imgH = 0F;

        if (subtitle.image != null && BBSModClient.getTextures().has(subtitle.image))
        {
            imgTex = BBSModClient.getTextures().getTexture(subtitle.image);

            if (imgTex != BBSModClient.getTextures().getError())
            {
                int base = subtitle.lineHeight > 0 ? subtitle.lineHeight : font.getHeight();
                imgH = base * subtitle.imageScale;
                if (imgH <= 0) imgH = 0;
                if (imgTex.height > 0)
                {
                    imgW = imgTex.width * (imgH / imgTex.height);
                }
            }
        }

        float contentW = w + (imgTex != null && imgH > 0 ? (gap + imgW) : 0);
        float contentH = Math.max(h, imgH);

        float overlayWidth = (contentW + 10) * placement.scaleX;
        float overlayHeight = (contentH + 10) * placement.scaleY;
        int fw = Math.max(1, (int) Math.ceil(overlayWidth));
        int fh = Math.max(1, (int) Math.ceil(overlayHeight));

        RenderSystem.setProjectionMatrix(new Matrix4f().ortho(0, contentW + 10, 0, contentH + 10, -100, 100), VertexSorting.ORTHOGRAPHIC_Z);

        framebuffer.resize(fw, fh);
        RenderSystem.clearColor(0F, 0F, 0F, 0F);
        framebuffer.applyClear();

        float baseX = 5F;
        float baseY = 5F;
        float textLeft = baseX + ((imgTex != null && imgH > 0 && !subtitle.imageRight) ? (imgW + gap) : 0F);
        float textAreaW = w;
        float yy = baseY + (contentH - h) / 2F;

        if (Colors.getA(subtitle.backgroundColor) > 0)
        {
            float o = subtitle.backgroundOffset;
            float bgX1 = baseX - o;
            float bgY1 = yy - o;
            float bgX2 = baseX + contentW + o - 1F;
            float bgY2 = yy + h + o;

            batcher.box(bgX1, bgY1, bgX2, bgY2, Colors.mulA(subtitle.backgroundColor, alpha));
        }

        if (imgTex != null && imgH > 0)
        {
            float imgX = subtitle.imageRight ? baseX + contentW - imgW : baseX;
            float imgY = baseY + (contentH - imgH) / 2F;

            batcher.texturedBox(imgTex, Colors.setA(Colors.WHITE, 1F), imgX, imgY, imgW, imgH, 0, 0, imgTex.width, imgTex.height, imgTex.width, imgTex.height);
        }

        for (String string : strings)
        {
            string = string.trim();

            int xx = (int) (textLeft + (textAreaW - font.getWidth(string)) / 2F);
            batcher.text(string, xx, (int) yy, Colors.setA(subColor, 1F), subtitle.textShadow);

            yy += subtitle.lineHeight;
        }

        fb.bindWrite(true);

        RenderSystem.setProjectionMatrix(new Matrix4f().ortho(0, width, height, 0, -10000F, 10000F), VertexSorting.ORTHOGRAPHIC_Z);

        subtitle.box.set(x - overlayWidth * placement.anchorX, y - overlayHeight * placement.anchorY, overlayWidth, overlayHeight, width, x, y, placement.rotation);

        stack.pushPose();
        stack.translate(x, y, 0F);
        stack.rotate(Axis.ZP.rotationDegrees(placement.rotation));

        if (blur != null)
        {
            blur.set(subtitle.shadow, subtitle.shadowOpaque ? 1F : 0F);
        }

        if (textureSize != null)
        {
            textureSize.set((float) texture.width, (float) texture.height);
        }

        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);

        batcher.texturedBox(supplier, texture.id, Colors.setA(Colors.WHITE, alpha), -overlayWidth * placement.anchorX, -overlayHeight * placement.anchorY, overlayWidth, overlayHeight, 0, 0, texture.width, texture.height, texture.width, texture.height);

        stack.popPose();
    }
}
