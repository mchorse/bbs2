package mchorse.bbs_mod.ui.framework.elements.utils;

import mchorse.bbs_mod.utils.colors.Colors;

/**
 * The keyframe state an animatable field reflects by tinting itself, instead of the old
 * corner marker. A field is handed a live supplier of this (the state tracks the playhead)
 * and washes its own surface accordingly &mdash; bindings produce it (see
 * {@code IBinding.accent} and {@code UIFieldBinding.accentAt}) and
 * {@link mchorse.bbs_mod.ui.framework.elements.UIElement#accent} is the seam.
 *
 * <ul>
 *     <li>{@link #NONE} &mdash; static property, no tint.</li>
 *     <li>{@link #KEYFRAMABLE} &mdash; animated (has a track) but the playhead sits between
 *         keyframes: the blue wash.</li>
 *     <li>{@link #KEYFRAME} &mdash; a keyframe sits exactly at the playhead, so an edit lands
 *         in it: the yellow wash.</li>
 * </ul>
 */
public enum KeyframeAccent
{
    NONE(0),
    KEYFRAMABLE(Colors.ACTIVE),
    KEYFRAME(Colors.YELLOW);

    /** How far a field's input surface is blended toward the accent color for the fill wash. */
    private static final float WASH = 0.175F;
    /** Alpha of the flat accent fill used where there's no washable surface (toggles, icons). */
    private static final float OVERLAY_ALPHA = 0.2F;

    /** The accent hue (RGB, no alpha); 0 for {@link #NONE}. */
    private final int rgb;

    KeyframeAccent(int rgb)
    {
        this.rgb = rgb;
    }

    public boolean isActive()
    {
        return this != NONE;
    }

    /**
     * Blend an opaque input surface toward this accent's hue, keeping the surface's alpha.
     * {@link #NONE} returns the surface untouched, so callers can wash unconditionally.
     */
    public int wash(int surface)
    {
        return this == NONE ? surface : Colors.lerpRGB(surface, this.rgb, WASH);
    }

    /** A flat, translucent accent fill for elements without a washable surface (toggles, icons). */
    public int overlay()
    {
        return this == NONE ? 0 : Colors.setA(this.rgb, OVERLAY_ALPHA);
    }

    /** An opaque accent color for an outline, for fields whose fill can't be washed (color swatches). */
    public int border()
    {
        return this == NONE ? 0 : Colors.setA(this.rgb, 0.5F);
    }
}
