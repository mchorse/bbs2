package mchorse.bbs_mod.forms.renderers.utils;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormatElement;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

public class RecolorVertexSodiumConsumer extends RecolorVertexConsumer implements VertexBufferWriter
{
    private final VertexBufferWriter writer;

    public RecolorVertexSodiumConsumer(VertexConsumer consumer, Color color)
    {
        super(consumer, color);

        this.writer = VertexBufferWriter.tryOf(consumer);
    }

    @Override
    public boolean canUseIntrinsics()
    {
        return this.writer != null;
    }

    @Override
    public void push(MemoryStack memoryStack, long source, int count, VertexFormat format)
    {
        if (this.writer == null)
        {
            throw new IllegalStateException("The vertex consumer does not support bulk writes");
        }

        if (count == 0)
        {
            return;
        }

        if (!format.contains("Color"))
        {
            VertexBufferWriter.copyInto(this.writer, memoryStack, source, count, format);

            return;
        }

        VertexFormatElement attribute = format.getElement("Color");

        if (attribute.format() != GpuFormat.RGBA8_UNORM)
        {
            throw new IllegalArgumentException("Unsupported vertex color format: " + attribute.format());
        }

        int stride = format.getVertexSize();
        int size = Math.multiplyExact(count, stride);

        try (MemoryStack temporary = memoryStack.push())
        {
            long copy = temporary.nmalloc(4, size);

            MemoryUtil.memCopy(source, copy, size);

            for (int vertex = 0; vertex < count; vertex++)
            {
                long address = copy + (long) vertex * stride + attribute.offset();

                this.multiplyChannel(address, this.color.r);
                this.multiplyChannel(address + 1, this.color.g);
                this.multiplyChannel(address + 2, this.color.b);
                this.multiplyChannel(address + 3, this.color.a);
            }

            this.writer.push(temporary, copy, count, format);
        }
    }

    private void multiplyChannel(long address, float factor)
    {
        int channel = MemoryUtil.memGetByte(address) & 255;

        MemoryUtil.memPutByte(address, (byte) MathUtils.clamp((int) (channel * factor), 0, 255));
    }
}
