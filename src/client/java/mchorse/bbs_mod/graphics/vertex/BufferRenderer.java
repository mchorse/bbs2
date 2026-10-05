package mchorse.bbs_mod.graphics.vertex;

import mchorse.bbs_mod.graphics.RenderSystem;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;

public class BufferRenderer
{
    private static VertexBuffer immediate;

    public static void drawWithGlobalProgram(BufferBuilder.BuiltBuffer built)
    {
        int previousArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);

        try
        {
            if (immediate == null)
            {
                immediate = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
            }

            immediate.upload(built);
            immediate.draw(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
        }
        finally
        {
            built.release();
            GL30.glBindVertexArray(previousArray);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousBuffer);
        }
    }

    public static void close()
    {
        if (immediate != null)
        {
            immediate.close();
            immediate = null;
        }
    }
}
