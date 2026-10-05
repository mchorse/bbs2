package mchorse.bbs_mod.graphics.vertex;

public class Tessellator
{
    private static final Tessellator INSTANCE = new Tessellator();

    private final BufferBuilder buffer = new BufferBuilder(2097152);

    public static Tessellator getInstance()
    {
        return INSTANCE;
    }

    public BufferBuilder getBuffer()
    {
        return this.buffer;
    }

    public void draw()
    {
        BufferRenderer.drawWithGlobalProgram(this.buffer.end());
    }
}
