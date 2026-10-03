package mchorse.bbs_mod.forms.renderers.mob;

import com.mojang.blaze3d.vertex.VertexConsumer;
import mchorse.bbs_mod.graphics.DelegatingVertexConsumer;

public class MobPickerVertexConsumer extends DelegatingVertexConsumer
{
    public MobPickerVertexConsumer(VertexConsumer consumer)
    {
        super(consumer);
    }

    @Override
    public VertexConsumer setUv2(int u, int v)
    {
        MobRenderContext context = MobRenderContext.current();

        return context != null && context.isPicking() ? super.setUv2(context.partLight(), 0) : super.setUv2(u, v);
    }
}
