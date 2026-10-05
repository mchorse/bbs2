package mchorse.bbs_mod.graphics;

import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import mchorse.bbs_mod.graphics.shaders.Uniform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;

import java.nio.FloatBuffer;
import java.util.Arrays;
import java.util.function.Supplier;

public class RenderSystem
{
    private static final MatrixStack MODEL_VIEW = new MatrixStack();
    private static final FloatBuffer MATRIX_BUFFER = BufferUtils.createFloatBuffer(16);
    private static final int[] SHADER_TEXTURES = new int[12];
    private static final float[] SHADER_COLOR = {1F, 1F, 1F, 1F};

    public static Vector3f[] shaderLightDirections = {new Vector3f(0.2F, 1F, -0.7F).normalize(), new Vector3f(-0.2F, 1F, 0.7F).normalize()};
    private static Matrix3f inverseView = new Matrix3f();
    private static VertexSorter sorting = VertexSorter.BY_DISTANCE;
    private static ShaderProgram shader;

    static
    {
        Arrays.fill(SHADER_TEXTURES, -1);
    }

    public static Matrix4f getModelViewMatrix()
    {
        return readMatrix(GL11.GL_MODELVIEW_MATRIX);
    }

    public static Matrix4f getProjectionMatrix()
    {
        return readMatrix(GL11.GL_PROJECTION_MATRIX);
    }

    public static Matrix4f getTextureMatrix()
    {
        return readMatrix(GL11.GL_TEXTURE_MATRIX);
    }

    private static Matrix4f readMatrix(int name)
    {
        MATRIX_BUFFER.clear();
        GL11.glGetFloat(name, MATRIX_BUFFER);

        return new Matrix4f(MATRIX_BUFFER);
    }

    public static MatrixStack getModelViewStack()
    {
        if (MODEL_VIEW.isEmpty())
        {
            MODEL_VIEW.peek().getPositionMatrix().set(getModelViewMatrix());
        }

        return MODEL_VIEW;
    }

    public static void applyModelViewMatrix()
    {
        loadMatrix(GL11.GL_MODELVIEW, MODEL_VIEW.peek().getPositionMatrix());
    }

    private static void loadMatrix(int mode, Matrix4f matrix)
    {
        int previous = GL11.glGetInteger(GL11.GL_MATRIX_MODE);

        MATRIX_BUFFER.clear();
        matrix.get(MATRIX_BUFFER);
        GlStateManager.matrixMode(mode);
        GL11.glLoadMatrix(MATRIX_BUFFER);
        GlStateManager.matrixMode(previous);
    }

    public static void setProjectionMatrix(Matrix4f matrix, VertexSorter sorter)
    {
        sorting = sorter;
        loadMatrix(GL11.GL_PROJECTION, matrix);
    }

    public static VertexSorter getVertexSorting()
    {
        return sorting;
    }

    public static Matrix3f getInverseViewRotationMatrix()
    {
        return inverseView;
    }

    public static void setInverseViewRotationMatrix(Matrix3f matrix)
    {
        inverseView = new Matrix3f(matrix);
    }

    public static void setShader(Supplier<ShaderProgram> supplier)
    {
        shader = supplier.get();
    }

    public static ShaderProgram getShader()
    {
        return shader;
    }

    public static void setShaderTexture(int unit, int texture)
    {
        SHADER_TEXTURES[unit] = texture;
    }

    public static void setShaderTexture(int unit, ResourceLocation texture)
    {
        int active = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);

        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0 + unit);
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        SHADER_TEXTURES[unit] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GlStateManager.setActiveTexture(active);
    }

    public static int getShaderTexture(int unit)
    {
        if (SHADER_TEXTURES[unit] >= 0)
        {
            return SHADER_TEXTURES[unit];
        }

        if (unit == 1) return OverlayTexture.getTexture();
        if (unit == 2) return LightmapTextureManager.INSTANCE.getTexture().getGlTextureId();

        int active = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);

        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0 + unit);

        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

        GlStateManager.setActiveTexture(active);

        return texture;
    }

    public static void bindTextureForSetup(int texture)
    {
        GlStateManager.bindTexture(texture);

        int unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE) - GL13.GL_TEXTURE0;

        if (unit >= 0 && unit < SHADER_TEXTURES.length)
        {
            SHADER_TEXTURES[unit] = texture;
        }
    }

    public static void activeTexture(int texture)
    {
        GlStateManager.setActiveTexture(texture);
    }

    public static void setShaderColor(float red, float green, float blue, float alpha)
    {
        SHADER_COLOR[0] = red;
        SHADER_COLOR[1] = green;
        SHADER_COLOR[2] = blue;
        SHADER_COLOR[3] = alpha;
        GlStateManager.color(red, green, blue, alpha);
    }

    public static float[] getShaderColor()
    {
        return SHADER_COLOR;
    }

    public static float[] getLegacyColor()
    {
        return readColor(GL11.GL_CURRENT_COLOR);
    }

    private static float[] readColor(int name)
    {
        MATRIX_BUFFER.clear();
        GL11.glGetFloat(name, MATRIX_BUFFER);

        return new float[] {MATRIX_BUFFER.get(0), MATRIX_BUFFER.get(1), MATRIX_BUFFER.get(2), MATRIX_BUFFER.get(3)};
    }

    public static float getShaderFogStart()
    {
        return GL11.glIsEnabled(GL11.GL_FOG) ? GL11.glGetFloat(GL11.GL_FOG_START) : Float.MAX_VALUE / 2F;
    }

    public static float getShaderFogEnd()
    {
        return GL11.glIsEnabled(GL11.GL_FOG) ? GL11.glGetFloat(GL11.GL_FOG_END) : Float.MAX_VALUE;
    }

    public static float[] getShaderFogColor()
    {
        return readColor(GL11.GL_FOG_COLOR);
    }

    public static void setShaderFogColor(float red, float green, float blue, float alpha)
    {
        MATRIX_BUFFER.clear();
        MATRIX_BUFFER.put(new float[] {red, green, blue, alpha});
        MATRIX_BUFFER.flip();
        GL11.glFog(GL11.GL_FOG_COLOR, MATRIX_BUFFER);
    }

    public static FogShape getShaderFogShape()
    {
        return FogShape.SPHERE;
    }

    public static float getShaderGameTime()
    {
        Minecraft mc = Minecraft.getMinecraft();

        return mc.world == null ? 0F : (mc.world.getTotalWorldTime() % 24000L + mc.getRenderPartialTicks()) / 24000F;
    }

    public static void setShaderLights(Vector3f first, Vector3f second)
    {
        shaderLightDirections = new Vector3f[] {new Vector3f(first), new Vector3f(second)};
    }

    public static void setupLevelDiffuseLighting(Vector3f first, Vector3f second, Matrix4f view)
    {
        setShaderLights(view.transformDirection(first, new Vector3f()).normalize(), view.transformDirection(second, new Vector3f()).normalize());
    }

    public static void setupShaderLights(ShaderProgram program)
    {
        for (int i = 0; i < shaderLightDirections.length; i++)
        {
            Uniform uniform = program.getUniform("Light" + i + "_Direction");

            if (uniform != null)
            {
                uniform.set(shaderLightDirections[i]);
            }
        }
    }

    public static void enableBlend()
    {
        GlStateManager.enableBlend();
    }

    public static void disableBlend()
    {
        GlStateManager.disableBlend();
    }

    public static void enableCull()
    {
        GlStateManager.enableCull();
    }

    public static void disableCull()
    {
        GlStateManager.disableCull();
    }

    public static void enableDepthTest()
    {
        GlStateManager.enableDepth();
    }

    public static void disableDepthTest()
    {
        GlStateManager.disableDepth();
    }

    public static void depthFunc(int function)
    {
        GlStateManager.depthFunc(function);
    }

    public static void depthMask(boolean mask)
    {
        GlStateManager.depthMask(mask);
    }

    public static void clear(int mask, boolean mac)
    {
        GlStateManager.clear(mask);
    }

    public static void clearDepth(double depth)
    {
        GlStateManager.clearDepth(depth);
    }

    public static void clearColor(float red, float green, float blue, float alpha)
    {
        GlStateManager.clearColor(red, green, blue, alpha);
    }

    public static void colorMask(boolean red, boolean green, boolean blue, boolean alpha)
    {
        GlStateManager.colorMask(red, green, blue, alpha);
    }

    public static void viewport(int x, int y, int width, int height)
    {
        GlStateManager.viewport(x, y, width, height);
    }

    public static void blendEquation(int mode)
    {
        GL14.glBlendEquation(mode);
    }

    public static void defaultBlendFunc()
    {
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
    }

    public static void blendFuncSeparate(int source, int target, int sourceAlpha, int targetAlpha)
    {
        GlStateManager.tryBlendFuncSeparate(source, target, sourceAlpha, targetAlpha);
    }

    public static void blendFuncSeparate(GlStateManager.SourceFactor source, GlStateManager.DestFactor target, GlStateManager.SourceFactor sourceAlpha, GlStateManager.DestFactor targetAlpha)
    {
        GlStateManager.tryBlendFuncSeparate(source, target, sourceAlpha, targetAlpha);
    }

    public static void pixelStore(int parameter, int value)
    {
        GL11.glPixelStorei(parameter, value);
    }

    public static void texParameter(int target, int parameter, int value)
    {
        GL11.glTexParameteri(target, parameter, value);
    }

    public static int maxSupportedTextureSize()
    {
        return GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
    }


    public static void enableScissor(int x, int y, int width, int height)
    {
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x, y, width, height);
    }

    public static void disableScissor()
    {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    public static void renderCrosshair(int size)
    {
        GlStateManager.disableTexture2D();
        GL11.glBegin(GL11.GL_LINES);
        GL11.glColor3f(1F, 0F, 0F);
        GL11.glVertex3f(0F, 0F, 0F);
        GL11.glVertex3f(size, 0F, 0F);
        GL11.glColor3f(0F, 1F, 0F);
        GL11.glVertex3f(0F, 0F, 0F);
        GL11.glVertex3f(0F, size, 0F);
        GL11.glColor3f(0F, 0F, 1F);
        GL11.glVertex3f(0F, 0F, 0F);
        GL11.glVertex3f(0F, 0F, size);
        GL11.glEnd();
        GlStateManager.resetColor();
        GlStateManager.enableTexture2D();
    }

    public enum FogShape
    {
        SPHERE;

        public int getId()
        {
            return this.ordinal();
        }
    }
}
