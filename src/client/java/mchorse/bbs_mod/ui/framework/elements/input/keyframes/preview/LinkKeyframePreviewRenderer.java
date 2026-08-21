package mchorse.bbs_mod.ui.framework.elements.input.keyframes.preview;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.tooltips.styles.TooltipStyle;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;

/**
 * Preview for texture link keyframes: the texture itself fitted into a 64x64
 * rectangle (smaller textures render at their own size, but no smaller than
 * 4x4), with its filename and resolution underneath, e.g. "hello.png (64x64)".
 */
public class LinkKeyframePreviewRenderer implements IKeyframePreviewRenderer<Link>
{
    public static final int MAX_SIZE = 64;
    public static final int MIN_SIZE = 4;

    private static final int GAP = 4;

    private Texture getTexture(Link value)
    {
        return BBSModClient.getTextures().getTexture(value);
    }

    private int getPreviewWidth(Texture texture)
    {
        return this.getPreviewSize(texture, texture.width);
    }

    private int getPreviewHeight(Texture texture)
    {
        return this.getPreviewSize(texture, texture.height);
    }

    /** Dimension scaled to fit the texture into the 64x64 box, clamped to at least 4px. */
    private int getPreviewSize(Texture texture, int size)
    {
        int biggest = Math.max(texture.width, texture.height);
        float scale = biggest == 0 ? 1F : Math.min(1F, MAX_SIZE / (float) biggest);

        return MathUtils.clamp(Math.round(size * scale), MIN_SIZE, MAX_SIZE);
    }

    private String getLabel(Link value, Texture texture)
    {
        return StringUtils.fileName(value.path) + " (" + texture.width + "x" + texture.height + ")";
    }

    @Override
    public int getWidth(UIContext context, Link value)
    {
        Texture texture = this.getTexture(value);

        return Math.max(this.getPreviewWidth(texture), context.batcher.getFont().getWidth(this.getLabel(value, texture)));
    }

    @Override
    public int getHeight(UIContext context, Link value)
    {
        return this.getPreviewHeight(this.getTexture(value)) + GAP + context.batcher.getFont().getHeight();
    }

    @Override
    public void render(UIContext context, Link value, int x, int y)
    {
        FontRenderer font = context.batcher.getFont();
        Texture texture = this.getTexture(value);
        String label = this.getLabel(value, texture);
        int w = this.getWidth(context, value);
        int previewW = this.getPreviewWidth(texture);
        int previewH = this.getPreviewHeight(texture);
        int previewX = x + (w - previewW) / 2;

        /* Dimmed checker behind the texture (like the texture picker's preview), so
         * transparency reads as such instead of blending into the card */
        context.batcher.iconArea(Icons.CHECKBOARD, Colors.setA(Colors.WHITE, 0.7F), previewX, y, previewW, previewH);
        context.batcher.fullTexturedBox(texture, previewX, y, previewW, previewH);
        context.batcher.text(label, x + (w - font.getWidth(label)) / 2, y + previewH + GAP, TooltipStyle.get().getTextColor());
    }
}
