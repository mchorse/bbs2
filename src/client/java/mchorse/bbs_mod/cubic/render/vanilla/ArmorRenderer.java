package mchorse.bbs_mod.cubic.render.vanilla;

import com.google.common.collect.Maps;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import mchorse.bbs_mod.cubic.model.ArmorType;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import net.minecraft.client.model.ElytraModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.DyeableArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.phys.Vec3;
import java.util.Map;

public class ArmorRenderer
{
    private static final Identifier ELYTRA_TEXTURE = Identifier.parse("textures/entity/elytra.png");
    private static final Map<String, Identifier> ARMOR_TEXTURE_CACHE = Maps.newHashMap();
    private final HumanoidModel innerModel;
    private final HumanoidModel outerModel;
    private final ElytraModel<LivingEntity> elytra;
    private final ModelPart elytraLeftWing;
    private final ModelPart elytraRightWing;
    private final TextureAtlas armorTrimsAtlas;

    public ArmorRenderer(HumanoidModel innerModel, HumanoidModel outerModel, ModelPart elytraRoot, ModelManager bakery)
    {
        this.innerModel = innerModel;
        this.outerModel = outerModel;
        this.elytra = new ElytraModel<>(elytraRoot);
        this.elytra.young = false;
        this.elytraLeftWing = elytraRoot.getChild("left_wing");
        this.elytraRightWing = elytraRoot.getChild("right_wing");
        this.armorTrimsAtlas = bakery.getAtlas(Sheets.ARMOR_TRIMS_SHEET);
    }

    public void renderArmorSlot(PoseStack matrices, MultiBufferSource vertexConsumers, IEntity entity, EquipmentSlot armorSlot, ArmorType type, int light)
    {
        ItemStack itemStack = entity.getEquipmentStack(armorSlot);

        if (type == ArmorType.CHEST && itemStack.is(Items.ELYTRA))
        {
            this.renderElytra(matrices, vertexConsumers, entity, itemStack, light);

            return;
        }

        Item item = itemStack.getItem();

        if (item instanceof ArmorItem armorItem)
        {
            if (armorItem.getEquipmentSlot() == armorSlot)
            {
                boolean innerModel = this.usesInnerModel(armorSlot);
                HumanoidModel bipedModel = this.getModel(armorSlot);
                ModelPart part = this.getPart(bipedModel, type);

                bipedModel.setAllVisible(true);

                part.x = part.y = part.z = 0F;
                part.xRot = part.yRot = part.zRot = 0F;
                part.xScale = part.yScale = part.zScale = 1F;

                if (armorItem instanceof DyeableArmorItem dyeableArmorItem)
                {
                    int color = dyeableArmorItem.getColor(itemStack);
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

                ArmorTrim.getTrim(entity.getWorld().registryAccess(), itemStack, true).ifPresent((trim) ->
                {
                    this.renderTrim(part, armorItem.getMaterial(), matrices, vertexConsumers, light, trim, innerModel);
                });

                if (itemStack.hasFoil())
                {
                    this.renderGlint(part, matrices, vertexConsumers, light);
                }
            }
        }
    }

    private ModelPart getPart(HumanoidModel bipedModel, ArmorType type)
    {
        return switch (type)
        {
            case HELMET -> bipedModel.head;
            case CHEST, LEGGINGS -> bipedModel.body;
            case LEFT_ARM -> bipedModel.leftArm;
            case RIGHT_ARM -> bipedModel.rightArm;
            case LEFT_LEG, LEFT_BOOT -> bipedModel.leftLeg;
            case RIGHT_LEG, RIGHT_BOOT -> bipedModel.rightLeg;
        };
    }

    private void renderElytra(PoseStack matrices, MultiBufferSource vertexConsumers, IEntity entity, ItemStack itemStack, int light)
    {
        Identifier texture = this.getElytraTexture(entity);
        VertexConsumer vertexConsumer = ItemRenderer.getArmorFoilBuffer(vertexConsumers, RenderType.armorCutoutNoCull(texture), false, itemStack.hasFoil());

        matrices.pushPose();
        matrices.translate(0F, 0F, 0.125F);
        this.animateElytra(entity);
        this.elytra.renderToBuffer(matrices, vertexConsumer, light, OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
        matrices.popPose();
    }

    private Identifier getElytraTexture(IEntity entity)
    {
        if (entity instanceof MCEntity mc && mc.getMcEntity() instanceof AbstractClientPlayer player)
        {
            PlayerSkin textures = player.getSkin();

            if (textures.elytraTexture() != null)
            {
                return textures.elytraTexture();
            }

            if (textures.capeTexture() != null && player.isModelPartShown(PlayerModelPart.CAPE))
            {
                return textures.capeTexture();
            }
        }

        return ELYTRA_TEXTURE;
    }

    /**
     * Wing pose from {@code ElytraEntityModel.setAngles}. Live players keep
     * vanilla's elytraPitch/Yaw/Roll lerp; film stubs apply the pose at the frame.
     */
    private void animateElytra(IEntity entity)
    {
        if (entity instanceof MCEntity mc && mc.getMcEntity() instanceof LivingEntity living)
        {
            this.elytra.setupAnim(living, 0F, 0F, 0F, 0F, 0F);

            return;
        }

        float pitch = 0.2617994F;
        float roll = -0.2617994F;
        float pivotY = 0F;
        float yaw = 0F;

        if (entity.isFallFlying())
        {
            float dive = 1F;
            Vec3 velocity = entity.getVelocity();

            if (velocity.y < 0)
            {
                Vec3 dir = velocity.normalize();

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

        this.elytraLeftWing.y = pivotY;
        this.elytraLeftWing.xRot = pitch;
        this.elytraLeftWing.yRot = yaw;
        this.elytraLeftWing.zRot = roll;
        this.elytraRightWing.y = pivotY;
        this.elytraRightWing.xRot = pitch;
        this.elytraRightWing.yRot = -yaw;
        this.elytraRightWing.zRot = -roll;
    }

    private void renderArmorParts(ModelPart part, PoseStack matrices, MultiBufferSource vertexConsumers, int light, ArmorItem item, boolean secondTextureLayer, float red, float green, float blue, String overlay)
    {
        VertexConsumer vertexConsumer = vertexConsumers.getBuffer(RenderType.armorCutoutNoCull(this.getArmorTexture(item, secondTextureLayer, overlay)));

        part.render(matrices, vertexConsumer, light, OverlayTexture.NO_OVERLAY, red, green, blue, 1F);
    }

    private void renderTrim(ModelPart part, ArmorMaterial material, PoseStack matrices, MultiBufferSource vertexConsumers, int light, ArmorTrim trim, boolean leggings)
    {
        TextureAtlasSprite sprite = this.armorTrimsAtlas.getSprite(leggings ? trim.innerTexture(material) : trim.outerTexture(material));
        VertexConsumer vertexConsumer = sprite.wrap(vertexConsumers.getBuffer(Sheets.armorTrimsSheet(trim.pattern().value().decal())));

        part.render(matrices, vertexConsumer, light, OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
    }

    private void renderGlint(ModelPart part, PoseStack matrices, MultiBufferSource vertexConsumers, int light)
    {
        part.render(matrices, vertexConsumers.getBuffer(RenderType.armorEntityGlint()), light, OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
    }

    private HumanoidModel getModel(EquipmentSlot slot)
    {
        return this.usesInnerModel(slot) ? this.innerModel : this.outerModel;
    }

    private boolean usesInnerModel(EquipmentSlot slot)
    {
        return slot == EquipmentSlot.LEGS;
    }

    private Identifier getArmorTexture(ArmorItem item, boolean secondLayer, String overlay)
    {
        String materialName = item.getMaterial().getName();
        String id = "textures/models/armor/" + materialName + "_layer_" + (secondLayer ? 2 : 1) + (overlay == null ? "" : "_" + overlay) + ".png";

        return ARMOR_TEXTURE_CACHE.computeIfAbsent(id, Identifier::parse);
    }
}