package mchorse.bbs_mod.fonts;

import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;

import java.util.List;

/**
 * Text measured and drawn at one size, in layout units.
 */
public interface IFont
{
    public float getWidth(String text);

    /** Height of one line box, from the top of the line to the bottom of the descenders. */
    public float getHeight();

    /** Distance between the tops of two lines. */
    public float getLineHeight();

    public List<String> wrap(String text, float width);

    public void draw(Batcher2D batcher, String text, float x, float y, int color, boolean shadow);
}
