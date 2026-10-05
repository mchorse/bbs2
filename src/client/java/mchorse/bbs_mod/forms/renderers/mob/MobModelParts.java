package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.OverlayTexture;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.vertex.BufferBuilder;
import mchorse.bbs_mod.graphics.vertex.Tessellator;
import mchorse.bbs_mod.graphics.vertex.VertexFormat;
import mchorse.bbs_mod.graphics.vertex.VertexFormats;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.PositionTextureVertex;
import net.minecraft.client.model.TexturedQuad;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import java.lang.reflect.Field;

public class MobModelParts
{
    private static final Field QUADS = ReflectionHelper.findField(ModelBox.class, "quadList", "field_78254_i");

    public static void render(ModelRenderer part, float unit, boolean rotateFirst)
    {
        if (!part.showModel || part.isHidden)
        {
            return;
        }

        MobRenderContext context = MobRenderContext.current();
        PoseTransform pose = context.getTransform(part);
        Vector3f scale = IBBSModelPart.of(part).bbs$getScale();
        float[] color = RenderSystem.getLegacyColor();
        float lightX = OpenGlHelper.lastBrightnessX;
        float lightY = OpenGlHelper.lastBrightnessY;

        GlStateManager.pushMatrix();

        try
        {
            GlStateManager.translate(part.offsetX, part.offsetY, part.offsetZ);
            GlStateManager.translate(part.rotationPointX * unit, part.rotationPointY * unit, part.rotationPointZ * unit);

            if (rotateFirst)
            {
                GlStateManager.rotate(MathUtils.toDeg(part.rotateAngleY), 0F, 1F, 0F);
                GlStateManager.rotate(MathUtils.toDeg(part.rotateAngleX), 1F, 0F, 0F);
                GlStateManager.rotate(MathUtils.toDeg(part.rotateAngleZ), 0F, 0F, 1F);
            }
            else
            {
                GlStateManager.rotate(MathUtils.toDeg(part.rotateAngleZ), 0F, 0F, 1F);
                GlStateManager.rotate(MathUtils.toDeg(part.rotateAngleY), 0F, 1F, 0F);
                GlStateManager.rotate(MathUtils.toDeg(part.rotateAngleX), 1F, 0F, 0F);
            }

            GlStateManager.scale(scale.x, scale.y, scale.z);

            if (pose != null)
            {
                GlStateManager.color(color[0] * pose.color.r, color[1] * pose.color.g, color[2] * pose.color.b, color[3] * pose.color.a);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, MathUtils.lerp(pose.lighting, lightX, 240F), lightY);
            }

            for (ModelBox box : part.cubeList)
            {
                if (context.isPicking())
                {
                    renderPicking(box, unit, context.partLight(part));
                }
                else
                {
                    box.render(net.minecraft.client.renderer.Tessellator.getInstance().getBuffer(), unit);
                }
            }

            if (!rotateFirst && part.childModels != null)
            {
                for (ModelRenderer child : part.childModels)
                {
                    child.render(unit);
                }
            }
        }
        finally
        {
            GlStateManager.popMatrix();
            GlStateManager.color(color[0], color[1], color[2], color[3]);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
        }
    }

    private static void renderPicking(ModelBox box, float unit, int light)
    {
        try
        {
            CustomVertexConsumerProvider.drawLayer(null);

            BufferBuilder buffer = Tessellator.getInstance().getBuffer();

            RenderSystem.setShaderTexture(0, GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D));
            buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);

            for (TexturedQuad quad : (TexturedQuad[]) QUADS.get(box))
            {
                if (quad == null)
                {
                    continue;
                }

                Vec3d first = quad.vertexPositions[0].vector3D.subtract(quad.vertexPositions[1].vector3D);
                Vec3d second = quad.vertexPositions[2].vector3D.subtract(quad.vertexPositions[1].vector3D);
                Vec3d normal = second.crossProduct(first).normalize();

                for (PositionTextureVertex vertex : quad.vertexPositions)
                {
                    buffer.vertex(vertex.vector3D.x * unit, vertex.vector3D.y * unit, vertex.vector3D.z * unit).color(255, 255, 255, 255).texture(vertex.texturePositionX, vertex.texturePositionY).overlay(OverlayTexture.DEFAULT_UV).light(light).normal((float) normal.x, (float) normal.y, (float) normal.z).next();
                }
            }

            Draw.drawBuffer(buffer);
        }
        catch (IllegalAccessException e)
        {
            throw new IllegalStateException("Cannot read mob model geometry", e);
        }
    }
}
