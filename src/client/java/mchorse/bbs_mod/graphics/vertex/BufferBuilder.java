package mchorse.bbs_mod.graphics.vertex;

import java.nio.ByteBuffer;

public class BufferBuilder extends net.minecraft.client.renderer.BufferBuilder implements VertexConsumer
{
    private boolean fixedColor;
    private int red;
    private int green;
    private int blue;
    private int alpha;
    private boolean building;

    public BufferBuilder(int capacity)
    {
        super(capacity);
    }

    public void begin(VertexFormat.DrawMode mode, VertexFormat format)
    {
        this.begin(mode.gl, format);
    }

    @Override
    public void begin(int glMode, net.minecraft.client.renderer.vertex.VertexFormat format)
    {
        super.begin(glMode, format);

        this.building = true;
    }

    @Override
    public void finishDrawing()
    {
        super.finishDrawing();

        this.building = false;
    }

    public boolean isBuilding()
    {
        return this.building;
    }

    @Override
    public BufferBuilder vertex(double x, double y, double z)
    {
        super.pos(x, y, z);

        if (this.fixedColor)
        {
            super.color(this.red, this.green, this.blue, this.alpha);
        }

        return this;
    }

    @Override
    public BufferBuilder color(int red, int green, int blue, int alpha)
    {
        super.color(red, green, blue, alpha);

        return this;
    }

    @Override
    public BufferBuilder color(float red, float green, float blue, float alpha)
    {
        super.color(red, green, blue, alpha);

        return this;
    }

    @Override
    public BufferBuilder texture(float u, float v)
    {
        super.tex(u, v);

        return this;
    }

    @Override
    public BufferBuilder overlay(int u, int v)
    {
        if (((VertexFormat) this.getVertexFormat()).hasOverlay())
        {
            super.lightmap(v, u);
        }

        return this;
    }

    @Override
    public BufferBuilder light(int u, int v)
    {
        if (((VertexFormat) this.getVertexFormat()).getLightUvIndex() >= 0)
        {
            super.lightmap(v, u);
        }

        return this;
    }

    @Override
    public BufferBuilder normal(float x, float y, float z)
    {
        super.normal(x, y, z);

        return this;
    }

    @Override
    public void next()
    {
        super.endVertex();
    }

    @Override
    public void fixedColor(int red, int green, int blue, int alpha)
    {
        this.fixedColor = true;
        this.red = red;
        this.green = green;
        this.blue = blue;
        this.alpha = alpha;
    }

    @Override
    public void unfixColor()
    {
        this.fixedColor = false;
    }

    public BuiltBuffer endNullable()
    {
        if (this.getVertexCount() == 0)
        {
            this.finishDrawing();
            this.reset();

            return null;
        }

        return this.end();
    }

    public BuiltBuffer end()
    {
        this.finishDrawing();

        return new BuiltBuffer(this, this.getByteBuffer().duplicate(), (VertexFormat) this.getVertexFormat(), this.getDrawMode(), this.getVertexCount());
    }

    public static class BuiltBuffer
    {
        public final ByteBuffer buffer;
        public final VertexFormat format;
        public final int mode;
        public final int count;
        private BufferBuilder owner;

        private BuiltBuffer(BufferBuilder owner, ByteBuffer buffer, VertexFormat format, int mode, int count)
        {
            this.owner = owner;
            this.buffer = buffer;
            this.format = format;
            this.mode = mode;
            this.count = count;
        }

        public void release()
        {
            if (this.owner != null)
            {
                this.owner.reset();
                this.owner = null;
            }
        }
    }
}
