package mchorse.bbs_mod.fonts;

import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;

import java.util.List;

public class VanillaFont implements IFont
{
    public static final int LINE_HEIGHT = 12;

    private final FontRenderer font;

    public VanillaFont(FontRenderer font)
    {
        this.font = font;
    }

    @Override
    public float getWidth(String text)
    {
        return this.font.getWidth(text);
    }

    @Override
    public float getHeight()
    {
        return this.font.getHeight();
    }

    @Override
    public float getLineHeight()
    {
        return LINE_HEIGHT;
    }

    @Override
    public List<String> wrap(String text, float width)
    {
        return this.font.wrap(text, (int) width);
    }

    @Override
    public void draw(Batcher2D batcher, String text, float x, float y, int color, boolean shadow)
    {
        batcher.text(text, x, y, color, shadow);
    }
}
