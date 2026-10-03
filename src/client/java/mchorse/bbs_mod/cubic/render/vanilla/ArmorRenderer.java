package mchorse.bbs_mod.cubic.render.vanilla;

import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.cubic.model.ArmorType;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.object.equipment.ElytraModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.Map;

public class ArmorRenderer
{
    private final Map<ArmorType, ArmorPartModel> parts = new EnumMap<>(ArmorType.class);
    private final ElytraModel elytra;
    private final EquipmentLayerRenderer renderer;
    private final EquipmentAssetManager assets;

    private static ModelPart getPart(HumanoidModel<?> model, ArmorType type)
    {
        return switch (type)
        {
            case HELMET -> model.head;
            case CHEST, LEGGINGS -> model.body;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_ARM -> model.rightArm;
            case LEFT_LEG, LEFT_BOOT -> model.leftLeg;
            case RIGHT_LEG, RIGHT_BOOT -> model.rightLeg;
        };
    }

    private static Identifier getElytraTexture(IEntity entity)
    {
        if (entity instanceof MCEntity mc && mc.getMcEntity() instanceof AbstractClientPlayer player)
        {
            PlayerSkin skin = player.getSkin();

            if (skin.elytra() != null)
            {
                return skin.elytra().texturePath();
            }

            if (skin.cape() != null && player.isModelPartShown(PlayerModelPart.CAPE))
            {
                return skin.cape().texturePath();
            }
        }

        return null;
    }

    private static HumanoidRenderState elytraState(IEntity entity)
    {
        HumanoidRenderState state = new HumanoidRenderState();

        state.isCrouching = entity.isSneaking();

        if (entity instanceof MCEntity mc && mc.getMcEntity() instanceof LivingEntity living)
        {
            state.elytraRotX = living.elytraAnimationState.getRotX(1F);
            state.elytraRotY = living.elytraAnimationState.getRotY(1F);
            state.elytraRotZ = living.elytraAnimationState.getRotZ(1F);

            return state;
        }

        state.elytraRotX = 0.2617994F;
        state.elytraRotZ = -0.2617994F;

        if (entity.isFallFlying())
        {
            float dive = 1F;
            Vec3 velocity = entity.getVelocity();

            if (velocity.y < 0)
            {
                dive = 1F - (float) Math.pow(-velocity.normalize().y, 1.5);
            }

            state.elytraRotX = dive * 0.34906584F + (1F - dive) * state.elytraRotX;
            state.elytraRotZ = dive * -1.5707964F + (1F - dive) * state.elytraRotZ;
            state.isCrouching = false;
        }
        else if (state.isCrouching)
        {
            state.elytraRotX = 0.6981317F;
            state.elytraRotY = 0.08726646F;
            state.elytraRotZ = -0.7853982F;
        }

        return state;
    }

    public ArmorRenderer(EntityRendererProvider.Context context)
    {
        ArmorModelSet<HumanoidModel<HumanoidRenderState>> models = ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), HumanoidModel::new);

        for (ArmorType type : ArmorType.values())
        {
            this.parts.put(type, new ArmorPartModel(getPart(models.get(type.slot), type)));
        }

        this.elytra = new ElytraModel(context.bakeLayer(ModelLayers.ELYTRA));
        this.renderer = context.getEquipmentRenderer();
        this.assets = context.getEquipmentAssets();
    }

    public void renderArmorSlot(PoseStack matrices, IEntity entity, EquipmentSlot slot, ArmorType type, int light)
    {
        ItemStack equipped = entity.getEquipmentStack(slot);

        if (equipped == null || equipped.isEmpty())
        {
            return;
        }

        ItemStack item = equipped.copy();
        Equippable equippable = item.get(DataComponents.EQUIPPABLE);

        if (equippable == null || equippable.slot() != slot || equippable.assetId().isEmpty())
        {
            return;
        }

        ResourceKey<EquipmentAsset> asset = equippable.assetId().get();
        EquipmentClientInfo.LayerType layer = slot == EquipmentSlot.LEGS ? EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS : EquipmentClientInfo.LayerType.HUMANOID;
        ArmorPartModel model = this.parts.get(type);
        BBSRenderContext render = BBSRenderContext.current();

        render.captureNative(matrices, (pose, collector) -> this.renderer.renderLayers(layer, asset, model, null, item, pose, collector, light, 0), Color.white(), -1);

        if (type == ArmorType.CHEST && !this.assets.get(asset).getLayers(EquipmentClientInfo.LayerType.WINGS).isEmpty())
        {
            HumanoidRenderState state = elytraState(entity);
            Identifier texture = getElytraTexture(entity);

            matrices.pushPose();

            try
            {
                matrices.translate(0F, 0F, 0.125F);
                render.captureNative(matrices, (pose, collector) -> this.renderer.renderLayers(EquipmentClientInfo.LayerType.WINGS, asset, this.elytra, state, item, pose, collector, light, texture, 0, 0), Color.white(), -1);
            }
            finally
            {
                matrices.popPose();
            }
        }
    }

    private static class ArmorPartModel extends Model<Void>
    {
        private ArmorPartModel(ModelPart root)
        {
            super(root, RenderTypes::armorCutoutNoCull);
        }

        @Override
        public void setupAnim(Void state)
        {
            super.setupAnim(state);

            this.root.x = this.root.y = this.root.z = 0F;
            this.root.xRot = this.root.yRot = this.root.zRot = 0F;
            this.root.xScale = this.root.yScale = this.root.zScale = 1F;
            this.root.visible = true;
        }
    }
}
