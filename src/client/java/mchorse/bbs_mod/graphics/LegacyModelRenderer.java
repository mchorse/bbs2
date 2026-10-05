package mchorse.bbs_mod.graphics;

import mchorse.bbs_mod.utils.NativeBufferStack;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.nio.FloatBuffer;

public class LegacyModelRenderer
{
    private static int array;

    public static void draw(MatrixStack matrices, int positions, int normals, int texture, int tangents, int middle, int first, int count, float red, float green, float blue, float alpha, int light)
    {
        int previousArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int previousClientTexture = GL11.glGetInteger(GL13.GL_CLIENT_ACTIVE_TEXTURE);
        int previousMatrixMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE);
        float previousLightX = OpenGlHelper.lastBrightnessX;
        float previousLightY = OpenGlHelper.lastBrightnessY;
        float[] color = RenderSystem.getLegacyColor();

        if (array == 0)
        {
            array = GL30.glGenVertexArrays();
        }

        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();

        try (NativeBufferStack buffers = NativeBufferStack.stackPush())
        {
            FloatBuffer matrix = buffers.mallocFloat(16);
            FloatBuffer entityAttribute = buffers.mallocFloat(4);

            GL20.glGetVertexAttrib(10, GL20.GL_CURRENT_VERTEX_ATTRIB, entityAttribute);
            matrices.peek().getPositionMatrix().get(matrix);
            GL11.glMultMatrix(matrix);
            GL30.glBindVertexArray(array);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, positions);
            GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
            GL11.glVertexPointer(3, GL11.GL_FLOAT, 0, 0L);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, normals);
            GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY);
            GL11.glNormalPointer(GL11.GL_FLOAT, 0, 0L);
            GL13.glClientActiveTexture(GL13.GL_TEXTURE0);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, texture);
            GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
            GL11.glTexCoordPointer(2, GL11.GL_FLOAT, 0, 0L);
            GL13.glClientActiveTexture(GL13.GL_TEXTURE1);
            GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
            GL11.glDisableClientState(GL11.GL_COLOR_ARRAY);
            GL20.glDisableVertexAttribArray(10);
            GL20.glVertexAttrib4f(10, -1F, 0F, 0F, 0F);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, middle);
            GL20.glVertexAttribPointer(11, 2, GL11.GL_FLOAT, false, 0, 0L);
            GL20.glEnableVertexAttribArray(11);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, tangents);
            GL20.glVertexAttribPointer(12, 4, GL11.GL_FLOAT, false, 0, 0L);
            GL20.glEnableVertexAttribArray(12);
            GlStateManager.color(red, green, blue, alpha);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 65535, light >> 16 & 65535);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, first, count);
            GL20.glVertexAttrib4f(10, entityAttribute.get(0), entityAttribute.get(1), entityAttribute.get(2), entityAttribute.get(3));
        }
        finally
        {
            GlStateManager.color(color[0], color[1], color[2], color[3]);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, previousLightX, previousLightY);
            GL11.glPopMatrix();
            GL11.glMatrixMode(previousMatrixMode);
            GL13.glClientActiveTexture(previousClientTexture);
            GL30.glBindVertexArray(previousArray);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousBuffer);
        }
    }

    public static void close()
    {
        if (array != 0)
        {
            GL30.glDeleteVertexArrays(array);
            array = 0;
        }
    }
}
