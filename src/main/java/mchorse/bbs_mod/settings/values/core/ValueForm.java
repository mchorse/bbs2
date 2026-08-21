package mchorse.bbs_mod.settings.values.core;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;

public class ValueForm extends BaseValueBasic<Form>
{
    public ValueForm(String id)
    {
        super(id, null);
    }

    @Override
    public void set(Form value, int flag)
    {
        super.set(value, flag);

        this.adopt();
    }

    /**
     * Parent the held form into the value tree, so notifications from edits
     * inside the form (e.g. its embedded keyframe tracks) bubble up to the
     * owning replay/film, and paths through this value resolve.
     */
    private void adopt()
    {
        if (this.value != null)
        {
            this.value.setParent(this);
        }
    }

    @Override
    public BaseValue getChild(String id)
    {
        return this.value == null ? null : this.value.getChild(id);
    }

    @Override
    public BaseType toData()
    {
        return this.value == null ? null : FormUtils.toData(this.value);
    }

    @Override
    public void fromData(BaseType data)
    {
        if (data != null && data.isMap())
        {
            this.value = FormUtils.fromData(data.asMap());
        }
        else
        {
            this.value = null;
        }

        this.adopt();
    }
}
