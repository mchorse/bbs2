package mchorse.bbs_mod.graphics.vertex;

import net.minecraft.client.renderer.vertex.VertexFormatElement;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

public class VertexFormat extends net.minecraft.client.renderer.vertex.VertexFormat
{
    private boolean overlay;
    private int lightUvIndex = -1;
    private int lightAttribute = -1;

    public VertexFormat(VertexFormatElement... elements)
    {
        int uvIndex = 0;
        int attribute = 0;

        for (VertexFormatElement element : elements)
        {
            if (element.getUsage() == VertexFormatElement.EnumUsage.UV)
            {
                if (element.getIndex() == 1)
                {
                    this.overlay = true;
                }
                else if (element.getIndex() == 2)
                {
                    this.lightUvIndex = uvIndex;
                    this.lightAttribute = attribute;
                }

                element = new VertexFormatElement(uvIndex++, element.getType(), element.getUsage(), element.getElementCount());
            }

            if (element.getUsage() != VertexFormatElement.EnumUsage.PADDING)
            {
                attribute++;
            }

            this.addElement(element);
        }
    }

    public boolean hasOverlay()
    {
        return this.overlay;
    }

    public int getLightUvIndex()
    {
        return this.lightUvIndex;
    }

    public int getLightAttribute()
    {
        return this.lightAttribute;
    }

    public int getVertexSizeByte()
    {
        return this.getSize();
    }

    public void startDrawing()
    {
        int attribute = 0;

        for (int i = 0; i < this.getElementCount(); i++)
        {
            VertexFormatElement element = this.getElement(i);

            if (element.getUsage() == VertexFormatElement.EnumUsage.PADDING)
            {
                continue;
            }

            GL20.glEnableVertexAttribArray(attribute);

            if (element.getUsage() == VertexFormatElement.EnumUsage.UV && element.getType() != VertexFormatElement.EnumType.FLOAT)
            {
                GL30.glVertexAttribIPointer(attribute, element.getElementCount(), element.getType().getGlConstant(), this.getSize(), this.getOffset(i));
            }
            else
            {
                boolean normalized = element.getUsage() == VertexFormatElement.EnumUsage.COLOR || element.getUsage() == VertexFormatElement.EnumUsage.NORMAL;

                GL20.glVertexAttribPointer(attribute, element.getElementCount(), element.getType().getGlConstant(), normalized, this.getSize(), this.getOffset(i));
            }

            attribute++;
        }
    }

    public void endDrawing()
    {
        int attribute = 0;

        for (VertexFormatElement element : this.getElements())
        {
            if (element.getUsage() != VertexFormatElement.EnumUsage.PADDING)
            {
                GL20.glDisableVertexAttribArray(attribute++);
            }
        }
    }

    public enum DrawMode
    {
        DEBUG_LINES(GL11.GL_LINES),
        DEBUG_LINE_STRIP(GL11.GL_LINE_STRIP),
        LINES(GL11.GL_LINES),
        LINE_STRIP(GL11.GL_LINE_STRIP),
        TRIANGLES(GL11.GL_TRIANGLES),
        TRIANGLE_STRIP(GL11.GL_TRIANGLE_STRIP),
        TRIANGLE_FAN(GL11.GL_TRIANGLE_FAN),
        QUADS(GL11.GL_QUADS);

        public final int gl;

        DrawMode(int gl)
        {
            this.gl = gl;
        }
    }
}
