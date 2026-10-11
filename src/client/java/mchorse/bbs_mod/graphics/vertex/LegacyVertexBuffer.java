package mchorse.bbs_mod.graphics.vertex;

import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.utils.NativeBufferStack;
import mchorse.bbs_mod.utils.optifine.OptifineUtils;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

public class LegacyVertexBuffer implements AutoCloseable
{
    private int array;
    private int attributes;

    private static float[] createAttributes(BufferBuilder.BuiltBuffer built)
    {
        VertexFormat format = built.format;
        ByteBuffer data = built.buffer.duplicate().order(ByteOrder.nativeOrder());
        float[] attributes = new float[built.count * 9];
        int size = built.mode == GL11.GL_QUADS ? 4 : built.mode == GL11.GL_TRIANGLES ? 3 : 1;
        int stride = format.getSize();
        int uv = format.hasUvOffset(0) ? format.getUvOffsetById(0) : -1;
        int normalOffset = format.hasNormal() ? format.getNormalOffset() : -1;
        Vector3f first = new Vector3f();
        Vector3f second = new Vector3f();
        Vector3f normal = new Vector3f();
        Vector3f tangent = new Vector3f();
        Vector3f bitangent = new Vector3f();
        Vector3f direction = new Vector3f();

        for (int start = 0; start < built.count; start += size)
        {
            int end = Math.min(start + size, built.count);
            int a = start * stride;
            float middleU = 0F;
            float middleV = 0F;

            normal.set(0F, 1F, 0F);
            tangent.set(1F, 0F, 0F);
            bitangent.set(0F, 0F, 1F);

            if (end - start >= 3)
            {
                int b = a + stride;
                int c = b + stride;

                first.set(data.getFloat(b) - data.getFloat(a), data.getFloat(b + 4) - data.getFloat(a + 4), data.getFloat(b + 8) - data.getFloat(a + 8));
                second.set(data.getFloat(c) - data.getFloat(a), data.getFloat(c + 4) - data.getFloat(a + 4), data.getFloat(c + 8) - data.getFloat(a + 8));
                first.cross(second, normal);

                if (normal.lengthSquared() > 1E-12F)
                {
                    normal.normalize();
                }
                else
                {
                    normal.set(0F, 1F, 0F);
                }

                if (uv >= 0)
                {
                    float du1 = data.getFloat(b + uv) - data.getFloat(a + uv);
                    float dv1 = data.getFloat(b + uv + 4) - data.getFloat(a + uv + 4);
                    float du2 = data.getFloat(c + uv) - data.getFloat(a + uv);
                    float dv2 = data.getFloat(c + uv + 4) - data.getFloat(a + uv + 4);
                    float determinant = du1 * dv2 - du2 * dv1;

                    if (Math.abs(determinant) > 1E-12F)
                    {
                        tangent.set(first).mul(dv2).fma(-dv1, second).div(determinant);
                        bitangent.set(second).mul(du1).fma(-du2, first).div(determinant);
                    }
                }
            }

            if (uv >= 0)
            {
                for (int vertex = start; vertex < end; vertex++)
                {
                    middleU += data.getFloat(vertex * stride + uv) / (end - start);
                    middleV += data.getFloat(vertex * stride + uv + 4) / (end - start);
                }
            }

            for (int vertex = start; vertex < end; vertex++)
            {
                if (normalOffset >= 0)
                {
                    int offset = vertex * stride + normalOffset;

                    normal.set(data.get(offset) / 127F, data.get(offset + 1) / 127F, data.get(offset + 2) / 127F);

                    if (normal.lengthSquared() > 1E-12F) normal.normalize();
                    else normal.set(0F, 1F, 0F);
                }

                direction.set(tangent).fma(-normal.dot(tangent), normal);

                if (direction.lengthSquared() > 1E-12F) direction.normalize();
                else direction.set(Math.abs(normal.y) < 0.99F ? 0F : 1F, Math.abs(normal.y) < 0.99F ? 1F : 0F, 0F).cross(normal).normalize();

                int output = vertex * 9;

                attributes[output] = normal.x;
                attributes[output + 1] = normal.y;
                attributes[output + 2] = normal.z;
                attributes[output + 3] = middleU;
                attributes[output + 4] = middleV;
                attributes[output + 5] = direction.x;
                attributes[output + 6] = direction.y;
                attributes[output + 7] = direction.z;
                attributes[output + 8] = normal.cross(direction, first).dot(bitangent) < 0F ? -1F : 1F;
            }
        }

        return attributes;
    }

    public void upload(BufferBuilder.BuiltBuffer built, int buffer, int usage)
    {
        if (this.array == 0)
        {
            this.array = GL30.glGenVertexArrays();
            this.attributes = GL15.glGenBuffers();
        }

        int previousArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int previousTexture = GL11.glGetInteger(GL13.GL_CLIENT_ACTIVE_TEXTURE);
        VertexFormat format = built.format;

        try
        {
            GL30.glBindVertexArray(this.array);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, buffer);
            GL11.glDisableClientState(GL11.GL_COLOR_ARRAY);
            GL13.glClientActiveTexture(GL13.GL_TEXTURE0);
            GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
            GL13.glClientActiveTexture(GL13.GL_TEXTURE1);
            GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);

            for (int i = 0; i < format.getElementCount(); i++)
            {
                VertexFormatElement element = format.getElement(i);
                int type = element.getType().getGlConstant();
                int size = element.getElementCount();
                long offset = format.getOffset(i);

                switch (element.getUsage())
                {
                    case POSITION:
                        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
                        GL11.glVertexPointer(size, type, format.getSize(), offset);
                        break;
                    case COLOR:
                        GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
                        GL11.glColorPointer(size, type, format.getSize(), offset);
                        break;
                    case UV:
                        if (element.getIndex() == 0 || element.getIndex() == format.getLightUvIndex())
                        {
                            GL13.glClientActiveTexture(element.getIndex() == 0 ? GL13.GL_TEXTURE0 : GL13.GL_TEXTURE1);
                            GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
                            GL11.glTexCoordPointer(size, type, format.getSize(), offset);
                        }
                        break;
                    default:
                        break;
                }
            }

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.attributes);
            RenderStates.upload(GL15.GL_ARRAY_BUFFER, createAttributes(built), usage);
            GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY);
            GL11.glNormalPointer(GL11.GL_FLOAT, 36, 0L);
            GL20.glEnableVertexAttribArray(11);
            GL20.glVertexAttribPointer(11, 2, GL11.GL_FLOAT, false, 36, 12L);
            GL20.glEnableVertexAttribArray(12);
            GL20.glVertexAttribPointer(12, 4, GL11.GL_FLOAT, false, 36, 20L);
            GL20.glDisableVertexAttribArray(10);
        }
        finally
        {
            GL13.glClientActiveTexture(previousTexture);
            GL30.glBindVertexArray(previousArray);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousBuffer);
        }
    }

    public void draw(Matrix4f modelView, Matrix4f projection, int mode, int count, int light, VertexFormat format)
    {
        boolean hasLight = format.getLightUvIndex() >= 0;
        int previousArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousTexture = GL11.glGetInteger(GL13.GL_CLIENT_ACTIVE_TEXTURE);
        int previousMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE);
        float lightX = OpenGlHelper.lastBrightnessX;
        float lightY = OpenGlHelper.lastBrightnessY;
        /* Drawing with a color array leaves the current GL color undefined (the last vertex's color in practice),
         * while GlStateManager still caches the old one and skips the next color() call with the same value */
        float[] color = format.hasColor() ? RenderSystem.getLegacyColor() : null;
        boolean disableTexture = !format.hasUvOffset(0) && GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        boolean disableLighting = !format.hasNormal() && GL11.glIsEnabled(GL11.GL_LIGHTING);
        /* Shader pack programs like gbuffers_entities sample the texture regardless of GL_TEXTURE_2D */
        Object program = !format.hasUvOffset(0) && BBSRendering.isWorldShadersEnabled() ? OptifineUtils.get("activeProgram") : null;

        if (disableTexture)
        {
            GlStateManager.disableTexture2D();
        }

        if (program != null)
        {
            OptifineUtils.useProgram(OptifineUtils.get("ProgramBasic"));
        }

        if (disableLighting)
        {
            GlStateManager.disableLighting();
        }

        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();

        try (NativeBufferStack buffers = NativeBufferStack.stackPush())
        {
            FloatBuffer matrix = buffers.mallocFloat(16);
            FloatBuffer entityAttribute = buffers.mallocFloat(4);

            GL20.glGetVertexAttrib(10, GL20.GL_CURRENT_VERTEX_ATTRIB, entityAttribute);
            projection.get(matrix);
            GL11.glLoadMatrix(matrix);
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            modelView.get(matrix);
            GL11.glLoadMatrix(matrix);
            GL30.glBindVertexArray(this.array);
            GL13.glClientActiveTexture(GL13.GL_TEXTURE1);

            if (light >= 0 || !hasLight)
            {
                GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
                int packed = light >= 0 ? light : 15728880;

                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, packed & 65535, packed >> 16 & 65535);
            }
            else
            {
                GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
            }

            GL20.glVertexAttrib4f(10, -1F, 0F, 0F, 0F);
            GL11.glDrawArrays(mode, 0, count);
            GL20.glVertexAttrib4f(10, entityAttribute.get(0), entityAttribute.get(1), entityAttribute.get(2), entityAttribute.get(3));
        }
        finally
        {
            if (color != null)
            {
                GL11.glColor4f(color[0], color[1], color[2], color[3]);
            }

            if (disableTexture)
            {
                GlStateManager.enableTexture2D();
            }

            if (disableLighting)
            {
                GlStateManager.enableLighting();
            }

            if (program != null)
            {
                OptifineUtils.useProgram(program);
            }

            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL11.glMatrixMode(previousMode);
            GL13.glClientActiveTexture(previousTexture);
            GL30.glBindVertexArray(previousArray);
        }
    }

    @Override
    public void close()
    {
        if (this.array != 0)
        {
            GL30.glDeleteVertexArrays(this.array);
            GL15.glDeleteBuffers(this.attributes);
            this.array = 0;
            this.attributes = 0;
        }
    }
}
