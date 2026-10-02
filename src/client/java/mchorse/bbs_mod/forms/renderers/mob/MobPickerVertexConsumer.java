package mchorse.bbs_mod.forms.renderers.mob;

import com.mojang.blaze3d.vertex.VertexConsumer;
import mchorse.bbs_mod.graphics.DelegatingVertexConsumer;

public class MobPickerVertexConsumer extends DelegatingVertexConsumer
{
    public MobPickerVertexConsumer(VertexConsumer consumer)
    {
        super(consumer);
    }
}
