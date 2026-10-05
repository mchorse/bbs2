package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.utils.IdentifierUtils;

import com.mojang.authlib.GameProfile;
import mchorse.bbs_mod.graphics.RenderSystem;
import com.mojang.brigadier.StringReader;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.ITickable;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.forms.renderers.mob.MobPickerVertexConsumer;
import mchorse.bbs_mod.forms.renderers.mob.MobRenderContext;
import mchorse.bbs_mod.forms.renderers.mob.MobRig;
import mchorse.bbs_mod.forms.renderers.mob.MobRigMatrices;
import mchorse.bbs_mod.forms.renderers.mob.MobRigs;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.PlayerUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import mchorse.bbs_mod.graphics.LightmapTextureManager;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import mchorse.bbs_mod.graphics.MatrixStack;
import net.minecraft.entity.Entity;
import mchorse.bbs_mod.forms.entities.EntityPose;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.entity.EntityList;
import mchorse.bbs_mod.graphics.LegacyRenderUtils;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import mchorse.bbs_mod.graphics.RotationAxis;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public class MobFormRenderer extends FormRenderer<MobForm> implements ITickable
{
    public static final GameProfile WIDE = new GameProfile(UUID.fromString("b99a2400-28a8-4288-92dc-924beafbf756"), "McHorseYT");
    public static final GameProfile SLIM = new GameProfile(UUID.fromString("e82e37da-2a5e-4925-a032-680bc05596ae"), "Lanostry");

    private final MatrixCache bones = new MatrixCache();

    private Entity entity;

    private String lastId = "";
    private String lastNBT = "";
    private boolean lastSlim;

    public float prevHandSwing;
    private float prevYawHead;
    private float prevPitch;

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

        if (this.entity != null && Minecraft.getMinecraft().getRenderManager().getEntityRenderObject(this.entity) instanceof RenderLivingBase renderer)
        {
            return MobRigs.of(renderer.getMainModel());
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
            for (ModelRenderer part : rig.ordered())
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

            context.stack.push();
            if (context.world != null)
            {
                context.world.push();
            }

            MatrixStackUtils.multiply(context.stack, matrix);
            if (context.world != null)
            {
                MatrixStackUtils.multiply(context.world, matrix);
            }

            this.renderBodyPart(part, context);

            context.stack.pop();
            if (context.world != null)
            {
                context.world.pop();
            }
        }

        this.bones.clear();
    }

    @Override
    public void collectMatrices(IEntity entity, MatrixStack stack, MatrixCache matrices, String prefix, float transition)
    {
        this.ensureEntity();

        Matrix4f mm = new Matrix4f();
        Matrix4f oo = new Matrix4f();

        stack.push();
        this.applyTransforms(stack, true, transition);
        oo.set(stack.peek().getPositionMatrix());
        stack.pop();

        stack.push();
        this.applyTransforms(stack, false, transition);
        mm.set(stack.peek().getPositionMatrix());

        matrices.put(prefix, mm, oo);

        MatrixCache collected = new MatrixCache();

        MobRigMatrices.evaluate(this.entity, this.getRig(), this.form.pose.get(), transition, collected);

        for (Map.Entry<String, MatrixCacheEntry> entry : collected.entrySet())
        {
            Matrix4f matrix = new Matrix4f();
            Matrix4f o = new Matrix4f();

            stack.push();
            MatrixStackUtils.multiply(stack, entry.getValue().matrix());
            matrix.set(stack.peek().getPositionMatrix());
            stack.pop();

            stack.push();
            MatrixStackUtils.multiply(stack, entry.getValue().origin());
            o.set(stack.peek().getPositionMatrix());
            stack.pop();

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

            stack.push();

            if (matrix != null)
            {
                MatrixStackUtils.multiply(stack, matrix);
            }

            MatrixStackUtils.applyTransform(stack, part.transform.get());
            FormUtilsClient.getRenderer(form).collectMatrices(part.useTarget.get() ? entity : part.getEntity(), stack, matrices, StringUtils.combinePaths(prefix, String.valueOf(this.form.parts.getAllTyped().indexOf(part))), transition);

            stack.pop();
        }

        stack.pop();
    }

    private void bindTexture()
    {
        Link link = this.form.texture.get();

        if (link != null)
        {
            BBSModClient.getTextures().bindTexture(link);
        }
    }

    private void ensureEntity()
    {
        String id = this.form.mobID.get();
        String nbt = this.form.mobNBT.get();
        boolean slim = this.form.slim.get();

        if (!this.lastId.equals(id) || !this.lastNBT.equals(nbt) || slim != this.lastSlim)
        {
            this.lastId = id;
            this.lastNBT = nbt;
            this.lastSlim = slim;
            this.entity = null;
        }

        if (this.entity != null)
        {
            return;
        }

        NBTTagCompound compound = new NBTTagCompound();

        try
        {
            compound = JsonToNBT.getTagFromJson(nbt);
        }
        catch (Exception e)
        {}

        ResourceLocation identifier = IdentifierUtils.parse(id);

        if (identifier == null || Minecraft.getMinecraft().world == null)
        {
            return;
        }

        this.entity = EntityList.createEntityByIDFromName(identifier, Minecraft.getMinecraft().world);

        if (this.entity == null && this.form.isPlayer())
        {
            this.entity = new EntityOtherPlayerMP(Minecraft.getMinecraft().world, slim ? SLIM : WIDE);
            this.entity.getDataManager().set(PlayerUtils.ProtectedAccess.getModelParts(), (byte) 0b1111111);
        }

        if (this.entity != null)
        {
            compound.setString("id", id);
            this.entity.readFromNBT(compound);
            this.entity.noClip = true;
        }
    }

    @Override
    protected void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        this.ensureEntity();

        if (this.entity != null)
        {
            MatrixStack stack = context.batcher.getContext().getMatrices();

            stack.push();

            Matrix4f uiMatrix = ModelFormRenderer.getUIMatrix(context, x1, y1, x2, y2);
            CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();
            float scale = this.form.uiScale.get();
            float width = this.entity.width;
            float height = this.entity.height;

            scale = scale * Math.min(1.8F / Math.max(width, height), 1F);

            this.applyTransforms(uiMatrix, context.getTransition());
            MatrixStackUtils.multiply(stack, uiMatrix);
            stack.scale(scale, scale, scale);

            if (!this.form.mobID.get().equals("minecraft:ender_dragon"))
            {
                stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
            }

            stack.peek().getNormalMatrix().getScale(Vectors.EMPTY_3F);
            stack.peek().getNormalMatrix().scale(1F / Vectors.EMPTY_3F.x, -1F / Vectors.EMPTY_3F.y, 1F / Vectors.EMPTY_3F.z);

            BooleanHolder first = new BooleanHolder();

            CustomVertexConsumerProvider.hijackVertexFormat((layer) ->
            {
                if (!first.bool)
                {
                    this.bindTexture();

                    first.bool = true;
                }
            });

            MobRenderContext mob = MobRenderContext.push(this.entity, this.getRig(), this.form.pose.get());

            consumers.setUI(true);

            if (mob.needsPartRendering())
            {
                consumers.setSubstitute(MobPickerVertexConsumer::new);
            }

            try
            {
                LegacyRenderUtils.renderEntity(this.entity, context.getTransition(), stack, LightmapTextureManager.MAX_BLOCK_LIGHT_COORDINATE);
                consumers.draw();
            }
            finally
            {
                mob.pop();
                consumers.setSubstitute(null);
                consumers.setUI(false);
                CustomVertexConsumerProvider.clearRunnables();
            }

            stack.pop();

            RenderStates.depthAlways();
        }
    }

    @Override
    protected void render3D(FormRenderingContext context)
    {
        this.ensureEntity();

        if (this.entity instanceof EntityLivingBase livingEntity)
        {
            this.applyHandSwing(context.entity, livingEntity);
        }

        if (this.entity != null)
        {
            CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();
            int light = context.light;
            BooleanHolder first = new BooleanHolder();

            if (context.isPicking())
            {
                CustomVertexConsumerProvider.hijackVertexFormat((layer) ->
                {
                    if (!first.bool)
                    {
                        this.bindTexture();

                        first.bool = true;
                    }

                    /* The picker shader must be (re)applied for every layer, not just the
                     * first one. Entities like the piglin render held items (e.g. the golden
                     * sword) through Minecraft's own item rendering, which adds extra render
                     * layers. If those layers aren't forced onto the picker shader, they get
                     * drawn with vanilla item shaders, leaking GL/shader state that breaks the
                     * picking of any subsequent entity rendered into the stencil framebuffer. */
                    this.setupTarget(context, BBSShaders.getPickerModelsProgram());
                    RenderSystem.setShader(BBSShaders::getPickerModelsProgram);
                });

                light = 0;
            }
            else
            {
                CustomVertexConsumerProvider.hijackVertexFormat((layer) ->
                {
                    if (!first.bool)
                    {
                        this.bindTexture();

                        first.bool = true;
                    }
                });
            }

            context.stack.push();
            if (context.world != null)
            {
                context.world.push();
            }

            if (this.form.mobID.get().equals("minecraft:ender_dragon"))
            {
                context.stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
                if (context.world != null)
                {
                    context.world.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
                }
            }

            if (this.entity instanceof EntityLivingBase entity)
            {
                int u = context.overlay & '\uffff';
                int v = context.overlay >> 16 & '\uffff';

                entity.hurtTime = v != 10 ? 100 : 0;
            }

            this.bones.clear();

            if (this.hasBoundBodyParts())
            {
                MobRigMatrices.evaluate(this.entity, this.getRig(), this.form.pose.get(), context.getTransition(), this.bones);
            }

            MobRenderContext mob = MobRenderContext.push(this.entity, this.getRig(), this.form.pose.get()).picking(context.stencilMap);

            if (mob.needsPartRendering())
            {
                consumers.setSubstitute(MobPickerVertexConsumer::new);
            }

            try
            {
                LegacyRenderUtils.renderEntity(this.entity, context.getTransition(), context.stack, light);
            }
            finally
            {
                mob.pop();
                consumers.setSubstitute(null);
            }

            consumers.draw();
            CustomVertexConsumerProvider.clearRunnables();

            context.stack.pop();

            if (context.world != null)
            {
                context.world.pop();
            }

            RenderSystem.enableDepthTest();
        }
    }

    @Override
    public void tick(IEntity entity)
    {
        this.ensureEntity();

        if (this.entity != null)
        {
            this.entity.onUpdate();

            this.entity.prevRotationPitch = this.prevPitch;
            this.entity.prevRotationYaw = 0F;

            if (this.entity instanceof EntityLivingBase livingEntity)
            {
                livingEntity.prevRotationYawHead = this.prevYawHead;
                livingEntity.prevRenderYawOffset = 0F;
                livingEntity.renderYawOffset = 0F;

                /* Limb swing is so ugly */
                if (entity.getLimbAnimator() != null)
                {
                    entity.getLimbAnimator().apply(livingEntity);
                }

                this.applyHandSwing(entity, livingEntity);
            }

            this.entity.rotationYaw = 0F;
            this.entity.setRotationYawHead(entity.getHeadYaw() - entity.getBodyYaw());
            this.entity.rotationPitch = entity.getPitch();

            this.entity.setPosition(entity.getX(), entity.getY(), entity.getZ());
            this.entity.onGround = entity.isOnGround();
            this.entity.setSneaking(entity.isSneaking());
            this.entity.setSprinting(entity.isSprinting());
            this.entity.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, entity.getEquipmentStack(EntityEquipmentSlot.MAINHAND));
            this.entity.setItemStackToSlot(EntityEquipmentSlot.OFFHAND, entity.getEquipmentStack(EntityEquipmentSlot.OFFHAND));
            this.entity.setItemStackToSlot(EntityEquipmentSlot.HEAD, entity.getEquipmentStack(EntityEquipmentSlot.HEAD));
            this.entity.setItemStackToSlot(EntityEquipmentSlot.CHEST, entity.getEquipmentStack(EntityEquipmentSlot.CHEST));
            this.entity.setItemStackToSlot(EntityEquipmentSlot.LEGS, entity.getEquipmentStack(EntityEquipmentSlot.LEGS));
            this.entity.setItemStackToSlot(EntityEquipmentSlot.FEET, entity.getEquipmentStack(EntityEquipmentSlot.FEET));
            this.entity.ticksExisted = entity.getAge();
            this.entity.noClip = true;

            this.prevYawHead = entity.getHeadYaw() - entity.getBodyYaw();
            this.prevPitch = entity.getPitch();
        }
    }

    private void applyHandSwing(IEntity entity, EntityLivingBase livingEntity)
    {
        float handSwingProgress = entity.getHandSwingProgress(0F);

        if (handSwingProgress < this.prevHandSwing)
        {
            this.prevHandSwing = 0;
        }

        if (handSwingProgress > 0 && this.prevHandSwing == 0)
        {
            livingEntity.swingArm(EnumHand.MAIN_HAND);
        }

        this.prevHandSwing = handSwingProgress;
    }

    private static class BooleanHolder
    {
        public boolean bool;
    }
}
