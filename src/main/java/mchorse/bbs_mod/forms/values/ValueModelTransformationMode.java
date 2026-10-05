package mchorse.bbs_mod.forms.values;

import java.util.Locale;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.StringType;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;

public class ValueModelTransformationMode extends BaseValueBasic<TransformType>
{
    public ValueModelTransformationMode(String id, TransformType value)
    {
        super(id, value);
    }

    @Override
    public BaseType toData()
    {
        return new StringType((this.value == null ? TransformType.NONE : this.value).name().toLowerCase(Locale.ROOT));
    }

    @Override
    public void fromData(BaseType data)
    {
        String string = data.isString() ? data.asString() : "";

        this.set(TransformType.NONE);

        for (TransformType value : TransformType.values())
        {
            if (value.name().toLowerCase(Locale.ROOT).equals(string))
            {
                this.set(value);

                break;
            }
        }
    }
}
