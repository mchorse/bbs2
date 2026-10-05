package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.graphics.vertex.VertexConsumer;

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
    public VertexConsumer texture(float u, float v)
    {
        if (this.consumer != null)
        {
            this.consumer.texture(u, v);
        }

        return this;
    }

    @Override
    public VertexConsumer overlay(int u, int v)
    {
        if (this.consumer != null)
        {
            this.consumer.overlay(u, v);
        }

        return this;
    }

    @Override
    public VertexConsumer light(int u, int v)
    {
        if (this.consumer != null)
        {
            this.consumer.light(u, v);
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
    public void next()
    {
        if (this.consumer != null)
        {
            this.consumer.next();
        }
    }

    @Override
    public void fixedColor(int red, int green, int blue, int alpha)
    {
        if (this.consumer != null)
        {
            this.consumer.fixedColor(red, green, blue, alpha);
        }
    }

    @Override
    public void unfixColor()
    {
        if (this.consumer != null)
        {
            this.consumer.unfixColor();
        }
    }
}
