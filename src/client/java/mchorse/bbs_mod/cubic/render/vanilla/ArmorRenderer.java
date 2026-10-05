package mchorse.bbs_mod.cubic.render.vanilla;

import mchorse.bbs_mod.graphics.LegacyRenderUtils;
import mchorse.bbs_mod.graphics.LightmapTextureManager;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.client.RecordingClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.opengl.GL11;
import com.google.common.collect.Maps;
import mchorse.bbs_mod.cubic.model.ArmorType;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.entity.AbstractClientPlayer;
import mchorse.bbs_mod.graphics.OverlayTexture;
import mchorse.bbs_mod.graphics.RenderLayer;
import mchorse.bbs_mod.graphics.vertex.VertexConsumer;
import mchorse.bbs_mod.graphics.vertex.VertexConsumerProvider;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelElytra;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.ModelManager;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import mchorse.bbs_mod.graphics.MatrixStack;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemArmor.ArmorMaterial;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;

import java.util.Map;

public class ArmorRenderer
{
    private static final ResourceLocation ELYTRA_TEXTURE = new ResourceLocation("textures/entity/elytra.png");
    private static final Map<String, ResourceLocation> ARMOR_TEXTURE_CACHE = Maps.newHashMap();
    private final ModelBiped innerModel = new ModelBiped(0.5F);
    private final ModelBiped outerModel = new ModelBiped(1F);
    private final ModelElytra elytra = new ModelElytra();
    private final ModelRenderer elytraLeftWing;
    private final ModelRenderer elytraRightWing;

    private static void setupArmorState()
    {
        LightmapTextureManager.INSTANCE.enable();
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.depthMask(true);
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.enableBlend();
        RenderSystem.defaultBlendFunc();
        GlStateManager.disableCull();
        GlStateManager.enableNormalize();
    }

    public ArmorRenderer()
    {
        this.elytraLeftWing = ReflectionHelper.getPrivateValue(ModelElytra.class, this.elytra, "leftWing", "field_187061_b");
        this.elytraRightWing = ReflectionHelper.getPrivateValue(ModelElytra.class, this.elytra, "rightWing", "field_187060_a");
    }

    public void renderArmorSlot(MatrixStack matrices, VertexConsumerProvider vertexConsumers, IEntity entity, EntityEquipmentSlot armorSlot, ArmorType type, int light)
    {
        ItemStack itemStack = entity.getEquipmentStack(armorSlot);

        if (itemStack == null || itemStack.isEmpty())
        {
            return;
        }

        if (type == ArmorType.CHEST && itemStack.getItem() == Items.ELYTRA)
        {
            this.renderElytra(matrices, vertexConsumers, entity, itemStack, light);

            return;
        }

        Item item = itemStack.getItem();

        if (item instanceof ItemArmor armorItem)
        {
            if (armorItem.armorType == armorSlot)
            {
                boolean innerModel = this.usesInnerModel(armorSlot);
                ModelBiped bipedModel = this.getModel(armorSlot);
                ModelRenderer part = this.getPart(bipedModel, type);

                bipedModel.setVisible(true);

                part.rotationPointX = part.rotationPointY = part.rotationPointZ = 0F;
                part.rotateAngleX = part.rotateAngleY = part.rotateAngleZ = 0F;

                if (armorItem.getArmorMaterial() == ItemArmor.ArmorMaterial.LEATHER)
                {
                    int color = armorItem.getColor(itemStack);
                    float r = (float)(color >> 16 & 255) / 255.0F;
                    float g = (float)(color >> 8 & 255) / 255.0F;
                    float b = (float)(color & 255) / 255.0F;

                    this.renderArmorParts(part, matrices, vertexConsumers, light, armorItem, innerModel, r, g, b, null);
                    this.renderArmorParts(part, matrices, vertexConsumers, light, armorItem, innerModel, 1F, 1F, 1F, "overlay");
                }
                else
                {
                    this.renderArmorParts(part, matrices, vertexConsumers, light, armorItem, innerModel, 1F, 1F, 1F, null);
                }

                if (itemStack.hasEffect())
                {
                    this.renderGlint(part, matrices, vertexConsumers, light);
                }
            }
        }
    }

    private ModelRenderer getPart(ModelBiped bipedModel, ArmorType type)
    {
        return switch (type)
        {
            case HELMET -> bipedModel.bipedHead;
            case CHEST, LEGGINGS -> bipedModel.bipedBody;
            case LEFT_ARM -> bipedModel.bipedLeftArm;
            case RIGHT_ARM -> bipedModel.bipedRightArm;
            case LEFT_LEG, LEFT_BOOT -> bipedModel.bipedLeftLeg;
            case RIGHT_LEG, RIGHT_BOOT -> bipedModel.bipedRightLeg;
        };
    }

    private void renderElytra(MatrixStack matrices, VertexConsumerProvider vertexConsumers, IEntity entity, ItemStack itemStack, int light)
    {
        ResourceLocation texture = this.getElytraTexture(entity);
        matrices.push();

        try
        {
            matrices.translate(0F, 0F, 0.125F);
            this.animateElytra(entity);
            LegacyRenderUtils.render(matrices, light, () ->
            {
                setupArmorState();
                Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
                GlStateManager.color(1F, 1F, 1F, 1F);
                this.elytraLeftWing.render(1F / 16F);
                this.elytraRightWing.render(1F / 16F);
            });

            if (itemStack.hasEffect())
            {
                this.renderGlint(this.elytraLeftWing, matrices, vertexConsumers, light);
                this.renderGlint(this.elytraRightWing, matrices, vertexConsumers, light);
            }
        }
        finally
        {
            matrices.pop();
        }
    }

    private ResourceLocation getElytraTexture(IEntity entity)
    {
        if (entity instanceof MCEntity mc && mc.getMcEntity() instanceof AbstractClientPlayer player)
        {
            if (player.isPlayerInfoSet() && player.getLocationElytra() != null)
            {
                return player.getLocationElytra();
            }

            if (player.hasPlayerInfo() && player.getLocationCape() != null && player.isWearing(EnumPlayerModelParts.CAPE))
            {
                return player.getLocationCape();
            }
        }

        return ELYTRA_TEXTURE;
    }

    /**
     * Wing pose from {@code ModelElytra.setAngles}. Live players keep
     * vanilla's elytraPitch/Yaw/Roll lerp; film stubs apply the pose at the frame.
     */
    private void animateElytra(IEntity entity)
    {
        if (entity instanceof MCEntity mc && mc.getMcEntity() instanceof EntityLivingBase living)
        {
            this.elytra.setRotationAngles(0F, 0F, 0F, 0F, 0F, 1F / 16F, living);

            return;
        }

        float pitch = 0.2617994F;
        float roll = -0.2617994F;
        float pivotY = 0F;
        float yaw = 0F;

        if (entity.isFallFlying())
        {
            float dive = 1F;
            Vec3d velocity = entity.getVelocity();

            if (velocity.y < 0)
            {
                Vec3d dir = velocity.normalize();

                dive = 1F - (float) Math.pow(-dir.y, 1.5);
            }

            pitch = dive * 0.34906584F + (1F - dive) * pitch;
            roll = dive * -1.5707964F + (1F - dive) * roll;
        }
        else if (entity.isSneaking())
        {
            pitch = 0.6981317F;
            roll = -0.7853982F;
            pivotY = 3F;
            yaw = 0.08726646F;
        }

        this.elytraLeftWing.rotationPointY = pivotY;
        this.elytraLeftWing.rotateAngleX = pitch;
        this.elytraLeftWing.rotateAngleY = yaw;
        this.elytraLeftWing.rotateAngleZ = roll;
        this.elytraRightWing.rotationPointY = pivotY;
        this.elytraRightWing.rotateAngleX = pitch;
        this.elytraRightWing.rotateAngleY = -yaw;
        this.elytraRightWing.rotateAngleZ = -roll;
    }

    private void renderArmorParts(ModelRenderer part, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, ItemArmor item, boolean secondTextureLayer, float red, float green, float blue, String overlay)
    {
        LegacyRenderUtils.render(matrices, light, () ->
        {
            setupArmorState();
            Minecraft.getMinecraft().getTextureManager().bindTexture(this.getArmorTexture(item, secondTextureLayer, overlay));
            GlStateManager.color(red, green, blue, 1F);
            part.render(1F / 16F);
        });
    }

    private void renderGlint(ModelRenderer part, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light)
    {
        LegacyRenderUtils.render(matrices, light, () ->
        {
            setupArmorState();
            Minecraft.getMinecraft().getTextureManager().bindTexture(new ResourceLocation("textures/misc/enchanted_item_glint.png"));
            GlStateManager.enableBlend();
            GlStateManager.depthFunc(GL11.GL_EQUAL);
            GlStateManager.depthMask(false);
            GlStateManager.blendFunc(GL11.GL_SRC_COLOR, GL11.GL_ONE);
            GlStateManager.disableLighting();

            float time = (RecordingClock.getTime() % 300000L) / 1000F;

            for (int pass = 0; pass < 2; pass++)
            {
                GlStateManager.color(0.38F, 0.19F, 0.608F, 1F);
                GlStateManager.matrixMode(GL11.GL_TEXTURE);
                GlStateManager.pushMatrix();

                try
                {
                    GlStateManager.loadIdentity();
                    GlStateManager.scale(1F / 3F, 1F / 3F, 1F / 3F);
                    GlStateManager.rotate(30F - pass * 60F, 0F, 0F, 1F);
                    GlStateManager.translate(0F, time * (0.001F + pass * 0.003F) * 20F, 0F);
                    GlStateManager.matrixMode(GL11.GL_MODELVIEW);
                    part.render(1F / 16F);
                }
                finally
                {
                    GlStateManager.matrixMode(GL11.GL_TEXTURE);
                    GlStateManager.popMatrix();
                    GlStateManager.matrixMode(GL11.GL_MODELVIEW);
                }
            }
        });
    }

    private ModelBiped getModel(EntityEquipmentSlot slot)
    {
        return this.usesInnerModel(slot) ? this.innerModel : this.outerModel;
    }

    private boolean usesInnerModel(EntityEquipmentSlot slot)
    {
        return slot == EntityEquipmentSlot.LEGS;
    }

    private ResourceLocation getArmorTexture(ItemArmor item, boolean secondLayer, String overlay)
    {
        String materialName = item.getArmorMaterial().getName();
        String id = "textures/models/armor/" + materialName + "_layer_" + (secondLayer ? 2 : 1) + (overlay == null ? "" : "_" + overlay) + ".png";

        return ARMOR_TEXTURE_CACHE.computeIfAbsent(id, ResourceLocation::new);
    }
}
