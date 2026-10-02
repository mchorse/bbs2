package mchorse.bbs_mod.forms.renderers.utils;

import com.mojang.blaze3d.vertex.VertexConsumer;
import mchorse.bbs_mod.graphics.DelegatingVertexConsumer;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;

public class RecolorVertexConsumer extends DelegatingVertexConsumer
{
    protected final Color color;

    public RecolorVertexConsumer(VertexConsumer consumer, Color color)
    {
        super(consumer);

        this.color = color;
    }

    @Override
    public VertexConsumer setColor(int red, int green, int blue, int alpha)
    {
        red = MathUtils.clamp((int) (this.color.r * red), 0, 255);
        green = MathUtils.clamp((int) (this.color.g * green), 0, 255);
        blue = MathUtils.clamp((int) (this.color.b * blue), 0, 255);
        alpha = MathUtils.clamp((int) (this.color.a * alpha), 0, 255);

        this.consumer.setColor(red, green, blue, alpha);

        return this;
    }
}
