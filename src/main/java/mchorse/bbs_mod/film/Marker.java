package mchorse.bbs_mod.film;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.colors.Colors;

/**
 * A timeline marker: a colored annotation pinned to an exact tick of the film's
 * timeline. Markers carry no playback behavior — they are editor-side landmarks
 * rendered across the film editor's timeline views (clips editors and dope sheet).
 */
public class Marker extends ValueGroup
{
    public static final int DEFAULT_COLOR = Colors.ORANGE;

    public final ValueInt tick = new ValueInt("tick", 0, 0, Integer.MAX_VALUE);
    public final ValueInt color = new ValueInt("color", DEFAULT_COLOR).color();
    public final ValueString label = new ValueString("label", "");

    public Marker(String id)
    {
        super(id);

        this.add(this.tick);
        this.add(this.color);
        this.add(this.label);
    }

    /**
     * The label rendered on the timeline: the custom label, or the marker's
     * tick number when no label was set.
     */
    public String getDisplayLabel()
    {
        String label = this.label.get();

        return label.isEmpty() ? String.valueOf(this.tick.get()) : label;
    }
}