package mchorse.bbs_mod.film;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.colors.Colors;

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

    public String getDisplayLabel()
    {
        String label = this.label.get();

        return label.isEmpty() ? String.valueOf(this.tick.get()) : label;
    }
}