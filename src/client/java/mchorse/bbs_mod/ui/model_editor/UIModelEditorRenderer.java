package mchorse.bbs_mod.ui.model_editor;

import org.lwjgl.input.Mouse;
import mchorse.bbs_mod.graphics.window.GameWindow;

import com.github.bsideup.jabel.Desugar;

import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.VertexSorter;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelMesh;
import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.cubic.model.ArmorType;
import mchorse.bbs_mod.cubic.render.CubicMatrixRenderer;
import mchorse.bbs_mod.cubic.render.CubicRenderer;
import mchorse.bbs_mod.cubic.render.ICubicRenderer;
import mchorse.bbs_mod.cubic.render.vao.ModelVAORenderer;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelEquipmentRenderer;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.ui.framework.elements.utils.UIModelRenderer;
import mchorse.bbs_mod.ui.model_editor.model.UIModelModeEditor;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.GizmoInteraction;
import mchorse.bbs_mod.ui.utils.GizmoViewport;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.Minecraft;
import mchorse.bbs_mod.graphics.shaders.Uniform;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import mchorse.bbs_mod.graphics.vertex.BufferBuilder;
import net.minecraft.client.renderer.EntityRenderer;
import mchorse.bbs_mod.graphics.LightmapTextureManager;
import mchorse.bbs_mod.graphics.OverlayTexture;
import mchorse.bbs_mod.graphics.vertex.Tessellator;
import mchorse.bbs_mod.graphics.vertex.VertexFormat;
import mchorse.bbs_mod.graphics.vertex.VertexFormats;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import mchorse.bbs_mod.graphics.MatrixStack;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import mchorse.bbs_mod.graphics.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
public class UIModelEditorRenderer extends UIModelRenderer implements GizmoViewport
{
    private ModelInstance model;
    private Consumer<ModelInstance> posePreparer;

    /* Gizmo + picking wiring (set up by the panel) */
    private Supplier<Boolean> interactive = () -> false;
    private Supplier<ModelGroup> gizmoGroup = () -> null;
    private Supplier<Boolean> gizmoElement = () -> false;
    private Supplier<UIGizmoTransformEditor> gizmoTransform = () -> null;
    private Consumer<String> bonePicker = (bone) -> {};
    private Supplier<Boolean> gizmoChannelSpace = () -> false;
    private Supplier<Boolean> gizmoArmorSlot = () -> false;
    private Supplier<Boolean> gizmoItemSlot = () -> false;

    /* Armor / held-items preview (configuration mode): a sample-equipped entity
     * (full diamond armor, diamond + gold swords) whose gear the config's slots
     * render, shown while the armor / items tabs are open. Kept separate from the
     * renderer's animation entity so previewing gear can't leak into playback. */
    private final StubEntity equipmentEntity = new StubEntity();
    private final MatrixCache equipmentBones = new MatrixCache();
    private Supplier<Boolean> showArmor = () -> false;
    private Supplier<Boolean> showItems = () -> false;
    private Supplier<Boolean> firstPerson = () -> false;
    private Supplier<Boolean> firstPersonPov = () -> true;
    private Supplier<ArmorSlot> firstPersonSlot = () -> null;
    private Supplier<Boolean> firstPersonMainHand = () -> true;

    /* Per-element picking (model mode): each cube/mesh renders into the picking
     * stencil as its own VAO with its own index, so a plain click resolves the
     * individual element under the cursor (holding shift selects its group). */
    private Supplier<Boolean> elementPickable = () -> false;
    private Consumer<PickedElement> elementPicker = (pick) -> {};

    private final ModelEditorPickingVAOs pickingVAOs = new ModelEditorPickingVAOs();
    private boolean pickingDirty = true;

    /** Stencil index → element, filled by the per-element picking pass each frame. */
    private final Map<Integer, ModelEditorPickingVAOs.Element> elementIndexMap = new HashMap<>();

    private final StencilFormFramebuffer gizmoStencil = new StencilFormFramebuffer();
    private final StencilMap gizmoStencilMap = new StencilMap();
    private final GizmoInteraction gizmo = new GizmoInteraction(this);
    private final Matrix4f gizmoProjection = new Matrix4f();
    private final ModelForm pickingForm = new ModelForm();

    public UIModelEditorRenderer()
    {
        /* Sample gear for the armor / held-items previews: full diamond armor,
         * a diamond sword in the main hand and a golden one in the off hand. */
        this.equipmentEntity.setEquipmentStack(EntityEquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        this.equipmentEntity.setEquipmentStack(EntityEquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        this.equipmentEntity.setEquipmentStack(EntityEquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        this.equipmentEntity.setEquipmentStack(EntityEquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        this.equipmentEntity.setEquipmentStack(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        this.equipmentEntity.setEquipmentStack(EntityEquipmentSlot.OFFHAND, new ItemStack(Items.GOLDEN_SWORD));
    }

    public void setupEquipmentPreview(Supplier<Boolean> showArmor, Supplier<Boolean> showItems)
    {
        this.showArmor = showArmor;
        this.showItems = showItems;
    }

    public void setupFirstPersonPreview(Supplier<Boolean> active, Supplier<Boolean> pov, Supplier<ArmorSlot> slot, Supplier<Boolean> mainHand)
    {
        this.firstPerson = active;
        this.firstPersonPov = pov;
        this.firstPersonSlot = slot;
        this.firstPersonMainHand = mainHand;
    }

    private boolean isFirstPersonPov()
    {
        return this.firstPerson.get() && this.firstPersonPov.get();
    }

    public void setModel(ModelInstance model)
    {
        if (this.model != model)
        {
            this.pickingVAOs.delete();
            this.pickingDirty = true;
        }

        this.model = model;
    }

    public ModelInstance getModel()
    {
        return this.model;
    }

    public void markPickingDirty()
    {
        this.pickingDirty = true;
    }

    public void setPosePreparer(Consumer<ModelInstance> posePreparer)
    {
        this.posePreparer = posePreparer;
    }

    public void setupGizmo(Supplier<Boolean> interactive, Supplier<ModelGroup> group, Supplier<UIGizmoTransformEditor> transform, Consumer<String> bonePicker, Supplier<Boolean> channelSpace)
    {
        this.interactive = interactive;
        this.gizmoGroup = group;
        this.gizmoTransform = transform;
        this.bonePicker = bonePicker;
        this.gizmoChannelSpace = channelSpace;
    }

    public UIGizmoTransformEditor createGizmoController(Supplier<Boolean> gate, Runnable onChange)
    {
        UIGizmoTransformEditor gizmo = new UIGizmoTransformEditor();

        gizmo.enableHotkeys(gate);
        gizmo.callbacks(() -> {}, onChange);
        gizmo.hotkeyDrag(this::buildGizmoDrag);

        return gizmo;
    }

    /**
     * Hook up per-element picking: when {@code pickable} is true, a plain
     * viewport click resolves the individual cube or mesh under the cursor
     * (holding shift falls back to selecting its group). Used by model mode;
     * animation mode leaves this off and always selects the bone.
     */
    public void setupElementPicking(Supplier<Boolean> pickable, Consumer<PickedElement> picker)
    {
        this.elementPickable = pickable;
        this.elementPicker = picker;
    }

    public void setGizmoElement(Supplier<Boolean> element)
    {
        this.gizmoElement = element;
    }

    public void setupArmorSlotGizmo(Supplier<Boolean> slot, Supplier<Boolean> item)
    {
        this.gizmoArmorSlot = slot;
        this.gizmoItemSlot = item;
    }

    /**
     * Reset every interaction and preview hook to its inert default. The panel
     * calls this on a mode switch, before the newly active editor installs its
     * own configuration, so no mode leaves stale suppliers behind (a config-mode
     * armor preview bleeding into model mode, say). Each editor then sets only
     * what it uses in {@link IModelEditor#activate()}.
     */
    public void resetInteractions()
    {
        this.interactive = () -> false;
        this.gizmoGroup = () -> null;
        this.gizmoElement = () -> false;
        this.gizmoTransform = () -> null;
        this.bonePicker = (bone) -> {};
        this.gizmoChannelSpace = () -> false;
        this.gizmoArmorSlot = () -> false;
        this.gizmoItemSlot = () -> false;
        this.showArmor = () -> false;
        this.showItems = () -> false;
        this.firstPerson = () -> false;
        this.firstPersonPov = () -> true;
        this.firstPersonSlot = () -> null;
        this.firstPersonMainHand = () -> true;
        this.elementPickable = () -> false;
        this.elementPicker = (pick) -> {};
        this.posePreparer = null;
    }

    /* Rendering */

    @Override
    protected void renderUserModel(UIContext context)
    {
        ModelInstance model = this.model;

        if (model == null || model.getModel() == null)
        {
            return;
        }

        if (this.firstPerson.get())
        {
            if (!this.isFirstPersonPov())
            {
                this.renderFirstPersonFrustum(context);
            }

            this.renderFirstPersonArm(context, model);

            return;
        }

        MatrixStack stack = context.batcher.getContext().getMatrices();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        if (!model.config.culling.get())
        {
            RenderSystem.disableCull();
        }

        EntityRenderer entityRenderer = Minecraft.getMinecraft().entityRenderer;

        entityRenderer.enableLightmap();
        RenderSystem.setShaderTexture(1, OverlayTexture.getTexture());

        BBSModClient.getTextures().bindTexture(model.getTexture());

        Supplier<ShaderProgram> shader = model.isVAORendered()
            ? BBSShaders::getModel
            : BBSShaders::getRenderTypeEntityTranslucentCullProgram;

        stack.push();
        this.applyConfigScale(stack);
        stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));

        this.drawModel(stack, shader, null);
        this.captureGizmo(stack);

        entityRenderer.disableLightmap();
        RenderSystem.setShaderTexture(1, 0);
        RenderSystem.disableBlend();

        if (!model.config.culling.get())
        {
            RenderSystem.enableCull();
        }
        this.renderEquipmentPreview(stack);

        stack.pop();
    }

    @Override
    protected void setupViewport(UIContext context)
    {
        super.setupViewport(context);

        if (this.isFirstPersonPov())
        {
            this.camera.view.identity();
            this.camera.position.set(0, 0, 0);
        }
    }

    private void renderFirstPersonFrustum(UIContext context)
    {
        float depth = 2F;
        float halfWidth = depth / this.camera.projection.m00();
        float halfHeight = depth / this.camera.projection.m11();
        Matrix4f matrix = context.batcher.getMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.setShader(BBSShaders::getPositionColorProgram);
        builder.begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);

        for (int x = -1; x <= 1; x += 2)
        {
            for (int y = -1; y <= 1; y += 2)
            {
                builder.vertex(matrix, 0F, 0F, 0F).color(Colors.WHITE).next();
                builder.vertex(matrix, x * halfWidth, y * halfHeight, -depth).color(Colors.WHITE).next();
            }

            builder.vertex(matrix, x * halfWidth, -halfHeight, -depth).color(Colors.WHITE).next();
            builder.vertex(matrix, x * halfWidth, halfHeight, -depth).color(Colors.WHITE).next();
            builder.vertex(matrix, -halfWidth, x * halfHeight, -depth).color(Colors.WHITE).next();
            builder.vertex(matrix, halfWidth, x * halfHeight, -depth).color(Colors.WHITE).next();
        }

        Draw.drawBuffer(builder);
    }

    private void renderFirstPersonArm(UIContext context, ModelInstance model)
    {
        ArmorSlot slot = this.firstPersonSlot.get();

        if (slot == null || slot.group == null || slot.group.isEmpty())
        {
            return;
        }

        MatrixStack stack = context.batcher.getContext().getMatrices();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        if (!model.config.culling.get())
        {
            RenderSystem.disableCull();
        }

        EntityRenderer entityRenderer = Minecraft.getMinecraft().entityRenderer;

        entityRenderer.enableLightmap();
        RenderSystem.setShaderTexture(1, OverlayTexture.getTexture());

        BBSModClient.getTextures().bindTexture(model.getTexture());

        Supplier<ShaderProgram> shader = model.isVAORendered()
            ? BBSShaders::getModel
            : BBSShaders::getRenderTypeEntityTranslucentCullProgram;

        /* only the slot's bone and its descendants render as the arm, exactly like renderArm */
        this.setArmVisibility(model, slot.group);

        stack.push();
        this.captureGizmo(stack);
        this.applyFirstPersonFrame(stack);
        MatrixStackUtils.applyTransform(stack, slot.transform);

        this.drawModel(stack, shader, null);

        stack.pop();

        this.restoreArmVisibility(model);

        entityRenderer.disableLightmap();
        RenderSystem.setShaderTexture(1, 0);
        RenderSystem.disableBlend();

        if (!model.config.culling.get())
        {
            RenderSystem.enableCull();
        }
    }

    private void applyFirstPersonFrame(MatrixStack stack)
    {
        this.applyFirstPersonArmPlacement(stack, this.firstPersonMainHand.get());
        this.applyConfigScale(stack);
        stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
    }

    private void applyFirstPersonArmPlacement(MatrixStack stack, boolean mainHand)
    {
        float f = mainHand ? 1F : -1F;

        stack.translate(f * 0.64000005F, -0.6F, -0.72F);
        stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * 45F));
        stack.translate(f * -1F, 3.6F, 3.5F);
        stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f * 120F));
        stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(200F));
        stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * -135F));
        stack.translate(f * 5.6F, 0F, 0F);
    }

    /** Show only {@code armGroup} and its descendants (the first-person arm), hiding the rest of the model. */
    private void setArmVisibility(ModelInstance model, String armGroup)
    {
        for (ModelGroup group : model.getModel().getAllGroups())
        {
            ModelGroup g = group;
            boolean visible = false;

            while (g != null)
            {
                if (g.id.equals(armGroup))
                {
                    visible = true;

                    break;
                }

                g = g.parent;
            }

            group.visible = visible;
        }
    }

    /** Restore every group to visible after the first-person arm pass. */
    private void restoreArmVisibility(ModelInstance model)
    {
        for (ModelGroup group : model.getModel().getAllGroups())
        {
            group.visible = true;
        }
    }

    /**
     * When the first-person tab is open but the selected hand has no arm bone yet,
     * draw a centred hint over the empty preview so the viewport isn't just blank.
     */
    private void renderFirstPersonHint(UIContext context)
    {
        ArmorSlot slot = this.firstPersonSlot.get();

        if (slot != null && slot.group != null && !slot.group.isEmpty())
        {
            return;
        }

        FontRenderer font = context.batcher.getFont();
        String hint = UIKeys.MODEL_EDITOR_CONFIG_FIRST_PERSON_HINT.get();

        context.batcher.text(hint, this.area.mx() - font.getWidth(hint) / 2, this.area.my() - font.getHeight() / 2, Colors.setA(Colors.WHITE, 0.5F));
    }

    private void applyConfigScale(MatrixStack stack)
    {
        Vector3f scale = this.model.getScale();

        stack.scale(scale.x, scale.y, scale.z);
    }

    private void drawModel(MatrixStack stack, Supplier<ShaderProgram> shader, StencilMap stencilMap)
    {
        ModelInstance model = this.model;

        model.getModel().resetPose();

        if (this.posePreparer != null)
        {
            this.posePreparer.accept(model);
        }

        MatrixStack newStack = new MatrixStack();

        MatrixStackUtils.multiply(newStack, stack.peek().getPositionMatrix());
        newStack.peek().getNormalMatrix().set(stack.peek().getNormalMatrix());

        final Link fallback = model.getTexture();
        final boolean ignoreMaterials = model.materials.size() <= 1;

        model.render(newStack, shader, Color.white(), LightmapTextureManager.pack(15, 15), OverlayTexture.DEFAULT_UV, stencilMap, new ShapeKeys(), (material) ->
        {
            return ignoreMaterials ? fallback : model.getMaterialTexture(material, fallback);
        });
    }

    private void renderEquipmentPreview(MatrixStack stack)
    {
        boolean armor = this.showArmor.get();
        boolean items = this.showItems.get();
        ModelInstance model = this.model;

        if ((!armor && !items) || model == null || model.getModel() == null)
        {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();

        if (mc.world == null)
        {
            return;
        }

        this.equipmentEntity.setWorld(mc.world);

        int light = LightmapTextureManager.pack(15, 15);

        model.captureMatrices(this.equipmentBones);

        if (items)
        {
            ModelEquipmentRenderer.renderItems(this.equipmentBones, stack, this.equipmentEntity, model, EntityEquipmentSlot.MAINHAND, TransformType.THIRD_PERSON_RIGHT_HAND, model.config.itemsMain.getSlots(), Color.white(), OverlayTexture.DEFAULT_UV, light);
            ModelEquipmentRenderer.renderItems(this.equipmentBones, stack, this.equipmentEntity, model, EntityEquipmentSlot.OFFHAND, TransformType.THIRD_PERSON_LEFT_HAND, model.config.itemsOff.getSlots(), Color.white(), OverlayTexture.DEFAULT_UV, light);
        }

        if (armor)
        {
            for (Map.Entry<ArmorType, ArmorSlot> entry : model.getArmorSlots().entrySet())
            {
                ModelEquipmentRenderer.renderArmor(this.equipmentBones, stack, this.equipmentEntity, entry.getKey(), entry.getValue(), light);
            }
        }

        this.equipmentBones.clear();
    }

    /**
     * Snapshot this frame's camera and the gizmo's model-view at the selected
     * group's pivot, so the UI-pass visual, stencil and drag math all share
     * one coordinate frame. First-person uses the camera stack; other modes use
     * the model's Y-flipped stack.
     */
    private void captureGizmo(MatrixStack stack)
    {
        if (!this.canShowGizmo())
        {
            return;
        }

        ModelGroup group = this.gizmoGroup.get();
        Matrix4f origin;

        if (this.firstPerson.get())
        {
            origin = this.computeFirstPersonSlotMatrix();
        }
        else if (this.gizmoArmorSlot.get())
        {
            origin = this.computeArmorSlotMatrix(group);
        }
        else if (this.gizmoElement.get())
        {
            origin = this.computeElementMatrix(group);
        }
        else
        {
            origin = this.computeGroupMatrix(group);
        }

        if (origin == null)
        {
            return;
        }

        this.gizmoProjection.set(this.camera.projection);

        stack.push();
        MatrixStackUtils.multiply(stack, origin);
        Gizmo.INSTANCE.captureVisual(stack);
        stack.pop();
    }

    private Matrix4f computeFirstPersonSlotMatrix()
    {
        ArmorSlot slot = this.firstPersonSlot.get();

        if (slot == null)
        {
            return null;
        }

        MatrixStack stack = new MatrixStack();

        this.applyFirstPersonFrame(stack);

        Matrix4f origin = new Matrix4f(stack.peek().getPositionMatrix()).translate(slot.transform.translate);
        UIGizmoTransformEditor editor = this.gizmoTransform.get();

        if (editor != null && editor.getSpace() == TransformSpace.WORLD)
        {
            return new Matrix4f().translation(origin.getTranslation(new Vector3f()));
        }

        return this.gizmoCubeLocalSpace() ? this.cubeWorldRotation(origin, slot.transform) : origin;
    }

    /** Reset the model to the bind pose, layer this frame's previewed pose on top, and walk the matrices. */
    private CubicMatrixRenderer walkGroupMatrices(Model model)
    {
        model.resetPose();

        if (this.posePreparer != null)
        {
            this.posePreparer.accept(this.model);
        }

        CubicMatrixRenderer renderer = new CubicMatrixRenderer(model);

        CubicRenderer.processRenderModel(renderer, null, new MatrixStack(), model);

        return renderer;
    }

    private Matrix4f computeGroupMatrix(ModelGroup group)
    {
        return this.computeGroupPivotMatrix(group, false);
    }

    private Matrix4f computeElementMatrix(ModelGroup group)
    {
        UIGizmoTransformEditor editor = this.gizmoTransform.get();
        Transform transform = editor == null ? null : editor.getTransform();

        if (transform == null || group == null || group.index < 0 || !(this.model.getModel() instanceof Model model) || group.index >= this.walkGroupMatrices(model).matrices.size())
        {
            return null;
        }

        Matrix4f pivot = new Matrix4f(this.walkGroupMatrices(model).matrices.get(group.index));

        pivot.translate(transform.translate.x / 16F, transform.translate.y / 16F, transform.translate.z / 16F);

        if (this.gizmoCubeLocalSpace())
        {
            pivot.rotateZ(transform.rotate.z);
            pivot.rotateY(transform.rotate.y);
            pivot.rotateX(transform.rotate.x);
        }

        return pivot;
    }

    private boolean gizmoCubeLocalSpace()
    {
        UIGizmoTransformEditor editor = this.gizmoTransform.get();

        return editor != null && editor.getSpace() == TransformSpace.LOCAL;
    }

    private Matrix4f computeGroupJacobianMatrix(ModelGroup group)
    {
        return this.computeGroupPivotMatrix(group, this.gizmoChannelSpace.get());
    }

    private Matrix4f computeGroupPivotMatrix(ModelGroup group, boolean channelSpace)
    {
        if (group == null || group.index < 0 || !(this.model.getModel() instanceof Model model))
        {
            return null;
        }

        Matrix4f pivot = new Matrix4f(this.walkGroupMatrices(model).origins.get(group.index));

        float signX = channelSpace ? -1F : 1F;

        pivot.translate(signX * group.initial.translate.x / 16F, group.initial.translate.y / 16F, group.initial.translate.z / 16F);

        return pivot;
    }

    /**
     * The group's FULL matrix (its own rotation baked in) at the same pivot,
     * used for the rotation axes. The pre-pivot origin carries only the parent's
     * orientation, so sampling it collapses the rotate axes onto the world frame
     * (rotation reads as flipped/wrong on any rotated bone).
     */
    private Matrix4f computeGroupPoseMatrix(ModelGroup group)
    {
        if (group == null || group.index < 0 || !(this.model.getModel() instanceof Model model))
        {
            return null;
        }

        Matrix4f pose = new Matrix4f(this.walkGroupMatrices(model).matrices.get(group.index));

        pose.translate(group.initial.translate.x / 16F, group.initial.translate.y / 16F, group.initial.translate.z / 16F);

        return pose;
    }

    private Matrix4f computeArmorSlotMatrix(ModelGroup group)
    {
        UIGizmoTransformEditor editor = this.gizmoTransform.get();
        Transform transform = editor == null ? null : editor.getTransform();
        Matrix4f pose = this.computeGroupPoseMatrix(group);

        if (transform == null || pose == null)
        {
            return null;
        }

        pose.rotateY(MathUtils.PI);

        if (this.gizmoItemSlot.get())
        {
            this.applyItemSlotFrame(pose);
        }

        pose.translate(transform.translate.x, transform.translate.y, transform.translate.z);

        if (this.gizmoCubeLocalSpace())
        {
            pose.rotateZ(transform.rotate.z);
            pose.rotateY(transform.rotate.y);
            pose.rotateX(transform.rotate.x);
        }

        return pose;
    }

    private void applyItemSlotFrame(Matrix4f matrix)
    {
        matrix.rotateX(MathUtils.toRad(90F));
        matrix.rotateY(MathUtils.PI);
        matrix.translate(0F, 0.125F, 0F);
    }

    @Override
    public void render(UIContext context)
    {
        boolean firstPerson = this.firstPerson.get();

        this.grid = !this.isFirstPersonPov();

        super.render(context);

        if (firstPerson)
        {
            this.renderFirstPersonHint(context);
        }

        this.renderPickingStencil(context);

        if (this.canShowGizmo())
        {
            this.gizmo.renderGizmo(context);
            this.gizmo.update(context);
        }

        this.renderGizmoHover(context);

        if (this.canShowGizmo())
        {
            this.gizmo.renderSphereHighlight(context);
        }

        this.renderHoveredName(context);
    }

    /**
     * The bone the picking stencil resolved under the cursor, or null when the
     * cursor isn't over a bone of the edited model. Drives both the hover name
     * label and (via the panel) any hover feedback in the sidebars.
     */
    public String getHoveredGroup()
    {
        if (!this.interactive.get() || !this.gizmoStencil.hasPicked())
        {
            return null;
        }

        Pair<Form, String> picked = this.gizmoStencil.getPicked();

        return picked != null && picked.a == this.pickingForm && picked.b != null && !picked.b.isEmpty() ? picked.b : null;
    }

    /** Draw the hovered bone's name as a small label by the cursor (all modes). */
    private void renderHoveredName(UIContext context)
    {
        if (!this.area.isInside(context))
        {
            return;
        }

        String bone = this.getHoveredGroup();

        if (bone == null)
        {
            return;
        }

        context.batcher.hoverLabel(context, this.area, bone);
    }

    private void renderGizmoHover(UIContext context)
    {
        if (!this.interactive.get() || !this.gizmoStencil.hasPicked())
        {
            return;
        }

        Texture texture = this.gizmoStencil.getFramebuffer().getMainTexture();
        int w = texture.width;
        int h = texture.height;

        ShaderProgram previewProgram = BBSShaders.getPickerPreviewProgram();
        Uniform target = previewProgram.getUniform("Target");

        if (target != null)
        {
            target.set(this.gizmoStencil.getIndex());
        }

        Uniform highlight = previewProgram.getUniform("HighlightColor");

        if (highlight != null)
        {
            int color = BBSSettings.stencilHighlightColor.get();

            highlight.set(Colors.getR(color), Colors.getG(color), Colors.getB(color), Colors.getA(color));
        }

        RenderSystem.enableBlend();
        context.batcher.texturedBox(BBSShaders::getPickerPreviewProgram, texture.id, Colors.WHITE, 0, 0, context.menu.width, context.menu.height, 0, h, w, 0, w, h);
    }

    /**
     * Render the model and the gizmo handles into the picking framebuffer, then
     * read the pixel under the cursor. Runs every frame in the UI pass, mirroring
     * the model block panel. In model mode each cube/mesh is drawn as its own VAO
     * with its own index (per-element picking); otherwise the whole model is drawn
     * per-bone (the bone posing/hover path shared with animation mode).
     */
    private void renderPickingStencil(UIContext context)
    {
        if (!this.interactive.get() || this.model == null || this.model.getModel() == null)
        {
            this.gizmoStencil.clearPicking();

            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        boolean elementMode = this.elementPickable.get() && this.model.getModel() instanceof Model;

        this.gizmoStencil.setup(Link.bbs("stencil_model_editor"));

        int w = GameWindow.get().getWidth();
        int h = GameWindow.get().getHeight();
        Texture texture = this.gizmoStencil.getFramebuffer().getMainTexture();

        if (texture.width != w || texture.height != h)
        {
            this.gizmoStencil.resize(w, h);
        }

        if (elementMode && this.pickingDirty)
        {
            this.pickingVAOs.build((Model) this.model.getModel());
            this.pickingDirty = false;
        }

        this.gizmoStencilMap.setup();
        int pickingBase = this.gizmoStencilMap.objectIndex;

        this.elementIndexMap.clear();

        /* Bone picking numbers the whole model up front; per-element picking fills
         * the maps as it draws each element (see renderElementStencil). */
        if (!elementMode)
        {
            this.model.fillStencilMap(this.gizmoStencilMap, this.pickingForm, this.model.config.bones::getPicking);
        }

        context.batcher.flush();
        this.gizmoStencil.render(this.gizmoStencilMap, () ->
        {
            if (elementMode)
            {
                this.renderElementStencil(context, pickingBase);
            }
            else
            {
                this.renderStencilModel(context, pickingBase);
            }

            if (this.canShowGizmo())
            {
                Gizmo.INSTANCE.renderStencilInterface(context, this.gizmoProjection, this.area, this.gizmoStencilMap);
            }

            this.gizmoStencil.pick(Mouse.getX(), h - mc.displayHeight + Mouse.getY());
        });
    }

    /**
     * Shared setup for a picking pass: depth test on, the camera projection/view
     * and the model's Y-flip applied to a fresh stack. Pair with {@link #endStencilPass}.
     */
    private MatrixStack beginStencilPass(UIContext context)
    {
        RenderStates.depthLequal();

        this.setupPosition();
        this.setupViewport(context);

        MatrixStackUtils.cacheMatrices();
        RenderSystem.setProjectionMatrix(this.camera.projection, VertexSorter.BY_Z);

        MatrixStack stack = new MatrixStack();

        MatrixStackUtils.multiply(stack, this.camera.view);
        stack.translate(-this.camera.position.x, -this.camera.position.y, -this.camera.position.z);

        if (this.firstPerson.get())
        {
            this.applyFirstPersonFrame(stack);
            MatrixStackUtils.applyTransform(stack, this.firstPersonSlot.get().transform);
        }
        else
        {
            this.applyConfigScale(stack);
            stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
        }

        return stack;
    }

    private void endStencilPass()
    {
        Minecraft mc = Minecraft.getMinecraft();

        RenderSystem.viewport(0, 0, GameWindow.get().getFramebufferWidth(), GameWindow.get().getFramebufferHeight());
        MatrixStackUtils.restoreMatrices();
        RenderStates.depthAlways();
    }

    private void renderStencilModel(UIContext context, int pickingBase)
    {
        if (this.firstPerson.get())
        {
            ArmorSlot slot = this.firstPersonSlot.get();

            if (slot == null || slot.group == null || slot.group.isEmpty())
            {
                return;
            }

            this.setArmVisibility(this.model, slot.group);
        }

        MatrixStack stack = this.beginStencilPass(context);

        ShaderProgram picker = BBSShaders.getPickerModelsProgram();
        Uniform target = picker.getUniform("Target");

        if (target != null)
        {
            target.set(pickingBase);
        }

        this.drawModel(stack, () -> picker, this.gizmoStencilMap);

        this.endStencilPass();

        if (this.firstPerson.get())
        {
            this.restoreArmVisibility(this.model);
        }
    }

    /**
     * The per-element picking pass (model mode): walk the model and draw each
     * cube/mesh as its own VAO tagged with its own stencil index, filling both the
     * stencil map (index → owning group, so hover names and shift/bone picking keep
     * working) and {@link #elementIndexMap} (index → the specific element). This is
     * what makes a plain click resolve to an individual cube or mesh.
     */
    private void renderElementStencil(UIContext context, int pickingBase)
    {
        if (!(this.model.getModel() instanceof Model model))
        {
            return;
        }

        MatrixStack stack = this.beginStencilPass(context);

        ShaderProgram picker = BBSShaders.getPickerModelsProgram();
        Uniform target = picker.getUniform("Target");

        if (target != null)
        {
            target.set(pickingBase);
        }

        model.resetPose();

        if (this.posePreparer != null)
        {
            this.posePreparer.accept(this.model);
        }

        CubicRenderer.processRenderModel(new ElementStencilRenderer(picker, pickingBase), null, stack, model);

        this.endStencilPass();
    }

    private boolean canShowGizmo()
    {
        return this.interactive.get()
            && this.gizmoGroup.get() != null
            && BBSSettings.gizmos.get()
            && !UIBaseMenu.isHideGizmoHeld();
    }

    /* Mouse interaction */

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.area.isInside(context) && this.interactive.get())
        {
            /* Clicking the viewport blurs any focused sidebar field. Like the
             * timeline (see UIModelEditorKeyframes), this viewport consumes the
             * click before the sidebar scroll view is visited, so the sidebar's
             * own click-outside blur never runs and its fields would stay focused. */
            if (context.isFocused())
            {
                context.unfocus();
            }

            if (this.canShowGizmo() && this.gizmo.mouseClickedHandle(context))
            {
                return true;
            }

            boolean sphereHovered = this.canShowGizmo() && this.gizmo.isSphereHovered();

            /* clicking a bone selects it, but the drag still orbits the camera */
            if (!sphereHovered && context.mouseButton == 0 && this.gizmoStencil.hasPicked())
            {
                Pair<Form, String> picked = this.gizmoStencil.getPicked();

                if (picked != null && picked.a == this.pickingForm && picked.b != null && !picked.b.isEmpty())
                {
                    this.selectPicked(picked.b);
                }
            }

            if (this.canShowGizmo() && this.gizmo.mouseClickedSphere(context))
            {
                return true;
            }
        }

        return !this.isFirstPersonPov() && super.subMouseClicked(context);
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        return !this.isFirstPersonPov() && super.subMouseScrolled(context);
    }

    @Override
    protected void processInputs(UIContext context)
    {
        if (this.isFirstPersonPov())
        {
            this.dragging = 0;

            return;
        }

        super.processInputs(context);
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        boolean consumed = this.gizmo.mouseReleased(context);

        this.gizmo.stop();

        return super.subMouseReleased(context) || consumed;
    }

    /* GizmoViewport implementation */

    @Override
    public StencilFormFramebuffer getGizmoStencil()
    {
        return this.gizmoStencil;
    }

    @Override
    public Matrix4f getGizmoProjection()
    {
        return this.gizmoProjection;
    }

    @Override
    public Area getGizmoArea()
    {
        return this.area;
    }

    @Override
    public boolean startGizmo(UIContext context, int stencilIndex)
    {
        UIGizmoTransformEditor transform = this.gizmoTransform.get();
        GizmoDrag drag = this.buildGizmoDrag();

        if (transform == null || drag == null)
        {
            return false;
        }

        return Gizmo.INSTANCE.start(stencilIndex, context.mouseX, context.mouseY, transform, drag);
    }

    @Override
    public void pickGizmoForm(UIContext context, Form form, String bone)
    {
        if (form == this.pickingForm && bone != null && !bone.isEmpty())
        {
            this.selectPicked(bone);
        }
    }

    private void selectPicked(String bone)
    {
        if (this.elementPickable.get() && !Window.isShiftPressed() && UIModelModeEditor.GEOMETRY_EDITING_ENABLED)
        {
            ModelEditorPickingVAOs.Element element = this.elementIndexMap.get(this.gizmoStencil.getIndex());

            if (element != null)
            {
                this.elementPicker.accept(new PickedElement(element.group, element.cube, element.mesh));

                return;
            }
        }

        this.bonePicker.accept(bone);
    }

    public GizmoDrag buildGizmoDrag()
    {
        ModelGroup group = this.gizmoGroup.get();

        if (group == null || this.model == null || !(this.model.getModel() instanceof Model model))
        {
            return null;
        }

        GizmoDrag drag = GizmoDrag.fromRenderedGizmo(this.camera, this.area);

        if (drag == null)
        {
            return null;
        }

        if (this.firstPerson.get())
        {
            return this.buildFirstPersonGizmoDrag(drag);
        }

        if (this.gizmoArmorSlot.get())
        {
            return this.buildArmorSlotGizmoDrag(drag, group);
        }

        if (this.gizmoElement.get())
        {
            return this.buildElementGizmoDrag(drag, model, group);
        }

        drag.setJacobian(GizmoDrag.computeTranslateJacobian(
            group.initial,
            () -> this.sampleGroupOrigin(group).getTranslation(new Vector3f())
        ));
        drag.setRotateAxes(GizmoDrag.computeRotateAxes(
            group.initial,
            () -> MatrixStackUtils.stripScale(this.sampleGroupPose(group))
        ));

        return drag;
    }

    private GizmoDrag buildFirstPersonGizmoDrag(GizmoDrag drag)
    {
        ArmorSlot slot = this.firstPersonSlot.get();

        if (slot == null)
        {
            return null;
        }

        MatrixStack stack = new MatrixStack();

        this.applyFirstPersonFrame(stack);

        Transform transform = slot.transform;
        Matrix4f world = stack.peek().getPositionMatrix();
        Matrix4f oriented = this.computeFirstPersonSlotMatrix();

        this.setNormalizedAxes(drag.gizmoWorldAxes, oriented);
        drag.setJacobian(GizmoDrag.computeTranslateJacobian(transform, () -> world.transformPosition(new Vector3f(transform.translate))));
        drag.setRotateAxes(GizmoDrag.computeRotateAxes(transform, () -> MatrixStackUtils.stripScale(this.cubeWorldRotation(world, transform))));

        return drag;
    }

    private GizmoDrag buildElementGizmoDrag(GizmoDrag drag, Model model, ModelGroup group)
    {
        UIGizmoTransformEditor editor = this.gizmoTransform.get();
        Transform transform = editor == null ? null : editor.getTransform();

        if (transform == null || group.index < 0 || group.index >= this.walkGroupMatrices(model).matrices.size())
        {
            return null;
        }

        Matrix4f world = new Matrix4f().rotateY(MathUtils.PI).mul(this.walkGroupMatrices(model).matrices.get(group.index));
        Matrix4f oriented = this.gizmoCubeLocalSpace() ? this.cubeWorldRotation(world, transform) : new Matrix4f(world);

        this.setNormalizedAxes(drag.gizmoWorldAxes, oriented);

        drag.setJacobian(GizmoDrag.computeTranslateJacobian(
            transform,
            () -> world.transformPosition(new Vector3f(transform.translate).div(16F))
        ));
        drag.setRotateAxes(GizmoDrag.computeRotateAxes(
            transform,
            () -> MatrixStackUtils.stripScale(this.cubeWorldRotation(world, transform))
        ));

        return drag;
    }

    private GizmoDrag buildArmorSlotGizmoDrag(GizmoDrag drag, ModelGroup group)
    {
        UIGizmoTransformEditor editor = this.gizmoTransform.get();
        Transform transform = editor == null ? null : editor.getTransform();
        Matrix4f pose = this.computeGroupPoseMatrix(group);

        if (transform == null || pose == null)
        {
            return null;
        }

        Matrix4f world = new Matrix4f().rotateY(MathUtils.PI).mul(pose).rotateY(MathUtils.PI);

        if (this.gizmoItemSlot.get())
        {
            this.applyItemSlotFrame(world);
        }

        Matrix4f oriented = this.gizmoCubeLocalSpace() ? this.cubeWorldRotation(world, transform) : new Matrix4f(world);

        this.setNormalizedAxes(drag.gizmoWorldAxes, oriented);

        drag.setJacobian(GizmoDrag.computeTranslateJacobian(
            transform,
            () -> world.transformPosition(new Vector3f(transform.translate))
        ));
        drag.setRotateAxes(GizmoDrag.computeRotateAxes(
            transform,
            () -> MatrixStackUtils.stripScale(this.cubeWorldRotation(world, transform))
        ));

        return drag;
    }

    /** Copy a matrix's 3x3 into {@code target} with unit-length columns (the gizmo's world axes convention). */
    private void setNormalizedAxes(Matrix3f target, Matrix4f source)
    {
        Matrix3f axes = source.get3x3(new Matrix3f());
        Vector3f column = new Vector3f();

        for (int i = 0; i < 3; i++)
        {
            axes.getColumn(i, column);

            if (column.lengthSquared() > 1.0E-8F)
            {
                axes.setColumn(i, column.normalize());
            }
        }

        target.set(axes);
    }

    private Matrix4f cubeWorldRotation(Matrix4f world, Transform transform)
    {
        return new Matrix4f(world)
            .rotateZ(transform.rotate.z)
            .rotateY(transform.rotate.y)
            .rotateX(transform.rotate.x);
    }

    private Matrix4f sampleGroupOrigin(ModelGroup group)
    {
        Matrix4f origin = this.computeGroupJacobianMatrix(group);

        return origin == null ? new Matrix4f() : new Matrix4f().rotateY(MathUtils.PI).mul(origin);
    }

    private Matrix4f sampleGroupPose(ModelGroup group)
    {
        Matrix4f pose = this.computeGroupPoseMatrix(group);

        return pose == null ? new Matrix4f() : new Matrix4f().rotateY(MathUtils.PI).mul(pose);
    }

    /**
     * A viewport element pick: the group whose geometry was hit and, within it,
     * the specific cube or mesh (exactly one of the two is non-null).
     */
    @Desugar
    public record PickedElement(ModelGroup group, ModelCube cube, ModelMesh mesh)
    {}

    /**
     * Draws the model's cubes and meshes into the picking stencil, each as its own
     * VAO with its own index. The render walk applies the group transforms (the
     * default {@code applyGroupTransformations}); the VAOs hold group-local
     * geometry. Every element is registered in the stencil map as its owning group
     * (so hover names and shift/bone picking keep working) and in
     * {@link #elementIndexMap} as itself.
     */
    private class ElementStencilRenderer implements ICubicRenderer
    {
        private final ShaderProgram picker;
        private final int pickingBase;

        public ElementStencilRenderer(ShaderProgram picker, int pickingBase)
        {
            this.picker = picker;
            this.pickingBase = pickingBase;
        }

        @Override
        public boolean renderGroup(BufferBuilder builder, MatrixStack stack, ModelGroup group, Model model)
        {
            ModelInstance instance = UIModelEditorRenderer.this.model;
            Link fallback = instance.getTexture();
            boolean ignoreMaterials = instance.materials.size() <= 1;

            for (ModelEditorPickingVAOs.Element element : UIModelEditorRenderer.this.pickingVAOs.get(group))
            {
                String material = element.mesh != null ? element.mesh.material : "";
                Link link = ignoreMaterials ? fallback : instance.getMaterialTexture(material, fallback);

                if (link != null)
                {
                    BBSModClient.getTextures().bindTexture(link);
                }

                /* addPicking assigns this element's index and advances the map's
                 * running counter; the picker shader colours it Target + light, so
                 * light is that index minus the shared base. */
                int index = UIModelEditorRenderer.this.gizmoStencilMap.objectIndex;

                UIModelEditorRenderer.this.gizmoStencilMap.addPicking(UIModelEditorRenderer.this.pickingForm, element.group.id);
                UIModelEditorRenderer.this.elementIndexMap.put(index, element);

                ModelVAORenderer.render(this.picker, element.vao, stack, 1F, 1F, 1F, 1F, index - this.pickingBase, OverlayTexture.DEFAULT_UV);
            }

            return false;
        }
    }
}
