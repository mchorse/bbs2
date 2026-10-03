package mchorse.bbs_mod.forms.renderers;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;
import net.minecraft.client.multiplayer.ClientLevel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.ITickable;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.forms.renderers.mob.MobRenderContext;
import mchorse.bbs_mod.forms.renderers.mob.MobRig;
import mchorse.bbs_mod.forms.renderers.mob.MobRigMatrices;
import mchorse.bbs_mod.forms.renderers.mob.MobRigs;
import mchorse.bbs_mod.forms.renderers.mob.VanillaPose;
import mchorse.bbs_mod.data.MinecraftData;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.BBSNativeDraw;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.utils.colors.Color;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.storage.TagValueInput;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.mixin.LimbAnimatorAccessor;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.PlayerUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public class MobFormRenderer extends FormRenderer<MobForm> implements ITickable
{
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final GameProfile WIDE = new GameProfile(UUID.fromString("b99a2400-28a8-4288-92dc-924beafbf756"), "McHorseYT");
    public static final GameProfile SLIM = new GameProfile(UUID.fromString("e82e37da-2a5e-4925-a032-680bc05596ae"), "Lanostry");

    private final MatrixCache bones = new MatrixCache();

    private Entity entity;
    private ClientLevel lastWorld;
    private boolean invalidData;

    private String lastId = "";
    private String lastNBT = "";
    private boolean lastSlim;

    public float prevHandSwing;
    private float prevYawHead;
    private float prevPitch;

    private static CompoundTag parseEntityData(String id, String nbt) throws CommandSyntaxException
    {
        CompoundTag compound = nbt.isBlank() ? new CompoundTag() : TagParser.parseCompoundFully(nbt).copy();
        Identifier identifier = Identifier.parse(id);
        boolean upgrade = !compound.isEmpty() || !BuiltInRegistries.ENTITY_TYPE.containsKey(identifier);

        compound.putString("id", identifier.toString());

        return upgrade ? MinecraftData.upgrade(compound, References.ENTITY) : compound;
    }

    public static MobRig getRig(MobForm form)
    {
        return FormUtilsClient.getRenderer(form) instanceof MobFormRenderer renderer ? renderer.getRig() : null;
    }

    public MobFormRenderer(MobForm form)
    {
        super(form);
    }

    @Override
    public List<String> getBones()
    {
        MobRig rig = this.getRig();

        return rig == null ? super.getBones() : rig.getGroupKeysInHierarchyOrder();
    }

    public MobRig getRig()
    {
        this.ensureEntity();

        if (this.entity != null && Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(this.entity) instanceof LivingEntityRenderer renderer)
        {
            LivingEntityRenderState state = (LivingEntityRenderState) renderer.createRenderState((LivingEntity) this.entity, 0F);

            return MobRigs.of(VanillaPose.selectModel(renderer, state));
        }

        return null;
    }

    @Override
    protected void updateStencilMap(FormRenderingContext context)
    {
        MobRig rig = this.getRig();

        context.stencilMap.addPicking(this.form, "");

        if (rig != null)
        {
            for (ModelPart part : rig.ordered())
            {
                context.stencilMap.addPicking(this.form, rig.name(part));
            }
        }
    }

    private boolean hasBoundBodyParts()
    {
        for (BodyPart part : this.form.parts.getAllTyped())
        {
            if (!part.bone.get().isEmpty())
            {
                return true;
            }
        }

        return false;
    }

    @Override
    public void renderBodyParts(FormRenderingContext context)
    {
        for (BodyPart part : this.form.parts.getAllTyped())
        {
            Matrix4f matrix = this.bones.get(part.bone.get()).matrix();

            if (matrix == null)
            {
                this.renderBodyPart(part, context);

                continue;
            }

            context.stack.pushPose();
            if (context.world != null)
            {
                context.world.pushPose();
            }

            MatrixStackUtils.multiply(context.stack, matrix);
            if (context.world != null)
            {
                MatrixStackUtils.multiply(context.world, matrix);
            }

            this.renderBodyPart(part, context);

            context.stack.popPose();
            if (context.world != null)
            {
                context.world.popPose();
            }
        }

        this.bones.clear();
    }

    @Override
    public void collectMatrices(IEntity entity, PoseStack stack, MatrixCache matrices, String prefix, float transition)
    {
        this.ensureEntity();

        Matrix4f mm = new Matrix4f();
        Matrix4f oo = new Matrix4f();

        stack.pushPose();
        this.applyTransforms(stack, true, transition);
        oo.set(stack.last().pose());
        stack.popPose();

        stack.pushPose();
        this.applyTransforms(stack, false, transition);
        mm.set(stack.last().pose());

        matrices.put(prefix, mm, oo);

        MatrixCache collected = new MatrixCache();

        MobRigMatrices.evaluate(this.entity, this.getRig(), this.form.pose.get(), transition, collected);

        for (Map.Entry<String, MatrixCacheEntry> entry : collected.entrySet())
        {
            Matrix4f matrix = new Matrix4f();
            Matrix4f o = new Matrix4f();

            stack.pushPose();
            MatrixStackUtils.multiply(stack, entry.getValue().matrix());
            matrix.set(stack.last().pose());
            stack.popPose();

            stack.pushPose();
            MatrixStackUtils.multiply(stack, entry.getValue().origin());
            o.set(stack.last().pose());
            stack.popPose();

            matrices.put(StringUtils.combinePaths(prefix, entry.getKey()), matrix, o);
        }

        for (BodyPart part : this.form.parts.getAllTyped())
        {
            Form form = part.getForm();

            if (form == null)
            {
                continue;
            }

            Matrix4f matrix = collected.get(part.bone.get()).matrix();

            stack.pushPose();

            if (matrix != null)
            {
                MatrixStackUtils.multiply(stack, matrix);
            }

            MatrixStackUtils.applyTransform(stack, part.transform.get());
            FormUtilsClient.getRenderer(form).collectMatrices(part.useTarget.get() ? entity : part.getEntity(), stack, matrices, StringUtils.combinePaths(prefix, String.valueOf(this.form.parts.getAllTyped().indexOf(part))), transition);

            stack.popPose();
        }

        stack.popPose();
    }

    private void ensureEntity()
    {
        String id = this.form.mobID.get();
        String nbt = this.form.mobNBT.get();
        boolean slim = this.form.slim.get();
        ClientLevel world = Minecraft.getInstance().level;

        if (!this.lastId.equals(id) || !this.lastNBT.equals(nbt) || slim != this.lastSlim || world != this.lastWorld)
        {
            this.lastId = id;
            this.lastNBT = nbt;
            this.lastSlim = slim;
            this.lastWorld = world;
            this.entity = null;
            this.invalidData = false;
        }

        if (this.entity != null || this.invalidData || world == null)
        {
            return;
        }

        try
        {
            CompoundTag compound = parseEntityData(id, nbt);
            Identifier identifier = Identifier.parse(compound.getStringOr("id", id));
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(identifier).orElse(null);
            Entity entity = type == null ? null : type.create(world, new EntitySpawnRequest(EntitySpawnReason.LOAD, true));

            if (entity == null && this.form.isPlayer())
            {
                entity = new RemotePlayer(world, slim ? SLIM : WIDE);
                entity.getEntityData().set(PlayerUtils.ProtectedAccess.getModelParts(), (byte) 0b1111111);
            }

            if (entity == null)
            {
                throw new IllegalArgumentException("Unknown or unavailable entity type " + identifier);
            }

            entity.setId(-1);

            ProblemReporter.Collector problems = new ProblemReporter.Collector();

            entity.load(TagValueInput.create(problems, entity.registryAccess(), compound));

            if (!problems.isEmpty())
            {
                throw new IllegalArgumentException(problems.getReport());
            }

            entity.noPhysics = true;
            this.entity = entity;
        }
        catch (CommandSyntaxException | RuntimeException e)
        {
            this.invalidData = true;
            LOGGER.warn("Cannot load mob form {}", id, e);
        }
    }

    @Override
    protected void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        this.ensureEntity();

        if (this.entity == null)
        {
            return;
        }

        context.batcher.flush();

        PoseStack stack = context.batcher.getPoseStack();
        Matrix4f matrix = ModelFormRenderer.getUIMatrix(context, x1, y1, x2, y2);
        float scale = this.form.uiScale.get() * Math.min(1.8F / Math.max(this.entity.getBbWidth(), this.entity.getBbHeight()), 1F);

        stack.pushPose();

        try
        {
            this.applyTransforms(matrix, context.getTransition());
            MatrixStackUtils.multiply(stack, matrix);
            stack.scale(scale, scale, scale);

            if (!this.form.mobID.get().equals("minecraft:ender_dragon"))
            {
                stack.rotate(Axis.YP.rotation(MathUtils.PI));
            }

            stack.last().normal().getScale(Vectors.EMPTY_3F);
            stack.last().normal().scale(1F / Vectors.EMPTY_3F.x, -1F / Vectors.EMPTY_3F.y, 1F / Vectors.EMPTY_3F.z);
            this.submitMob(stack, context.getTransition(), LightCoordsUtil.pack(15, 0), -1, false, true);
        }
        finally
        {
            stack.popPose();
        }
    }

    @Override
    protected void render3D(FormRenderingContext context)
    {
        this.ensureEntity();

        if (this.entity == null)
        {
            return;
        }

        if (this.entity instanceof LivingEntity livingEntity)
        {
            this.applyHandSwing(context.entity, livingEntity);
            livingEntity.hurtTime = (context.overlay >> 16 & 65535) != 10 ? 100 : 0;
        }

        context.stack.pushPose();

        if (context.world != null)
        {
            context.world.pushPose();
        }

        try
        {
            if (this.form.mobID.get().equals("minecraft:ender_dragon"))
            {
                context.stack.rotate(Axis.YP.rotation(MathUtils.PI));

                if (context.world != null)
                {
                    context.world.rotate(Axis.YP.rotation(MathUtils.PI));
                }
            }

            this.bones.clear();

            if (this.hasBoundBodyParts())
            {
                MobRigMatrices.evaluate(this.entity, this.getRig(), this.form.pose.get(), context.getTransition(), this.bones);
            }

            this.submitMob(context.stack, context.getTransition(), context.light, context.isPicking() ? context.getPickingIndex() : -1, context.isPicking() && context.stencilMap.increment, context.ui);
        }
        finally
        {
            context.stack.popPose();

            if (context.world != null)
            {
                context.world.popPose();
            }
        }
    }

    private void submitMob(PoseStack stack, float transition, int light, int target, boolean increment, boolean ui)
    {
        Minecraft minecraft = Minecraft.getInstance();
        EntityRenderDispatcher dispatcher = minecraft.getEntityRenderDispatcher();
        EntityRenderState state = dispatcher.extractEntity(this.entity, transition);
        MobRig rig = null;
        GpuTextureView sourceTexture = null;

        if (state instanceof LivingEntityRenderState living && dispatcher.getRenderer(state) instanceof LivingEntityRenderer renderer)
        {
            EntityModel<?> model = VanillaPose.selectModel(renderer, living);

            rig = MobRigs.of(model);

            if (this.form.texture.get() != null)
            {
                sourceTexture = minecraft.getTextureManager().getTexture(renderer.getTextureLocation(living)).getTextureView();
            }
        }

        state.lightCoords = light;

        if (this.form.isPlayer())
        {
            state.nameTag = null;
            state.scoreText = null;
        }

        if (ui || target >= 0)
        {
            state.shadowPieces.clear();
        }

        BBSRenderContext render = BBSRenderContext.current();
        CameraRenderState camera = new CameraRenderState();
        MobRig capturedRig = rig;
        mchorse.bbs_mod.utils.pose.Pose pose = this.form.pose.get().copy();
        Link link = this.form.texture.get();
        Texture texture = link == null ? null : BBSModClient.getTextures().getTexture(link);
        TextureViewAndSampler skin = texture == null ? null : new TextureViewAndSampler(texture.getTextureView(), texture.getSampler());
        BBSNativeDraw.Settings settings = new BBSNativeDraw.Settings(() -> MobRenderContext.push(state, capturedRig, pose, target >= 0, increment), target >= 0, skin, sourceTexture);

        camera.orientation.setFromNormalized(render.getInverseViewRotation());
        float radius = Math.max(state.boundingBoxWidth, state.boundingBoxHeight * 0.5F);

        render.includeBounds(stack, -radius, -radius * 0.25F, -radius, radius, state.boundingBoxHeight + radius * 0.25F, radius);
        render.captureNative(stack, (matrices, collector) -> dispatcher.submit(state, camera, 0D, 0D, 0D, matrices, collector), Color.white(), target, settings);
    }

    @Override
    public void tick(IEntity entity)
    {
        this.ensureEntity();

        if (this.entity != null)
        {
            this.entity.tick();

            this.entity.xRotO = this.prevPitch;
            this.entity.yRotO = 0F;

            if (this.entity instanceof LivingEntity livingEntity)
            {
                livingEntity.yHeadRotO = this.prevYawHead;
                livingEntity.yBodyRotO = 0F;

                /* Limb swing is so ugly */
                if (livingEntity.walkAnimation instanceof LimbAnimatorAccessor a && entity.getLimbAnimator() instanceof LimbAnimatorAccessor b)
                {
                    a.setSpeedOld(b.getSpeedOld());
                    a.setSpeed(b.getSpeed());
                    a.setPosition(b.getPosition());
                }

                this.applyHandSwing(entity, livingEntity);
            }

            this.entity.setYRot(0F);
            this.entity.setYHeadRot(entity.getHeadYaw() - entity.getBodyYaw());
            this.entity.setXRot(entity.getPitch());
            this.entity.setYBodyRot(0F);

            this.entity.setPosRaw(entity.getX(), entity.getY(), entity.getZ());
            this.entity.setOnGround(entity.isOnGround());
            this.entity.setShiftKeyDown(entity.isSneaking());
            this.entity.setSprinting(entity.isSprinting());
            this.entity.setPose(entity.isSneaking() ? Pose.CROUCHING : Pose.STANDING);
            if (this.entity instanceof LivingEntity living)
            {
                for (EquipmentSlot slot : EquipmentSlot.values())
                {
                    living.setItemSlot(slot, entity.getEquipmentStack(slot));
                }
            }
            this.entity.tickCount = entity.getAge();
            this.entity.noPhysics = true;

            this.prevYawHead = entity.getHeadYaw() - entity.getBodyYaw();
            this.prevPitch = entity.getPitch();
        }
    }

    private void applyHandSwing(IEntity entity, LivingEntity livingEntity)
    {
        float handSwingProgress = entity.getHandSwingProgress(0F);

        if (handSwingProgress < this.prevHandSwing)
        {
            this.prevHandSwing = 0;
        }

        if (handSwingProgress > 0 && this.prevHandSwing == 0)
        {
            livingEntity.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
        }

        this.prevHandSwing = handSwingProgress;
    }
}
