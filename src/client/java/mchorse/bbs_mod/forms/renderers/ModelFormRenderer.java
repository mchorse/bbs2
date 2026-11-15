package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.LegacyRenderState;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.render.IModelRenderPass;
import mchorse.bbs_mod.cubic.animation.ActionsConfig;
import mchorse.bbs_mod.cubic.animation.Animator;
import mchorse.bbs_mod.cubic.animation.IAnimator;
import mchorse.bbs_mod.cubic.animation.ProceduralAnimator;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.ik.ModelIKDebug;
import mchorse.bbs_mod.cubic.ik.ModelIKPhantoms;
import mchorse.bbs_mod.cubic.ik.ModelIKRuntime;
import mchorse.bbs_mod.cubic.constraints.ModelConstraintsRuntime;
import mchorse.bbs_mod.cubic.physics.ModelPhysicsDebug;
import mchorse.bbs_mod.cubic.physics.ModelPhysicsRuntime;
import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.cubic.model.ArmorType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.ITickable;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.utils.FormColorBlend;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.ui.utils.pose.PoseBones;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.joml.Vectors;
import mchorse.bbs_mod.utils.pose.Pose;
import net.minecraft.client.Minecraft;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import mchorse.bbs_mod.graphics.LightmapTextureManager;
import mchorse.bbs_mod.graphics.OverlayTexture;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import mchorse.bbs_mod.graphics.MatrixStack;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.EnumHand;
import mchorse.bbs_mod.graphics.RotationAxis;
import org.joml.Vector3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

public class ModelFormRenderer extends FormRenderer<ModelForm> implements ITickable
{
    private static Matrix4f uiMatrix = new Matrix4f();

    private MatrixCache bones = new MatrixCache();

    /* UI thumbnails read frozen base values (see FormRenderer.renderUI), while the
     * film editor shares this form with the world, so each side keeps its own animator */
    private final AnimatorState world = new AnimatorState();
    private final AnimatorState ui = new AnimatorState();
    private boolean ikAppliedThisRender;
    private boolean physicsAppliedThisRender;
    private boolean constraintsAppliedThisRender;
    private boolean renderingArm;
    private ModelForm armProxy;

    private IEntity entity = new StubEntity();

    public static Matrix4f getUIMatrix(UIContext context, int x1, int y1, int x2, int y2)
    {
        float scale = (y2 - y1) / 2.5F;
        int x = x1 + (x2 - x1) / 2;
        float y = y1 + (y2 - y1) * 0.85F;
        float angle = MathUtils.toRad(context.mouseX - (x1 + x2) / 2) + MathUtils.PI;

        if (BBSSettings.freezeModels.get())
        {
            angle = -MathUtils.PI + MathUtils.PI / 8;
        }

        uiMatrix.identity();
        uiMatrix.translate(x, y, 40);
        uiMatrix.scale(scale, -scale, scale);
        uiMatrix.rotateX(MathUtils.PI / 8);
        uiMatrix.rotateY(angle);

        return uiMatrix;
    }

    public static ModelInstance getModel(ModelForm form)
    {
        return BBSModClient.getModels().getModel(form.model.get());
    }

    /**
     * Emoticons BOBJ models have no separable arm groups, so their first-person
     * arm is drawn with the cubic player model that shares their skin layout.
     */
    private static String getArmProxy(String model)
    {
        if (!model.startsWith("emoticons/"))
        {
            return null;
        }

        return model.startsWith("emoticons/alex") ? "player/alex" : "player/steve";
    }

    public ModelFormRenderer(ModelForm form)
    {
        super(form);
    }

    public ModelForm getForm()
    {
        return this.form;
    }

    @Override
    protected void applyTransforms(MatrixStack stack, boolean origin, float transition)
    {
        super.applyTransforms(stack, origin, transition);

        ModelInstance model = this.getModel();

        if (model != null)
        {
            stack.scale(model.getScale().x, model.getScale().y, model.getScale().z);
        }
    }

    @Override
    protected void applyTransforms(Matrix4f matrix, float transition)
    {
        super.applyTransforms(matrix, transition);

        ModelInstance model = this.getModel();

        if (model != null)
        {
            matrix.scale(model.getScale().x, model.getScale().y, model.getScale().z);
        }
    }

    public IAnimator getAnimator()
    {
        return this.world.animator;
    }

    public ModelInstance getModel()
    {
        return getModel(this.form);
    }

    public Pose getPose()
    {
        return this.form.pose.get().copy();
    }

    public void resetAnimator()
    {
        this.world.reset();
        this.ui.reset();
    }

    public void ensureAnimator(float transition)
    {
        this.world.ensure(this.getModel(), this.form.actions.get());
    }

    @Override
    public List<String> getBones()
    {
        ModelInstance model = this.getModel();

        if (model == null)
        {
            return Collections.emptyList();
        }

        List<String> bones = new ArrayList<>(model.model.getSortedGroupKeysInHierarchyOrder());
        bones.removeIf((bone) -> PoseBones.isHidden(model.config.bones, bone));

        return bones;
    }

    @Override
    public String getBoneDisplayName(String bone)
    {
        ModelInstance model = this.getModel();

        return model == null || model.model == null ? bone : model.model.getGroupDisplayName(bone);
    }

    @Override
    public void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        context.batcher.flush();

        ModelInstance model = this.getModel();

        this.ui.ensure(model, this.form.actions.get());

        if (this.ui.animator != null && model != null)
        {
            MatrixStack stack = context.batcher.getContext().getMatrices();

            stack.push();

            Matrix4f uiMatrix = getUIMatrix(context, x1, y1, x2, y2);

            this.applyTransforms(uiMatrix, context.getTransition());

            Link link = this.form.texture.get();
            Link texture = link == null ? model.getTexture() : link;
            Color contextColor = Color.white();
            Color formColor = this.form.color.get();
            float scale = this.form.uiScale.get() * model.config.uiScale.get();

            model.model.resetPose();

            this.ui.animator.applyActions(null, model, context.getTransition());
            model.model.applyPose(this.getPose());

            MatrixStackUtils.multiply(stack, uiMatrix);
            stack.scale(scale, scale, scale);

            BBSModClient.getTextures().bindTexture(texture);
            RenderStates.depthLequal();

            Supplier<ShaderProgram> mainShader = BBSRendering.isWorldShadersEnabled() || !model.isVAORendered()
                ? BBSShaders::getRenderTypeEntityTranslucentCullProgram
                : BBSShaders::getModel;

            boolean additive = this.form.additiveColor.get();
            this.renderModel(this.entity, mainShader, stack, model, LightmapTextureManager.pack(15, 15), OverlayTexture.DEFAULT_UV, contextColor, formColor, additive, true, null, context.getTransition(), null);

            /* Render body parts */
            stack.push();
            stack.peek().getNormalMatrix().getScale(Vectors.EMPTY_3F);
            stack.peek().getNormalMatrix().scale(1F / Vectors.EMPTY_3F.x, -1F / Vectors.EMPTY_3F.y, 1F / Vectors.EMPTY_3F.z);

            this.renderBodyParts(new FormRenderingContext()
                .set(FormRenderType.ENTITY, this.entity, stack, LightmapTextureManager.pack(15, 15), OverlayTexture.DEFAULT_UV, context.getTransition())
                .inUI());

            stack.pop();
            stack.pop();

            RenderStates.depthAlways();
        }
    }

    private void renderModel(IEntity target, Supplier<ShaderProgram> program, MatrixStack stack, ModelInstance model, int light, int overlay, Color contextColor, Color formColor, boolean additive, boolean ui, StencilMap stencilMap, float transition, MatrixStack world)
    {
        this.renderModel(target, program, stack, model, light, overlay, contextColor, formColor, additive, ui, stencilMap, transition, world, null);
    }

    private void renderModel(IEntity target, Supplier<ShaderProgram> program, MatrixStack stack, ModelInstance model, int light, int overlay, Color contextColor, Color formColor, boolean additive, boolean ui, StencilMap stencilMap, float transition, MatrixStack world, IModelRenderPass pass)
    {
        try (LegacyRenderState state = new LegacyRenderState())
        {
            this.ikAppliedThisRender = false;
            this.physicsAppliedThisRender = false;
            this.constraintsAppliedThisRender = false;

            Color finalColor = contextColor.copy();
            FormColorBlend.BlendMode blendMode = additive ? FormColorBlend.BlendMode.BRIGHTEN : FormColorBlend.BlendMode.MULTIPLY;
            FormColorBlend.blend(finalColor, formColor, blendMode);

            boolean defaultPass = pass == null || pass.getShader() == null;

            if (defaultPass)
            {
                RenderSystem.enableDepthTest();
                RenderSystem.depthFunc(GL11.GL_LEQUAL);
                RenderSystem.depthMask(true);
                GlStateManager.cullFace(GlStateManager.CullFace.BACK);
            }

            if (!model.config.culling.get())
            {
                RenderSystem.disableCull();
            }
            else if (defaultPass)
            {
                RenderSystem.enableCull();
            }

            if (defaultPass)
            {
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
            }
            EntityRenderer entityRenderer = Minecraft.getMinecraft().entityRenderer;

            entityRenderer.enableLightmap();
            RenderSystem.setShaderTexture(1, OverlayTexture.getTexture());

            MatrixStack newStack = new MatrixStack();

            MatrixStackUtils.multiply(newStack, stack.peek().getPositionMatrix());
            newStack.peek().getNormalMatrix().set(stack.peek().getNormalMatrix());

            if (ui)
            {
                newStack.peek().getNormalMatrix().getScale(Vectors.EMPTY_3F);
                newStack.peek().getNormalMatrix().scale(1F / Vectors.EMPTY_3F.x, -1F / Vectors.EMPTY_3F.y, 1F / Vectors.EMPTY_3F.z);
            }

            Matrix4f baseTransform = ui ? null : new Matrix4f((world != null ? world : stack).peek().getPositionMatrix());

            this.applyIKOnce(model, baseTransform);
            this.applyPhysicsOnce(target, model, transition, baseTransform);
            this.applyConstraintsOnce(model);

            /* Default texture for materials without their own: the form's texture override, else the
             * model's default. Per-material textures (folder defaults now, animation tracks later)
             * layer on top via the resolver. */
            Link defaultTexture = this.form.texture.get();

            if (defaultTexture == null)
            {
                defaultTexture = model.getTexture();
            }

            final Link resolvedDefault = defaultTexture;

            /* A model with at most one material ignores the material system entirely: a single texture
             * (form.texture, else the model's base texture) covers the whole model, regardless of any
             * per-material folder/Kd default, editor pick, or animation track. Only with multiple materials
             * is the Default ambiguous - it's hidden in the editor then and must not affect them here either,
             * so they fall back to the model base texture. */
            final boolean ignoreMaterials = model.materials.size() <= 1;
            final Link materialFallback = ignoreMaterials ? resolvedDefault : model.getTexture();
            model.setPhantomGroupsVisible(false);

            model.render(newStack, program, finalColor, light, overlay, stencilMap, this.form.shapeKeys.get(), (material) ->
            {
                if (ignoreMaterials)
                {
                    return resolvedDefault;
                }

                /* Resolution order: animation state override > the per-material texture property
                 * (its animated track's value at the playhead, else the editor-picked static one)
                 * > the material's loaded default (folder/Kd) > the model base texture. */
                Link override = this.form.materialTextureOverrides.get(material);

                if (override != null)
                {
                    return override;
                }

                Link picked = this.form.materialTextures.getLink(material);

                if (picked != null)
                {
                    return picked;
                }

                return model.getMaterialTexture(material, materialFallback);
            }, pass);

            /* Before the IK wires: phantoms are depth-tested geometry, the wires draw on top. */
            if (pass == null && stencilMap == null && !this.renderingArm && ModelIKDebug.enabled)
            {
                ModelIKPhantoms.render(newStack, model);
            }

            /* The overlay is not drawn into the shadow map: in the editor it is deferred to the
             * UI pass, and the shadow camera's matrices would put it in the wrong place there */
            boolean debugOverlay = pass == null && stencilMap == null && !this.renderingArm && !BBSRendering.isShadowPass();

            if (debugOverlay && ModelIKDebug.enabled && this.form != null && this.form.ik.get() instanceof MapType ikMap)
            {
                ModelIKDebug.render(newStack, model.model, ikMap, "");
            }

            if (debugOverlay && ModelPhysicsDebug.enabled && this.form != null && this.form.physics.get() instanceof MapType physicsMap)
            {
                ModelPhysicsDebug.render(newStack, model.model, physicsMap, target.getAge(), "");
            }

            entityRenderer.disableLightmap();
            RenderSystem.setShaderTexture(1, 0);
            RenderSystem.disableBlend();

            /* Render items */
            this.captureMatrices(model);

            if (pass == null && stencilMap == null)
            {
                ModelEquipmentRenderer.renderItems(this.bones, stack, target, model, EntityEquipmentSlot.MAINHAND, TransformType.THIRD_PERSON_RIGHT_HAND, model.config.itemsMain.getSlots(), finalColor, overlay, light);
                ModelEquipmentRenderer.renderItems(this.bones, stack, target, model, EntityEquipmentSlot.OFFHAND, TransformType.THIRD_PERSON_LEFT_HAND, model.config.itemsOff.getSlots(), finalColor, overlay, light);

                for (Map.Entry<ArmorType, ArmorSlot> entry : model.getArmorSlots().entrySet())
                {
                    ModelEquipmentRenderer.renderArmor(this.bones, stack, target, entry.getKey(), entry.getValue(), light);
                }
            }
        }
    }

    private void applyIKOnce(ModelInstance model, Matrix4f baseTransform)
    {
        if (this.ikAppliedThisRender)
        {
            return;
        }

        this.ikAppliedThisRender = true;
        model.form = this.form;

        boolean hasOverrides = baseTransform != null && this.form != null
            && (!this.form.ikTargetOverrides.isEmpty() || !this.form.poleTargetOverrides.isEmpty());

        if (!hasOverrides)
        {
            ModelIKRuntime.apply(model, null, null);
            return;
        }

        Matrix4f inv = new Matrix4f(baseTransform).invert();
        Map<String, Vector3f> local = toModelSpace(this.form.ikTargetOverrides, inv);
        Map<String, Vector3f> poleLocal = toModelSpace(this.form.poleTargetOverrides, inv);

        if (local.isEmpty() && poleLocal.isEmpty())
        {
            ModelIKRuntime.apply(model, null, null);
            return;
        }

        ModelIKRuntime.apply(model, local.isEmpty() ? null : local, poleLocal.isEmpty() ? null : poleLocal);
    }

    /** World-space target overrides into the model's local space (the space the solver and pivot frames use). */
    private static Map<String, Vector3f> toModelSpace(Map<String, Vector3f> world, Matrix4f inv)
    {
        Map<String, Vector3f> local = new HashMap<>(world.size() * 2);

        for (Map.Entry<String, Vector3f> entry : world.entrySet())
        {
            String key = entry.getKey();
            Vector3f worldPos = entry.getValue();

            if (key == null || key.isEmpty() || worldPos == null)
            {
                continue;
            }

            Vector3f pos = new Vector3f(worldPos);
            inv.transformPosition(pos);
            local.put(key, pos);
        }

        return local;
    }

    private void applyPhysicsOnce(IEntity target, ModelInstance model, float transition, Matrix4f baseTransform)
    {
        if (this.physicsAppliedThisRender)
        {
            return;
        }

        this.physicsAppliedThisRender = true;
        model.lastBaseTransform = baseTransform;
        model.form = this.form;
        ModelPhysicsRuntime.apply(target, model, transition, baseTransform);
    }

    private void applyConstraintsOnce(ModelInstance model)
    {
        if (this.constraintsAppliedThisRender)
        {
            return;
        }

        this.constraintsAppliedThisRender = true;
        ModelConstraintsRuntime.apply(model);
    }

    @Override
    public boolean renderArm(MatrixStack matrices, int light, AbstractClientPlayer player, EnumHand hand)
    {
        String proxy = getArmProxy(this.form.model.get());

        if (proxy != null)
        {
            return this.renderProxyArm(proxy, matrices, light, player, hand);
        }

        return this.renderModelArm(matrices, light, player, hand);
    }

    private boolean renderProxyArm(String proxy, MatrixStack matrices, int light, AbstractClientPlayer player, EnumHand hand)
    {
        ModelInstance model = this.getModel();

        if (model == null)
        {
            return false;
        }

        if (this.armProxy == null)
        {
            this.armProxy = new ModelForm();
        }

        Link link = this.form.texture.get();

        this.armProxy.model.set(proxy);
        this.armProxy.texture.set(link == null ? model.getTexture() : link);
        this.armProxy.color.set(this.form.color.get());
        this.armProxy.additiveColor.set(this.form.additiveColor.get());

        ModelFormRenderer renderer = (ModelFormRenderer) FormUtilsClient.getRenderer(this.armProxy);

        renderer.ensureAnimator(0F);

        return renderer.renderModelArm(matrices, light, player, hand);
    }

    private boolean renderModelArm(MatrixStack matrices, int light, AbstractClientPlayer player, EnumHand hand)
    {
        ModelInstance model = this.getModel();

        if (this.world.animator != null && model != null)
        {
            ArmorSlot slot = hand == EnumHand.MAIN_HAND ? model.config.fpMain.get() : model.config.fpOffhand.get();

            if (slot == null)
            {
                return false;
            }

            Link link = this.form.texture.get();
            Link texture = link == null ? model.getTexture() : link;
            Color contextColor = Color.white();
            Color formColor = this.form.color.get();

            for (ModelGroup group : model.getModel().getAllGroups())
            {
                ModelGroup g = group;
                boolean visible = false;

                while (g != null)
                {
                    if (g.id.equals(slot.group))
                    {
                        visible = true;

                        break;
                    }

                    g = g.parent;
                }

                group.visible = visible;
            }

            model.model.resetPose();

            matrices.push();
            matrices.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
            MatrixStackUtils.applyTransform(matrices, slot.transform);

            BBSModClient.getTextures().bindTexture(texture);

            Supplier<ShaderProgram> mainShader = BBSRendering.isWorldShadersEnabled() || !model.isVAORendered()
                ? BBSShaders::getRenderTypeEntityTranslucentCullProgram
                : BBSShaders::getModel;

            RenderSystem.enableDepthTest();
            RenderSystem.enableBlend();

            boolean additive = this.form.additiveColor.get();

            this.renderingArm = true;

            try
            {
                this.renderModel(this.entity, mainShader, matrices, model, light, OverlayTexture.DEFAULT_UV, contextColor, formColor, additive, false, null, 0F, null);
            }
            finally
            {
                this.renderingArm = false;
            }

            for (ModelGroup group : model.getModel().getAllGroups())
            {
                group.visible = true;
            }

            matrices.pop();

            return true;
        }

        return super.renderArm(matrices, light, player, hand);
    }

    @Override
    public void render3D(FormRenderingContext context)
    {
        this.ensureAnimator(context.getTransition());

        ModelInstance model = this.getModel();

        if (this.world.animator != null && model != null)
        {
            Link link = this.form.texture.get();
            Link texture = link == null ? model.getTexture() : link;
            Color contextColor = new Color().set(context.color, true);
            Color formColor = this.form.color.get();
            boolean additive = this.form.additiveColor.get();

            if (context.isPicking())
            {
                contextColor.mul(formColor);
                formColor = Color.white();
                additive = false;
            }
            model.model.resetPose();

            this.world.animator.applyActions(context.entity, model, context.getTransition());
            model.model.applyPose(this.getPose());

            context.stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
            if (context.world != null)
            {
                context.world.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
            }

            BBSModClient.getTextures().bindTexture(texture);

            Supplier<ShaderProgram> mainShader = BBSRendering.isWorldShadersEnabled() || !model.isVAORendered()
                ? BBSShaders::getRenderTypeEntityTranslucentCullProgram
                : BBSShaders::getModel;
            Supplier<ShaderProgram> shader = this.getShader(context, mainShader, BBSShaders::getPickerModelsProgram);

            this.renderModel(context.entity, shader, context.stack, model, context.light, context.overlay, contextColor, formColor, additive, false, context.stencilMap, context.getTransition(), context.world, context.modelPass);
        }
    }

    @Override
    protected void updateStencilMap(FormRenderingContext context)
    {
        ModelInstance model = this.getModel();

        if (model == null || model.model == null || context.stencilMap == null)
        {
            return;
        }

        model.fillStencilMap(context.stencilMap, this.form);

        if (ModelIKDebug.enabled)
        {
            ModelIKPhantoms.renderStencil(context.stack, model, context.stencilMap, this.form);
        }

        if (ModelIKDebug.enabled && this.form != null && this.form.ik.get() instanceof MapType ikMap)
        {
            ModelIKDebug.renderStencil(context.stack, model.model, ikMap, context.stencilMap, this.form);
        }

        if (ModelPhysicsDebug.enabled && this.form != null && this.form.physics.get() instanceof MapType physicsMap)
        {
            ModelPhysicsDebug.renderStencil(context.stack, model.model, physicsMap, context.stencilMap, this.form);
        }
    }

    private void captureMatrices(ModelInstance model)
    {
        model.captureMatrices(this.bones);
    }

    @Override
    public void renderBodyParts(FormRenderingContext context)
    {
        context.stack.push();
        if (context.world != null)
        {
            context.world.push();
        }

        for (BodyPart part : this.form.parts.getAllTyped())
        {
            Matrix4f matrix = this.bones.get(part.bone.get()).matrix();

            context.stack.push();

            if (context.world != null)
            {
                context.world.push();
            }

            if (matrix != null)
            {
                MatrixStackUtils.multiply(context.stack, matrix);

                if (context.world != null)
                {
                    MatrixStackUtils.multiply(context.world, matrix);
                }
            }
            else
            {
                context.stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));

                if (context.world != null)
                {
                    context.world.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
                }
            }

            this.renderBodyPart(part, context);

            context.stack.pop();

            if (context.world != null)
            {
                context.world.pop();
            }
        }

        this.bones.clear();
        context.stack.pop();

        if (context.world != null)
        {
            context.world.pop();
        }
    }

    @Override
    public void collectMatrices(IEntity entity, MatrixStack stack, MatrixCache matrices, String prefix, float transition)
    {
        ModelInstance model = this.getModel();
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

        if (this.world.animator != null && model != null)
        {
            model.model.resetPose();

            this.world.animator.applyActions(entity, model, transition);
            model.model.applyPose(this.getPose());

            model.form = this.form;
            ModelIKRuntime.apply(model, null, null);

            stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
            this.captureMatrices(model);
        }

        for (Map.Entry<String, MatrixCacheEntry> entry : this.bones.entrySet())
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

        int i = 0;

        for (BodyPart part : this.form.parts.getAllTyped())
        {
            Form form = part.getForm();

            if (form != null)
            {
                Matrix4f matrix = this.bones.get(part.bone.get()).matrix();

                stack.push();

                if (matrix != null)
                {
                    MatrixStackUtils.multiply(stack, matrix);
                }
                else
                {
                    stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
                }

                MatrixStackUtils.applyTransform(stack, part.transform.get());

                FormUtilsClient.getRenderer(form).collectMatrices(part.useTarget.get() ? entity : part.getEntity(), stack, matrices, StringUtils.combinePaths(prefix, String.valueOf(i)), transition);

                stack.pop();
            }

            i += 1;
        }

        stack.pop();

        this.bones.clear();
    }

    @Override
    public Vector3f getShadowDisplacement(IEntity entity, float transition)
    {
        ModelInstance model = this.getModel();

        if (model == null)
        {
            return super.getShadowDisplacement(entity, transition);
        }

        String anchor = model.getAnchor();

        if (anchor == null || anchor.isEmpty())
        {
            return super.getShadowDisplacement(entity, transition);
        }

        Vector3f current = this.sampleBoneOrigin(entity, transition, anchor, false);
        Vector3f rest = this.sampleBoneOrigin(entity, transition, anchor, true);

        if (current == null || rest == null)
        {
            return super.getShadowDisplacement(entity, transition);
        }

        return current.sub(rest);
    }

    private Vector3f sampleBoneOrigin(IEntity entity, float transition, String bone, boolean rest)
    {
        ModelInstance model = this.getModel();

        if (model == null)
        {
            return null;
        }

        MatrixStack stack = new MatrixStack();

        stack.push();

        if (rest)
        {
            stack.scale(model.getScale().x, model.getScale().y, model.getScale().z);
        }
        else
        {
            this.applyTransforms(stack, false, transition);
        }

        model.model.resetPose();

        if (!rest && this.world.animator != null)
        {
            this.world.animator.applyActions(entity, model, transition);
            model.model.applyPose(this.getPose());
        }

        stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
        this.captureMatrices(model);

        Vector3f result = null;
        MatrixCacheEntry entry = this.bones.get(bone);

        if (entry != null)
        {
            stack.push();
            MatrixStackUtils.multiply(stack, entry.origin());
            result = stack.peek().getPositionMatrix().getTranslation(new Vector3f());
            stack.pop();
        }

        this.bones.clear();
        stack.pop();

        return result;
    }

    @Override
    public void tick(IEntity entity)
    {
        this.ensureAnimator(0F);

        if (this.world.animator != null)
        {
            this.world.animator.update(entity);
        }
    }

    private static class AnimatorState
    {
        private IAnimator animator;
        private ModelInstance lastModel;
        private ActionsConfig lastConfigs;

        public void reset()
        {
            this.animator = null;
            this.lastModel = null;
        }

        public void ensure(ModelInstance model, ActionsConfig actionsConfig)
        {
            if (model == null || this.lastModel == model)
            {
                if (this.animator != null && !Objects.equals(actionsConfig, this.lastConfigs))
                {
                    this.animator.setup(model, actionsConfig, true);
                    this.rememberConfigs(actionsConfig);
                }

                return;
            }

            this.animator = model.config.procedural.get() ? new ProceduralAnimator() : new Animator();
            this.animator.setup(model, actionsConfig, false);
            this.rememberConfigs(actionsConfig);
            this.lastModel = model;
        }

        private void rememberConfigs(ActionsConfig actionsConfig)
        {
            this.lastConfigs = new ActionsConfig();
            this.lastConfigs.copy(actionsConfig);
        }
    }
}
