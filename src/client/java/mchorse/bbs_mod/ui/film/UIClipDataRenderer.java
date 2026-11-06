package mchorse.bbs_mod.ui.film;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.misc.Filter;
import mchorse.bbs_mod.camera.clips.misc.Image;
import mchorse.bbs_mod.camera.clips.misc.Overlay;
import mchorse.bbs_mod.camera.clips.misc.Subtitle;
import mchorse.bbs_mod.camera.clips.misc.Video;
import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.fonts.IFont;
import mchorse.bbs_mod.fonts.SDFFont;
import mchorse.bbs_mod.fonts.VanillaFont;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.video.VideoPlayer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIClipDataRenderer
{
    private static Framebuffer getTextFramebuffer()
    {
        return BBSModClient.getFramebuffers().getFramebuffer(Link.bbs("camera_subtitles"), (f) ->
        {
            Texture texture = BBSModClient.getTextures().createTexture(Link.bbs("test"));

            texture.setFilter(TextureFilter.LINEAR);
            texture.setWrap(TextureWrap.CLAMP_TO_EDGE);

            f.deleteTextures();
            f.attach(texture);

            f.unbind();
        });
    }

    public static void renderFilters(CameraClipContext context, Consumer<List<Filter.Pass>> postProcessing)
    {
        List<Filter.Pass> passes = new ArrayList<>();

        for (Overlay overlay : Overlay.get(context))
        {
            if (overlay instanceof Filter filter)
            {
                passes.addAll(filter.passes);
            }
        }

        if (!passes.isEmpty())
        {
            postProcessing.accept(passes);
        }
    }

    public static void renderData(MatrixStack stack, Batcher2D batcher, CameraClipContext context, Consumer<List<Filter.Pass>> postProcessing)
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
        RenderSystem.blendFuncSeparate(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);

        net.minecraft.client.gl.Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
        float width = fb.textureWidth * Placement.HEIGHT / Math.max(1, fb.textureHeight);
        float height = Placement.HEIGHT;
        Matrix4f cache = new Matrix4f(RenderSystem.getProjectionMatrix());
        ShaderProgram program = null;
        GlUniform blur = null;
        GlUniform textureSize = null;
        Supplier<ShaderProgram> supplier = null;
        Framebuffer framebuffer = null;
        Texture subtitleTexture = null;
        List<Filter.Pass> passes = new ArrayList<>();

        for (Overlay overlay : overlays)
        {
            if (overlay instanceof Filter filter)
            {
                passes.addAll(filter.passes);

                continue;
            }

            flushFilters(batcher, passes, postProcessing);

            if (overlay instanceof Video video)
            {
                VideoPlayer player = video.video == null ? null : BBSModClient.getVideos().getPlayer(video, video.video);

                renderImage(stack, batcher, video, player == null ? null : player.getFrame(video.seconds), width, height);
            }
            else if (overlay instanceof Image image)
            {
                Texture texture = image.texture == null ? null : BBSModClient.getTextures().getTexture(image.texture);

                renderImage(stack, batcher, image, texture == BBSModClient.getTextures().getError() ? null : texture, width, height);
            }
            else if (overlay instanceof Subtitle subtitle)
            {
                if (program == null)
                {
                    program = BBSShaders.getSubtitlesProgram();
                    blur = program.getUniform("Blur");
                    textureSize = program.getUniform("TextureSize");
                    ShaderProgram current = program;
                    supplier = () -> current;
                    framebuffer = getTextFramebuffer();
                    subtitleTexture = framebuffer.getMainTexture();
                }

                renderSubtitle(stack, batcher, subtitle, fb, framebuffer, subtitleTexture, blur, textureSize, supplier, width, height);
            }
        }

        flushFilters(batcher, passes, postProcessing);

        RenderSystem.setProjectionMatrix(cache, VertexSorter.BY_Z);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        MatrixStackUtils.restoreMatrices();
    }

    private static void flushFilters(Batcher2D batcher, List<Filter.Pass> passes, Consumer<List<Filter.Pass>> postProcessing)
    {
        if (passes.isEmpty())
        {
            return;
        }

        batcher.flush();
        postProcessing.accept(passes);
        passes.clear();
    }

    private static void renderImage(MatrixStack stack, Batcher2D batcher, Image image, Texture texture, float width, float height)
    {
        image.box.unitWidth = 0F;

        if (texture == null || Colors.getA(image.color) <= 0F)
        {
            return;
        }

        RenderSystem.setProjectionMatrix(new Matrix4f().ortho(0, width, height, 0, -10000F, 10000F), VertexSorter.BY_Z);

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
        stack.push();
        stack.translate(pivotX, pivotY, 0F);
        stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rotation));
        batcher.texturedBox(texture, image.color, x - pivotX, y - pivotY, w, h, 0F, 0F, texture.width, texture.height, texture.width, texture.height);
        batcher.flush();
        stack.pop();
        texture.bind();
        texture.setFilter(filter);
    }

    private static void renderSubtitle(MatrixStack stack, Batcher2D batcher, Subtitle subtitle, net.minecraft.client.gl.Framebuffer fb, Framebuffer framebuffer, Texture texture, GlUniform blur, GlUniform textureSize, Supplier<ShaderProgram> supplier, float width, float height)
    {
        subtitle.box.unitWidth = 0F;

        float alpha = Colors.getA(subtitle.color);
        Placement placement = subtitle.placement;

        if (alpha <= 0F || placement.scaleX <= 0F || placement.scaleY <= 0F)
        {
            return;
        }

        SDFFont sdf = BBSModClient.getFonts().get(subtitle.font);
        IFont font = sdf == null ? new VanillaFont(Batcher2D.getDefaultTextRenderer()) : sdf.sized(subtitle.fontSize);
        float lineHeight = subtitle.lineHeight > 0 ? subtitle.lineHeight : font.getLineHeight();
        String label = StringUtils.processColoredText(subtitle.label);
        float w = 0;
        float h = 0;
        float x = width * placement.windowX + placement.offsetX;
        float y = height * placement.windowY + placement.offsetY;
        int subColor = subtitle.color;

        List<String> strings = subtitle.maxWidth <= 10 ? Arrays.asList(label) : font.wrap(label, subtitle.maxWidth);

        for (String string : strings)
        {
            w = Math.max(w, font.getWidth(string.trim()));
        }

        h = (strings.size() - 1) * lineHeight + font.getHeight();

        Texture imgTex = null;
        float gap = 6F;
        float imgW = 0F;
        float imgH = 0F;

        if (subtitle.image != null && BBSModClient.getTextures().has(subtitle.image))
        {
            imgTex = BBSModClient.getTextures().getTexture(subtitle.image);

            if (imgTex != BBSModClient.getTextures().getError())
            {
                imgH = lineHeight * subtitle.imageScale;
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
        /* Overlay units are 1080p frame pixels, so the buffer must be scaled to the real frame resolution */
        float pixels = fb.textureHeight / height;
        int fw = Math.max(1, (int) Math.ceil(overlayWidth * pixels));
        int fh = Math.max(1, (int) Math.ceil(overlayHeight * pixels));

        RenderSystem.setProjectionMatrix(new Matrix4f().ortho(0, contentW + 10, 0, contentH + 10, -100, 100), VertexSorter.BY_Z);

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

            float xx = textLeft + (textAreaW - font.getWidth(string)) / 2F;

            font.draw(batcher, string, xx, yy, Colors.setA(subColor, 1F), subtitle.textShadow);

            yy += lineHeight;
        }

        batcher.flush();

        fb.beginWrite(true);

        RenderSystem.setProjectionMatrix(new Matrix4f().ortho(0, width, height, 0, -10000F, 10000F), VertexSorter.BY_Z);

        subtitle.box.set(x - overlayWidth * placement.anchorX, y - overlayHeight * placement.anchorY, overlayWidth, overlayHeight, width, x, y, placement.rotation);

        stack.push();
        stack.translate(x, y, 0F);
        stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(placement.rotation));

        if (blur != null)
        {
            blur.set(subtitle.shadow * pixels, subtitle.shadowOpaque ? 1F : 0F);
        }

        if (textureSize != null)
        {
            textureSize.set((float) texture.width, (float) texture.height);
        }

        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);

        batcher.texturedBox(supplier, texture.id, Colors.setA(Colors.WHITE, alpha), -overlayWidth * placement.anchorX, -overlayHeight * placement.anchorY, overlayWidth, overlayHeight, 0, 0, texture.width, texture.height, texture.width, texture.height);

        stack.pop();
    }
}
