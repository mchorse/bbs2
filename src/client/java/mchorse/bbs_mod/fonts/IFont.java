package mchorse.bbs_mod.fonts;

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

    /** Draws into the current BBS render context. */
    public void draw(String text, float x, float y, int color, boolean shadow);
}
