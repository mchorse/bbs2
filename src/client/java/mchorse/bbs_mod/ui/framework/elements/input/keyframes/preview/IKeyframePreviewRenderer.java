package mchorse.bbs_mod.ui.framework.elements.input.keyframes.preview;

import mchorse.bbs_mod.ui.framework.UIContext;

/**
 * Renders a keyframe value's preview inside the hover tooltip card (see
 * {@link KeyframePreviewRenderers}). A renderer reports the size of its
 * content, and the card's background and placement are handled for it.
 */
public interface IKeyframePreviewRenderer <T>
{
    public int getWidth(UIContext context, T value);

    public int getHeight(UIContext context, T value);

    public void render(UIContext context, T value, int x, int y);
}
