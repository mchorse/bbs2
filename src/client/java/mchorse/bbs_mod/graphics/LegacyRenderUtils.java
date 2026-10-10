package mchorse.bbs_mod.graphics;

import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.renderers.mob.MobRenderContext;
import mchorse.bbs_mod.forms.renderers.utils.RecolorVertexConsumer;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import mchorse.bbs_mod.graphics.shaders.Uniform;
import mchorse.bbs_mod.mixin.client.RenderItemInvoker;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.optifine.OptifineUtils;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.vertex.VertexFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.utils.NativeBufferStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.block.state.IBlockState;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;

import java.nio.FloatBuffer;

public class LegacyRenderUtils
{
    private static int depth;

    public static boolean isRendering()
    {
        return depth > 0;
    }

    public static ShaderProgram bindPicker()
    {
        ShaderProgram active = RenderSystem.getShader();
        Uniform target = active == null ? null : active.getUniform("Target");

        if (target == null || !FormUtilsClient.isPicking())
        {
            return null;
        }

        ShaderProgram picker = BBSShaders.getLegacyPickerProgram();

        picker.getUniform("Target").set(target.getInt());
        picker.addSampler("Sampler0", GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D));
        picker.bind();

        return picker;
    }

    public static ShaderProgram prepareBuffer(BufferBuilder buffer)
    {
        if (!isRendering())
        {
            return null;
        }

        CustomVertexConsumerProvider.drawLayer(null);
        Color color = RecolorVertexConsumer.newColor;
        VertexFormat format = buffer.getVertexFormat();

        if (color != null && format.hasColor())
        {
            ByteBuffer data = buffer.getByteBuffer().duplicate().order(ByteOrder.nativeOrder());
            float[] components = {color.r, color.g, color.b, color.a};

            for (int vertex = 0; vertex < buffer.getVertexCount(); vertex++)
            {
                int offset = vertex * format.getSize() + format.getColorOffset();

                for (int component = 0; component < 4; component++)
                {
                    int value = data.get(offset + component) & 255;

                    data.put(offset + component, (byte) Math.max(0, Math.min(255, (int) (value * components[component]))));
                }
            }
        }

        return bindPicker();
    }

    public static void render(MatrixStack matrices, int light, Runnable render)
    {
        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        int clientTexture = GL11.glGetInteger(GL13.GL_CLIENT_ACTIVE_TEXTURE);
        int matrixMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE);
        int[] textures = new int[3];
        boolean[] textureEnabled = new boolean[3];
        ShaderProgram shader = RenderSystem.getShader();
        boolean shaders = BBSRendering.isShaderPackEnabled();
        Object optifineProgram = shaders ? OptifineUtils.get("activeProgram") : null;
        Object optifineLightmap = shaders ? OptifineUtils.get("lightmapEnabled") : null;
        float lightX = OpenGlHelper.lastBrightnessX;
        float lightY = OpenGlHelper.lastBrightnessY;
        float[] color = RenderSystem.getLegacyColor();

        for (int i = 0; i < textures.length; i++)
        {
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE0 + i);
            textures[i] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            textureEnabled[i] = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
            GlStateManager.matrixMode(GL11.GL_TEXTURE);
            GlStateManager.pushMatrix();
        }

        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.loadIdentity();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);

        ShaderProgram picker = null;

        depth++;
        GlStateManager.pushMatrix();

        try (LegacyRenderState state = new LegacyRenderState(); NativeBufferStack buffers = NativeBufferStack.stackPush())
        {
            if (!BBSRendering.isWorldShadersEnabled())
            {
                GL20.glUseProgram(0);
            }

            if (MobRenderContext.current() == null)
            {
                CustomVertexConsumerProvider.drawLayer(null);
                picker = bindPicker();
            }

            FloatBuffer matrix = buffers.mallocFloat(16);

            matrices.peek().getPositionMatrix().get(matrix);
            GL11.glMultMatrix(matrix);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 65535, light >> 16 & 65535);
            render.run();
        }
        finally
        {
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.popMatrix();
            depth--;

            if (picker != null)
            {
                picker.unbind();
            }
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);

            if (shaders)
            {
                OptifineUtils.set("lightmapEnabled", optifineLightmap);
                OptifineUtils.useProgram(optifineProgram);
            }

            for (int i = 0; i < textures.length; i++)
            {
                GlStateManager.setActiveTexture(GL13.GL_TEXTURE0 + i);
                GlStateManager.matrixMode(GL11.GL_TEXTURE);
                GlStateManager.popMatrix();
                GlStateManager.bindTexture(textures[i]);

                if (textureEnabled[i]) GlStateManager.enableTexture2D();
                else GlStateManager.disableTexture2D();
            }

            GlStateManager.setActiveTexture(activeTexture);
            OpenGlHelper.setClientActiveTexture(clientTexture);
            GlStateManager.matrixMode(matrixMode);
            GlStateManager.color(color[0], color[1], color[2], color[3]);
            RenderSystem.setShader(() -> shader);
            GL20.glUseProgram(program);
        }
    }

    public static void renderItem(ItemStack stack, TransformType mode, MatrixStack matrices, int light)
    {
        renderItem(stack, null, mode, matrices, light);
    }

    public static void renderItem(ItemStack stack, EntityLivingBase entity, TransformType mode, MatrixStack matrices, int light)
    {
        if (stack == null || stack.isEmpty())
        {
            return;
        }

        render(matrices, light, () ->
        {
            Minecraft mc = Minecraft.getMinecraft();
            RenderItem renderer = mc.getRenderItem();
            IBakedModel model = renderer.getItemModelWithOverrides(stack, entity == null ? mc.world : entity.world, entity);
            boolean leftHanded = mode == TransformType.THIRD_PERSON_LEFT_HAND || mode == TransformType.FIRST_PERSON_LEFT_HAND;

            LightmapTextureManager.INSTANCE.enable();
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            GlStateManager.enableCull();
            GlStateManager.enableDepth();
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
            GlStateManager.depthMask(true);
            ((RenderItemInvoker) renderer).bbs$renderItemModel(stack, model, mode, leftHanded);
        });
    }

    public static void drawText(String text, float x, float y, int color, MatrixStack matrices, int light)
    {
        render(matrices, light, () -> Minecraft.getMinecraft().fontRenderer.drawString(text, x, y, color, false));
    }

    public static void renderBlock(IBlockState state, MatrixStack matrices, int light)
    {
        render(matrices, light, () ->
        {
            Minecraft mc = Minecraft.getMinecraft();

            LightmapTextureManager.INSTANCE.enable();
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.001F);
            GlStateManager.enableCull();
            GlStateManager.cullFace(GlStateManager.CullFace.BACK);
            GlStateManager.enableDepth();
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
            GlStateManager.depthMask(true);
            GlStateManager.enableBlend();
            RenderSystem.defaultBlendFunc();
            GlStateManager.color(1F, 1F, 1F, 1F);
            mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            GlStateManager.rotate(-90F, 0F, 1F, 0F);
            mc.getBlockRendererDispatcher().renderBlockBrightness(state, 1F);
        });
    }

    public static void renderEntity(Entity entity, float transition, MatrixStack matrices, int light)
    {
        render(matrices, light, () ->
        {
            LightmapTextureManager.INSTANCE.enable();
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
            GlStateManager.disableCull();
            GlStateManager.enableNormalize();
            GlStateManager.enableDepth();
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
            GlStateManager.depthMask(true);
            GlStateManager.enableBlend();
            RenderSystem.defaultBlendFunc();
            GlStateManager.color(1F, 1F, 1F, 1F);
            Minecraft.getMinecraft().getRenderManager().renderEntity(entity, 0D, 0D, 0D, 0F, transition, false);
        });
    }
}
