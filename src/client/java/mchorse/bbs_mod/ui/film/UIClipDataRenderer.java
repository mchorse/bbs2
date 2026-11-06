package mchorse.bbs_mod.ui.film;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.misc.Filter;
import mchorse.bbs_mod.camera.clips.misc.Image;
import mchorse.bbs_mod.camera.clips.misc.Overlay;
import mchorse.bbs_mod.camera.clips.misc.Subtitle;
import mchorse.bbs_mod.camera.clips.misc.Video;
import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.graphics.BBSRenderCommand;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.video.VideoPlayer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class UIClipDataRenderer
{
    public static List<Layer> extract(CameraClipContext context, int pixelWidth, int pixelHeight, GpuFormat format, boolean overlays)
    {
        List<Layer> layers = new ArrayList<>();
        List<Filter.Pass> passes = new ArrayList<>();

        if (!overlays)
        {
            for (Overlay overlay : Overlay.get(context))
            {
                if (overlay instanceof Filter filter)
                {
                    passes.addAll(filter.passes);
                }
            }

            flushFilters(layers, passes, List.of(), 0);

            return layers;
        }

        float width = pixelWidth * Placement.HEIGHT / Math.max(1, pixelHeight);
        float height = Placement.HEIGHT;
        int start = 0;

        try (BBSRenderContext render = new BBSRenderContext(projection(0F, width, height, 0F), new Matrix4f(), format, false))
        {
            render.setCull(false);

            for (Overlay overlay : Overlay.get(context))
            {
                if (overlay instanceof Filter filter)
                {
                    passes.addAll(filter.passes);

                    continue;
                }

                start = flushFilters(layers, passes, render.snapshot(), start);

                if (overlay instanceof Video video)
                {
                    VideoPlayer player = video.video == null ? null : BBSModClient.getVideos().getPlayer(video, video.video);

                    renderImage(video, player == null ? null : player.getFrame(video.seconds), width, height);
                }
                else if (overlay instanceof Image image)
                {
                    Texture texture = image.texture == null ? null : BBSModClient.getTextures().getTexture(image.texture);

                    renderImage(image, texture == BBSModClient.getTextures().getError() ? null : texture, width, height);
                }
                else if (overlay instanceof Subtitle subtitle)
                {
                    renderSubtitle(subtitle, width, height);
                }
            }

            List<BBSRenderCommand> commands = render.snapshot();

            start = flushFilters(layers, passes, commands, start);

            if (commands.size() > start)
            {
                layers.add(new Layer(List.of(), List.copyOf(commands.subList(start, commands.size()))));
            }
        }

        return layers;
    }

    /**
     * Ends the run of overlay commands that come before the gathered filter passes, so the passes
     * change those overlays and the world, but not the overlays on upper layers
     */
    private static int flushFilters(List<Layer> layers, List<Filter.Pass> passes, List<BBSRenderCommand> commands, int start)
    {
        if (passes.isEmpty())
        {
            return start;
        }

        if (commands.size() > start)
        {
            layers.add(new Layer(List.of(), List.copyOf(commands.subList(start, commands.size()))));
        }

        layers.add(new Layer(List.copyOf(passes), List.of()));
        passes.clear();

        return commands.size();
    }

    private static Matrix4f projection(float left, float right, float bottom, float top)
    {
        return new Matrix4f().setOrtho(left, right, bottom, top, 1000F, -1000F, RenderSystem.getDevice().getDeviceInfo().isZZeroToOne());
    }

    private static void quad(BufferBuilder builder, Matrix4f matrix, float x, float y, float width, float height, int color)
    {
        builder.addVertex(matrix, x, y + height, 0F).setUv(0F, 1F).setColor(color);
        builder.addVertex(matrix, x + width, y + height, 0F).setUv(1F, 1F).setColor(color);
        builder.addVertex(matrix, x + width, y, 0F).setUv(1F, 0F).setColor(color);
        builder.addVertex(matrix, x, y, 0F).setUv(0F, 0F).setColor(color);
    }

    private static void image(Texture texture, Matrix4f matrix, float x, float y, float width, float height, int color, FilterMode filter)
    {
        BBSRenderContext render = BBSRenderContext.current();
        BufferBuilder builder = render.begin(PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

        render.setTexture("Sampler0", new TextureViewAndSampler(texture.getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(filter)));
        quad(builder, matrix, x, y, width, height, color);
        render.draw(builder, BBSShaders.getTexture());
    }

    private static void renderImage(Image image, Texture texture, float width, float height)
    {
        image.box.unitWidth = 0F;

        if (texture == null || Colors.getA(image.color) <= 0F)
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
        image(texture, new Matrix4f().translation(pivotX, pivotY, 0F).rotateZ((float) Math.toRadians(rotation)), x - pivotX, y - pivotY, w, h, image.color, image.smooth ? FilterMode.LINEAR : FilterMode.NEAREST);
    }

    private static void renderSubtitle(Subtitle subtitle, float width, float height)
    {
        subtitle.box.unitWidth = 0F;

        float alpha = Colors.getA(subtitle.color);
        Placement placement = subtitle.placement;

        if (alpha <= 0F || placement.scaleX <= 0F || placement.scaleY <= 0F)
        {
            return;
        }

        FontRenderer font = Batcher2D.getDefaultTextRenderer();
        String label = StringUtils.processColoredText(subtitle.label);
        List<String> strings = subtitle.maxWidth <= 10 ? Arrays.asList(label) : font.wrap(label, subtitle.maxWidth);
        int w = 0;

        for (String string : strings)
        {
            w = Math.max(w, font.getWidth(string.trim()));
        }

        int h = (strings.size() - 1) * subtitle.lineHeight + font.getHeight();
        Texture icon = null;
        float gap = 6F;
        float imageWidth = 0F;
        float imageHeight = 0F;

        if (subtitle.image != null && BBSModClient.getTextures().has(subtitle.image))
        {
            Texture candidate = BBSModClient.getTextures().getTexture(subtitle.image);

            if (candidate != BBSModClient.getTextures().getError() && candidate.height > 0)
            {
                icon = candidate;
                imageHeight = Math.max(0F, (subtitle.lineHeight > 0 ? subtitle.lineHeight : font.getHeight()) * subtitle.imageScale);
                imageWidth = icon.width * imageHeight / icon.height;
            }
        }

        float contentWidth = w + (imageHeight > 0F ? gap + imageWidth : 0F);
        float contentHeight = Math.max(h, imageHeight);
        float overlayWidth = (contentWidth + 10F) * placement.scaleX;
        float overlayHeight = (contentHeight + 10F) * placement.scaleY;
        int textureWidth = Math.max(1, (int) Math.ceil(overlayWidth));
        int textureHeight = Math.max(1, (int) Math.ceil(overlayHeight));
        List<BBSRenderCommand> children;

        /* Render bottom-up so the composite's top edge samples texture v=0. */
        try (BBSRenderContext render = new BBSRenderContext(projection(0F, contentWidth + 10F, 0F, contentHeight + 10F), new Matrix4f(), GpuFormat.RGBA8_UNORM, false))
        {
            render.setCull(false);

            float yy = 5F + (contentHeight - h) / 2F;

            if (Colors.getA(subtitle.backgroundColor) > 0F)
            {
                float offset = subtitle.backgroundOffset;
                BufferBuilder builder = render.begin(PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_COLOR);

                quad(builder, new Matrix4f(), 5F - offset, yy - offset, contentWidth + offset * 2F - 1F, h + offset * 2F, Colors.mulA(subtitle.backgroundColor, alpha));
                render.draw(builder, BBSShaders.getColor());
            }

            if (icon != null && imageHeight > 0F)
            {
                image(icon, new Matrix4f(), subtitle.imageRight ? 5F + contentWidth - imageWidth : 5F, 5F + (contentHeight - imageHeight) / 2F, imageWidth, imageHeight, Colors.WHITE, FilterMode.NEAREST);
            }

            float textLeft = 5F + (imageHeight > 0F && !subtitle.imageRight ? imageWidth + gap : 0F);
            List<TextLine> lines = new ArrayList<>();

            for (String string : strings)
            {
                String text = string.trim();

                lines.add(new TextLine(Component.literal(text).getVisualOrderText(), (int) (textLeft + (w - font.getWidth(text)) / 2F), (int) yy));
                yy += subtitle.lineHeight;
            }

            int textColor = Colors.setA(subtitle.color, 1F);
            boolean shadow = subtitle.textShadow;

            render.captureNative(new PoseStack(), (PoseStack pose, SubmitNodeCollector collector) ->
            {
                for (int i = 0; i < lines.size(); i++)
                {
                    TextLine line = lines.get(i);

                    collector.order(i).submitText(pose, line.x(), line.y(), line.text(), shadow, Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT, textColor, 0, 0);
                }
            }, Color.white(), -1);
            children = render.snapshot();
        }

        float x = width * placement.windowX + placement.offsetX;
        float y = height * placement.windowY + placement.offsetY;
        BBSShader shader = BBSShaders.getSubtitlesProgram();

        subtitle.box.set(x - overlayWidth * placement.anchorX, y - overlayHeight * placement.anchorY, overlayWidth, overlayHeight, width, x, y, placement.rotation);
        shader.getUniform("Blur").set(subtitle.shadow, subtitle.shadowOpaque ? 1F : 0F);
        shader.getUniform("TextureSize").set((float) textureWidth, (float) textureHeight);

        try (ByteBufferBuilder memory = new ByteBufferBuilder(128))
        {
            BufferBuilder builder = new BufferBuilder(memory, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            Matrix4f matrix = new Matrix4f().translation(x, y, 0F).rotateZ((float) Math.toRadians(placement.rotation));

            quad(builder, matrix, -overlayWidth * placement.anchorX, -overlayHeight * placement.anchorY, overlayWidth, overlayHeight, Colors.setA(Colors.WHITE, alpha));

            try (MeshData mesh = builder.buildOrThrow())
            {
                BBSRenderContext.current().captureFramebuffer(BBSModClient.getFramebuffers().getFormFramebuffers(), textureWidth, textureHeight, children, mesh, shader);
            }
        }
    }

    private record TextLine(FormattedCharSequence text, int x, int y)
    {}

    public record Layer(List<Filter.Pass> passes, List<BBSRenderCommand> commands)
    {}
}
