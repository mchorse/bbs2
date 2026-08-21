package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;

public class StructureForm extends Form
{
    public static final Link DEFAULT_BIOME = new Link("minecraft", "ocean");

    public final ValueString structure = new ValueString("structure", "");
    public final ValueLink biome = new ValueLink("biome", DEFAULT_BIOME);
    public final ValueFloat centerX = new ValueFloat("center_x", 0F);
    public final ValueFloat centerY = new ValueFloat("center_y", 0F);
    public final ValueFloat centerZ = new ValueFloat("center_z", 0F);

    public StructureForm()
    {
        this.add(this.structure);
        this.add(this.biome);
        this.add(this.centerX);
        this.add(this.centerY);
        this.add(this.centerZ);

        this.centerX.invisible();
        this.centerY.invisible();
        this.centerZ.invisible();
    }

    public Link getBiome()
    {
        Link biome = this.biome.get();

        return biome == null ? DEFAULT_BIOME : biome;
    }

    @Override
    protected String getDefaultDisplayName()
    {
        String s = this.structure.get();

        if (s == null || s.isEmpty())
        {
            return this.getBiome().toString();
        }

        return s + " (" + this.getBiome().toString() + ")";
    }
}
