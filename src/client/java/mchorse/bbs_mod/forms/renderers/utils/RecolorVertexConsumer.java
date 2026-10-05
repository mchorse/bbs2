package mchorse.bbs_mod.forms.renderers.utils;

import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.graphics.vertex.VertexConsumer;

public class RecolorVertexConsumer implements VertexConsumer
{
    public static Color newColor;

    protected VertexConsumer consumer;
    protected Color color;

    public RecolorVertexConsumer(VertexConsumer consumer, Color color)
    {
        this.consumer = consumer;
        this.color = color;
    }

    @Override
    public VertexConsumer vertex(double x, double y, double z)
    {
        this.consumer.vertex(x, y, z);

        return this;
    }

    @Override
    public VertexConsumer color(int red, int green, int blue, int alpha)
    {
        red = MathUtils.clamp((int) (this.color.r * red), 0, 255);
        green = MathUtils.clamp((int) (this.color.g * green), 0, 255);
        blue = MathUtils.clamp((int) (this.color.b * blue), 0, 255);
        alpha = MathUtils.clamp((int) (this.color.a * alpha), 0, 255);

        this.consumer.color(red, green, blue, alpha);

        return this;
    }

    @Override
    public VertexConsumer texture(float u, float v)
    {
        this.consumer.texture(u, v);

        return this;
    }

    @Override
    public VertexConsumer overlay(int u, int v)
    {
        this.consumer.overlay(u, v);

        return this;
    }

    @Override
    public VertexConsumer light(int u, int v)
    {
        this.consumer.light(u, v);

        return this;
    }

    @Override
    public VertexConsumer normal(float x, float y, float z)
    {
        this.consumer.normal(x, y, z);

        return this;
    }

    @Override
    public void next()
    {
        this.consumer.next();
    }

    @Override
    public void fixedColor(int red, int green, int blue, int alpha)
    {
        this.consumer.fixedColor(red, green, blue, alpha);
    }

    @Override
    public void unfixColor()
    {
        this.consumer.unfixColor();
    }
}