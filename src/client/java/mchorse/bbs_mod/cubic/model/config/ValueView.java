package mchorse.bbs_mod.cubic.model.config;

import mchorse.bbs_mod.cubic.model.View;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;

/**
 * An optional look-at configuration. A null value means head tracking
 * isn't configured, which serializes to nothing (see {@link ValueModelConfig}).
 */
public class ValueView extends BaseValueBasic<View>
{
    public ValueView(String id)
    {
        super(id, null);
    }

    /**
     * Silently unset the view. Owners whose serialized form omits
     * default-valued properties call this before re-reading data.
     */
    public void resetToDefault()
    {
        this.value = null;
    }

    @Override
    public BaseType toData()
    {
        return this.value == null ? new MapType() : this.value.toData();
    }

    @Override
    public void fromData(BaseType data)
    {
        if (!data.isMap())
        {
            return;
        }

        View view = new View();

        view.fromData(data.asMap());

        this.value = view;
    }
}