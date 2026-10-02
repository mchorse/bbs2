package mchorse.bbs_mod.forms.renderers.mob;

import com.mojang.blaze3d.vertex.VertexConsumer;

public class MobPickerVertexConsumer implements VertexConsumer
{
    private final VertexConsumer consumer;

    public MobPickerVertexConsumer(VertexConsumer consumer)
    {
        this.consumer = consumer;
    }

    @Override
    public VertexConsumer vertex(double x, double y, double z)
    {
        if (this.consumer != null)
        {
            this.consumer.vertex(x, y, z);
        }

        return this;
    }

    @Override
    public VertexConsumer color(int red, int green, int blue, int alpha)
    {
        if (this.consumer != null)
        {
            this.consumer.color(red, green, blue, alpha);
        }

        return this;
    }

    @Override
    public VertexConsumer uv(float u, float v)
    {
        if (this.consumer != null)
        {
            this.consumer.uv(u, v);
        }

        return this;
    }

    @Override
    public VertexConsumer overlayCoords(int u, int v)
    {
        if (this.consumer != null)
        {
            this.consumer.overlayCoords(u, v);
        }

        return this;
    }

    @Override
    public VertexConsumer uv2(int u, int v)
    {
        if (this.consumer != null)
        {
            this.consumer.uv2(u, v);
        }

        return this;
    }

    @Override
    public VertexConsumer normal(float x, float y, float z)
    {
        if (this.consumer != null)
        {
            this.consumer.normal(x, y, z);
        }

        return this;
    }

    @Override
    public void endVertex()
    {
        if (this.consumer != null)
        {
            this.consumer.endVertex();
        }
    }

    @Override
    public void defaultColor(int red, int green, int blue, int alpha)
    {
        if (this.consumer != null)
        {
            this.consumer.defaultColor(red, green, blue, alpha);
        }
    }

    @Override
    public void unsetDefaultColor()
    {
        if (this.consumer != null)
        {
            this.consumer.unsetDefaultColor();
        }
    }
}
