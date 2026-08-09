package mchorse.bbs_mod.forms.structure;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;

@Environment(EnvType.CLIENT)
public class MatrixVertexConsumer implements VertexConsumer
{
    private final VertexConsumer delegate;
    private final MatrixStack.Entry entry;

    public MatrixVertexConsumer(VertexConsumer delegate, MatrixStack.Entry entry)
    {
        this.delegate = delegate;
        this.entry = entry;
    }

    @Override
    public VertexConsumer vertex(double x, double y, double z)
    {
        this.delegate.vertex(this.entry.getPositionMatrix(), (float) x, (float) y, (float) z);

        return this;
    }

    @Override
    public VertexConsumer color(int red, int green, int blue, int alpha)
    {
        this.delegate.color(red, green, blue, alpha);

        return this;
    }

    @Override
    public VertexConsumer texture(float u, float v)
    {
        this.delegate.texture(u, v);

        return this;
    }

    @Override
    public VertexConsumer overlay(int u, int v)
    {
        this.delegate.overlay(u, v);

        return this;
    }

    @Override
    public VertexConsumer light(int u, int v)
    {
        this.delegate.light(u, v);

        return this;
    }

    @Override
    public VertexConsumer normal(float x, float y, float z)
    {
        this.delegate.normal(this.entry.getNormalMatrix(), x, y, z);

        return this;
    }

    @Override
    public void next()
    {
        this.delegate.next();
    }

    @Override
    public void fixedColor(int red, int green, int blue, int alpha)
    {
        this.delegate.fixedColor(red, green, blue, alpha);
    }

    @Override
    public void unfixColor()
    {
        this.delegate.unfixColor();
    }
}
