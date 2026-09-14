package mchorse.bbs_mod.film.filters;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.data.types.StringType;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;

public class ColorFilter extends ValueGroup
{
    public final ValueString type = new ValueString("type", "");
    public final ValueBoolean enabled = new ValueBoolean("enabled", true);
    public final ValueFloat strength = new ValueFloat("strength", 1F);
    public final ValueGroup settings = new ValueGroup("settings");

    private BaseType unknownSettings;

    public ColorFilter(String id, ColorFilterType type)
    {
        super(id);

        this.type.invisible();
        this.add(this.type);
        this.add(this.enabled);
        this.add(this.strength);
        this.add(this.settings);
        this.setup(type == null ? "" : type.id);
    }

    public ColorFilterType getType()
    {
        return ColorFilterType.fromId(this.type.get());
    }

    private void setup(String id)
    {
        this.type.fromData(new StringType(id));
        this.settings.removeAll();
        this.unknownSettings = null;

        ColorFilterType type = this.getType();

        if (type != null)
        {
            for (ColorFilterType.Parameter parameter : type.parameters)
            {
                this.settings.add(new ValueFloat(parameter.id(), parameter.neutral()));
            }
        }
    }

    public float getParameter(int index)
    {
        ColorFilterType type = this.getType();

        if (type == null || index >= type.parameters.size())
        {
            return 0F;
        }

        ColorFilterType.Parameter parameter = type.parameters.get(index);
        float value = ((ValueFloat) this.settings.get(parameter.id())).get();

        return Float.isFinite(value) ? value : parameter.neutral();
    }

    public float getStrength()
    {
        float strength = this.strength.get();

        return Float.isFinite(strength) ? strength : 0F;
    }

    public boolean isActive()
    {
        ColorFilterType type = this.getType();

        if (!this.enabled.get() || this.getStrength() == 0F || type == null)
        {
            return false;
        }

        for (int i = 0; i < type.parameters.size(); i++)
        {
            if (this.getParameter(i) != type.parameters.get(i).neutral())
            {
                return true;
            }
        }

        return false;
    }

    @Override
    public void copy(BaseValueGroup group)
    {
        this.fromData(group.toData());
    }

    @Override
    public BaseType toData()
    {
        MapType data = (MapType) super.toData();

        if (this.unknownSettings != null)
        {
            data.put("settings", this.unknownSettings.copy());
        }

        return data;
    }

    @Override
    public void fromData(BaseType data)
    {
        if (!BaseType.isMap(data))
        {
            return;
        }

        String type = data.asMap().getString("type");

        if (!this.type.get().equals(type))
        {
            this.setup(type);
        }

        super.fromData(data);

        if (this.getType() == null && data.asMap().has("settings"))
        {
            this.unknownSettings = data.asMap().get("settings").copy();
        }
    }
}
