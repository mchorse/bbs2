package mchorse.bbs_mod.graphics.vertex;

import mchorse.bbs_mod.graphics.RenderLayer;
import mchorse.bbs_mod.graphics.AlphaState;

import java.util.LinkedHashMap;
import java.util.Map;

public interface VertexConsumerProvider
{
    VertexConsumer getBuffer(RenderLayer layer);

    class Immediate implements VertexConsumerProvider
    {
        private final Map<RenderLayer, BufferBuilder> buffers;
        private final Map<RenderLayer, BufferBuilder> active = new LinkedHashMap<>();

        public Immediate(BufferBuilder fallback, Map<RenderLayer, BufferBuilder> buffers)
        {
            this.buffers = new LinkedHashMap<>(buffers);
            this.buffers.putIfAbsent(RenderLayer.getSolid(), fallback);
        }

        @Override
        public VertexConsumer getBuffer(RenderLayer layer)
        {
            BufferBuilder buffer = this.active.get(layer);

            if (buffer == null)
            {
                buffer = this.buffers.computeIfAbsent(layer, value -> new BufferBuilder(value.getExpectedBufferSize()));
                buffer.begin(layer.getDrawMode(), layer.getVertexFormat());
                this.active.put(layer, buffer);
            }

            return buffer;
        }

        public void draw()
        {
            for (RenderLayer layer : this.active.keySet().toArray(new RenderLayer[0]))
            {
                this.draw(layer);
            }
        }

        public void draw(RenderLayer layer)
        {
            BufferBuilder buffer = this.active.remove(layer);

            if (buffer != null)
            {
                try (AlphaState alpha = new AlphaState())
                {
                    layer.startDrawing();

                    try
                    {
                        BufferRenderer.drawWithGlobalProgram(buffer.end());
                    }
                    finally
                    {
                        layer.endDrawing();
                    }
                }
            }
        }
    }
}
