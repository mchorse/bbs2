package mchorse.bbs_mod.events.register;

import mchorse.bbs_mod.ui.film.UIFilmPreview;

/**
 * Posted when a film editor's preview is created, so overlays and icons can be added
 * to it (its {@code icons} bar, or elements drawn over its viewport).
 */
public class RegisterFilmPreviewOverlaysEvent
{
    public final UIFilmPreview preview;

    public RegisterFilmPreviewOverlaysEvent(UIFilmPreview preview)
    {
        this.preview = preview;
    }
}
