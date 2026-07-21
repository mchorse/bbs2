package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.Marker;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;

/**
 * Little editing panel for one timeline marker (popped by Alt + G in the film
 * editor): the marker's tick, its color, and a delete button under the close X.
 * Every edit goes through value notifications, so tick/color changes and the
 * deletion all land in the film editor's undo history.
 */
public class UIMarkerOverlayPanel extends UIOverlayPanel
{
    public UITextbox label;
    public UITrackpad tick;
    public UIColor color;
    public UIIcon remove;

    private Marker marker;

    public UIMarkerOverlayPanel(Marker marker)
    {
        super(UIKeys.FILM_MARKER_TITLE);

        this.marker = marker;

        this.label = new UITextbox(80, (s) -> BaseValue.edit(this.marker.label, (label) -> label.set(s)));
        this.label.setText(this.marker.label.get());
        this.tick = new UITrackpad((v) -> BaseValue.edit(this.marker.tick, (tick) -> tick.set(v.intValue())));
        this.tick.limit(this.marker.tick).setValue(this.marker.tick.get());
        this.color = new UIColor((c) -> BaseValue.edit(this.marker.color, (color) -> color.set(c)));
        this.color.setColor(this.marker.color.get());
        this.remove = new UIIcon(Icons.TRASH, (b) -> this.removeMarker());
        this.remove.tooltip(UIKeys.FILM_MARKER_REMOVE);

        /* Right below the built-in close X in the icon column */
        this.icons.add(this.remove);

        this.content.column(UIConstants.MARGIN).vertical().stretch().padding(UIConstants.SCROLL_PADDING);
        this.content.add(UI.label(UIKeys.FILM_MARKER_LABEL), this.label);
        this.content.add(UI.label(UIKeys.FILM_MARKER_TICK).marginTop(UIConstants.SECTION_GAP), this.tick);
        this.content.add(UI.label(UIKeys.FILM_MARKER_COLOR).marginTop(UIConstants.SECTION_GAP), this.color);
    }

    /**
     * Whether this panel's marker is still part of its film — a structural
     * undo/redo rebuilds the markers list with fresh instances, orphaning the
     * one held here (compared by identity: a recreated equal marker is still a
     * different instance).
     */
    public boolean isMarkerAttached()
    {
        Film film = Film.getFilm(this.marker);

        if (film == null)
        {
            return false;
        }

        for (Marker marker : film.markers.getList())
        {
            if (marker == this.marker)
            {
                return true;
            }
        }

        return false;
    }

    private void removeMarker()
    {
        Film film = Film.getFilm(this.marker);

        if (film != null)
        {
            film.markers.remove(this.marker);
        }

        this.close();
    }

    @Override
    public void applyDefaultSize()
    {
        this.w(200).h(164);
    }

    @Override
    public void render(UIContext context)
    {
        /* Follow outside changes (undo/redo of label, tick or color edits) while idle */
        if (!this.label.textbox.isFocused())
        {
            this.label.setText(this.marker.label.get());
        }

        if (!this.tick.isDragging() && !this.tick.textbox.isFocused())
        {
            this.tick.setValue(this.marker.tick.get());
        }

        if (!this.color.picker.hasParent())
        {
            this.color.setColor(this.marker.color.get());
        }

        super.render(context);
    }
}