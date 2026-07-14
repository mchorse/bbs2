package mchorse.bbs_mod.ui.model_editor;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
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
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.ui.framework.elements.utils.UIModelRenderer;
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
import mchorse.bbs_mod.utils.pose.Transform;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The model editor's viewport: renders the working-copy model instance with
 * an orbit camera. In model mode it also hosts the transform gizmo and bone
 * picking — the model and the gizmo handles render into a picking stencil
 * every frame (the model block panel's UI-space stencil pattern), clicking a
 * bone selects it and the gizmo handles/hotkeys drag the group's transform.
 */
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

    /* First-person preview (configuration mode's first-person tab): while active,
     * the orbit viewport is replaced by a first-person view of the configured arm
     * — the fixed 70° hand camera plus the vanilla rest-pose arm placement, then
     * BBS's own renderArm recipe (a Y flip, the slot transform, only the slot's
     * subtree visible). One hand at a time; picking, the gizmo and orbit input are
     * all off while it's active. */
    private Supplier<Boolean> firstPerson = () -> false;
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

    /** Marker form for the stencil map — picked pairs with this form are bones of the edited model. */
    private final ModelForm pickingForm = new ModelForm();

    public UIModelEditorRenderer()
    {
        /* Sample gear for the armor / held-items previews: full diamond armor,
         * a diamond sword in the main hand and a golden one in the off hand. */
        this.equipmentEntity.setEquipmentStack(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        this.equipmentEntity.setEquipmentStack(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        this.equipmentEntity.setEquipmentStack(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        this.equipmentEntity.setEquipmentStack(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        this.equipmentEntity.setEquipmentStack(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        this.equipmentEntity.setEquipmentStack(EquipmentSlot.OFFHAND, new ItemStack(Items.GOLDEN_SWORD));
    }

    /**
     * Hook up the armor / held-items preview: while {@code showArmor} /
     * {@code showItems} report true (the panel toggles them per active config
     * tab), the model's configured armor / item slots render the sample gear.
     */
    public void setupEquipmentPreview(Supplier<Boolean> showArmor, Supplier<Boolean> showItems)
    {
        this.showArmor = showArmor;
        this.showItems = showItems;
    }

    /**
     * Hook up the first-person preview: while {@code active} reports true (the
     * first-person config tab is open), the orbit viewport is replaced by a
     * first-person view of the configured arm — {@code slot} is the active hand's
     * attachment slot and {@code mainHand} which arm it is (its rest placement is
     * mirrored on X for the off hand). Picking, the gizmo and orbit input are all
     * off while it's active.
     */
    public void setupFirstPersonPreview(Supplier<Boolean> active, Supplier<ArmorSlot> slot, Supplier<Boolean> mainHand)
    {
        this.firstPerson = active;
        this.firstPersonSlot = slot;
        this.firstPersonMainHand = mainHand;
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

    /**
     * Flag the per-element picking buffers for a rebuild — call after any
     * geometry change (the same trigger as {@code ModelEditorData.rebuildBuffers}).
     * The rebuild itself happens lazily in the next picking pass, on the render
     * thread.
     */
    public void markPickingDirty()
    {
        this.pickingDirty = true;
    }

    /**
     * Hook that poses the model for this frame after the bind pose reset —
     * the sneaking pose preview in configuration mode, the playing animation
     * in animation mode. Null (or a no-op) keeps the plain bind pose.
     */
    public void setPosePreparer(Consumer<ModelInstance> posePreparer)
    {
        this.posePreparer = posePreparer;
    }

    /**
     * Hook up the interaction: whether picking/gizmo are active at all, which
     * group the gizmo edits, the transform editor it drags, what happens when
     * a bone gets clicked, and whether the gizmo edits an animation channel
     * (as opposed to the bone's rest transform) — the latter flips the sign
     * convention the translate Jacobian must use (see
     * {@link #computeGroupJacobianMatrix}).
     */
    public void setupGizmo(Supplier<Boolean> interactive, Supplier<ModelGroup> group, Supplier<UIGizmoTransformEditor> transform, Consumer<String> bonePicker, Supplier<Boolean> channelSpace)
    {
        this.interactive = interactive;
        this.gizmoGroup = group;
        this.gizmoTransform = transform;
        this.bonePicker = bonePicker;
        this.gizmoChannelSpace = channelSpace;
    }

    /**
     * Mint a bare (invisible) gizmo controller wired to this viewport's drag
     * source: it drives the rendered gizmo from keybinds and handles with no
     * trackpad rows of its own. Every host in the model editor — the group,
     * cube and mesh sections in model mode, the sneaking-pose and armor/item
     * slot editors in config mode — needs the same three bits of wiring, so
     * this hands them out in one call:
     *
     * <ul>
     *   <li>{@code gate} gates the G/S/R keybinds, so several controllers can
     *   coexist in one element tree and only the one whose selection is live
     *   responds (see {@link UIGizmoTransformEditor#enableHotkeys(Supplier)});</li>
     *   <li>{@code onChange} is the post-edit callback; the pre-edit one is a
     *   no-op, as these hosts edit a proxy transform in place;</li>
     *   <li>the hotkey drag is always this renderer's {@link #buildGizmoDrag()}.</li>
     * </ul>
     *
     * <p>The caller adds the controller to its own tree and may chain the
     * optional {@link UIGizmoTransformEditor#editStart(Runnable)} and
     * {@link UIGizmoTransformEditor#disableCtrlUniformScale()} hooks.</p>
     */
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

    /**
     * Whether the gizmo edits a pivoted element (a cube or a mesh) rather than a
     * group. When true the gizmo sits at the element's pivot and its transform
     * editor drives the element's own move/rotate — read straight off the active
     * transform's proxy (translate = pivot in model units, rotate = radians), so
     * cubes and meshes share the same placement and drag math. The owning group
     * still comes from {@code gizmoGroup}.
     */
    public void setGizmoElement(Supplier<Boolean> element)
    {
        this.gizmoElement = element;
    }

    /**
     * Whether the gizmo edits a configured armor/item slot's transform (configuration
     * mode's armor / held-items tabs). When {@code slot} is true the gizmo sits where
     * the gear renders — the slot's bone matrix plus the slot's own offset — and its
     * transform editor drives the slot's {@link Transform} directly (translate in
     * blocks, rotate in radians). The slot's bone comes from {@code gizmoGroup}.
     *
     * <p>{@code item} distinguishes a held-item slot from an armor one: held items are
     * placed on their bone through an extra frame ({@code rotateX(90)·rotateY(180)·
     * translate(0,0.125,0)}, see {@link ModelEquipmentRenderer#renderItems}) that armor
     * does not have, so the gizmo must carry it too or its axes come out swapped.</p>
     */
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

        GameRenderer gameRenderer = MinecraftClient.getInstance().gameRenderer;

        gameRenderer.getLightmapTextureManager().enable();
        gameRenderer.getOverlayTexture().setupOverlayColor();

        BBSModClient.getTextures().bindTexture(model.getTexture());

        Supplier<ShaderProgram> shader = model.isVAORendered()
            ? BBSShaders::getModel
            : GameRenderer::getRenderTypeEntityTranslucentCullProgram;

        stack.push();
        stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));

        this.drawModel(stack, shader, null);
        this.captureGizmo(stack);

        gameRenderer.getLightmapTextureManager().disable();
        gameRenderer.getOverlayTexture().teardownOverlayColor();
        RenderSystem.disableBlend();

        if (!model.config.culling.get())
        {
            RenderSystem.enableCull();
        }

        /* Equipment renders AFTER the model's lightmap/overlay/blend are torn down —
         * exactly as ModelFormRenderer does. The vanilla armor cutout layer re-enables
         * the lightmap in its own phase, which only rebinds the correct texture if the
         * manager was disabled first (else the armor samples whatever the model shader
         * left bound and comes out unlit/invisible). Still inside the Y-flipped stack. */
        this.renderEquipmentPreview(stack);

        stack.pop();
    }

    @Override
    protected void setupViewport(UIContext context)
    {
        super.setupViewport(context);

        if (this.firstPerson.get())
        {
            /* The first-person arm renders in view space at the camera origin, like
             * the game's hand pass (matrices.loadIdentity()). Override the orbit
             * camera to identity here — after super set the fixed 70° perspective —
             * without touching the persisted orbit rotation/distance, so the other
             * tabs' orbit view is preserved when switching back. */
            this.camera.view.identity();
            this.camera.position.set(0, 0, 0);
        }
    }

    /**
     * Render the configured first-person arm the way the game does: the vanilla
     * rest-pose hand placement ({@code HeldItemRenderer.renderArmHoldingItem} with
     * no swing or equip offset), then BBS's own recipe from {@code
     * ModelFormRenderer.renderArm} — a Y flip, the slot transform, and only the
     * slot's bone subtree visible. The camera is the fixed 70° hand view (set up in
     * {@link #setupViewport}), so the arm sits where it will in first person and the
     * slot transform can be dialled in against a faithful preview.
     */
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

        GameRenderer gameRenderer = MinecraftClient.getInstance().gameRenderer;

        gameRenderer.getLightmapTextureManager().enable();
        gameRenderer.getOverlayTexture().setupOverlayColor();

        BBSModClient.getTextures().bindTexture(model.getTexture());

        Supplier<ShaderProgram> shader = model.isVAORendered()
            ? BBSShaders::getModel
            : GameRenderer::getRenderTypeEntityTranslucentCullProgram;

        /* only the slot's bone and its descendants render as the arm, exactly like renderArm */
        this.setArmVisibility(model, slot.group);

        stack.push();
        this.applyFirstPersonArmPlacement(stack, this.firstPersonMainHand.get());
        stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
        MatrixStackUtils.applyTransform(stack, slot.transform);

        this.drawModel(stack, shader, null);

        stack.pop();

        this.restoreArmVisibility(model);

        gameRenderer.getLightmapTextureManager().disable();
        gameRenderer.getOverlayTexture().teardownOverlayColor();
        RenderSystem.disableBlend();

        if (!model.config.culling.get())
        {
            RenderSystem.enableCull();
        }
    }

    /**
     * The vanilla first-person arm placement at rest — {@code HeldItemRenderer.
     * renderArmHoldingItem} with swing and equip progress zero (the empty-hand
     * arm). {@code mainHand} picks the arm side; the terms are mirrored on X for
     * the off hand. This is the transform the game has applied by the time it calls
     * {@code PlayerEntityRenderer.renderArm} (which BBS hooks), so reproducing it
     * makes the preview match first person.
     */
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

    /**
     * The shared model draw: apply the previewed pose and render with the
     * given shader (the visual one, or the index picker for the stencil
     * pass). The stack must already be positioned (camera + Y-flip).
     */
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

    /**
     * Render the sample gear onto the model's configured armor / item slots while
     * the matching config tab is open. Mirrors {@code ModelFormRenderer}'s
     * equipment pass — capture the bone matrices, then place each piece at its
     * slot bone — and runs inside the same Y-flipped stack the model drew in.
     * Needs a client world (the vanilla armor renderer reads its registry for
     * trims, the item renderer wants one), so it no-ops without one.
     */
    private void renderEquipmentPreview(MatrixStack stack)
    {
        boolean armor = this.showArmor.get();
        boolean items = this.showItems.get();
        ModelInstance model = this.model;

        if ((!armor && !items) || model == null || model.getModel() == null)
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.world == null)
        {
            return;
        }

        this.equipmentEntity.setWorld(mc.world);

        int light = LightmapTextureManager.pack(15, 15);

        model.captureMatrices(this.equipmentBones);

        if (items)
        {
            ModelEquipmentRenderer.renderItems(this.equipmentBones, stack, this.equipmentEntity, model, EquipmentSlot.MAINHAND, ModelTransformationMode.THIRD_PERSON_RIGHT_HAND, model.config.itemsMain.getSlots(), Color.white(), OverlayTexture.DEFAULT_UV, light);
            ModelEquipmentRenderer.renderItems(this.equipmentBones, stack, this.equipmentEntity, model, EquipmentSlot.OFFHAND, ModelTransformationMode.THIRD_PERSON_LEFT_HAND, model.config.itemsOff.getSlots(), Color.white(), OverlayTexture.DEFAULT_UV, light);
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
     * one coordinate frame. Must run inside the model's Y-flipped stack.
     */
    private void captureGizmo(MatrixStack stack)
    {
        if (!this.canShowGizmo())
        {
            return;
        }

        ModelGroup group = this.gizmoGroup.get();
        Matrix4f origin;

        if (this.gizmoArmorSlot.get())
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

    /**
     * The group's rotation PIVOT matrix (its on-screen position), in the model's
     * pre Y-flip space, with this frame's pose applied. The walk captures the
     * origin BEFORE the pivot move, and that pre-pivot origin does not shift with
     * the group's own translate (translateGroup uses current − initial, which is
     * invariant when the Jacobian perturbs initial). Adding the group's translate
     * offset — exactly as CubicRenderer's attachment matrices do — moves it to
     * the real pivot, which is both where the gizmo belongs and the point whose
     * motion makes the translate Jacobian non-degenerate.
     */
    private Matrix4f computeGroupMatrix(ModelGroup group)
    {
        return this.computeGroupPivotMatrix(group, false);
    }

    /**
     * A pivoted element's (cube or mesh) pivot matrix (pre Y-flip): its owning
     * group's full render matrix — where the element is actually drawn —
     * translated to the element's pivot, read off the active transform's proxy
     * (translate = pivot in model units, rotate = radians). In LOCAL space it's
     * also turned by the element's own rotation, so the gizmo's handles and rings
     * sit on the element's own axes (rotate it and the gizmo rotates with it); in
     * PARENT/WORLD space the rotation is skipped so the handles stay on the owning
     * group's (parent) axes. The translate Jacobian always maps to group space, so
     * dragging a handle moves the element along whichever axis the space picked.
     * The rotation is applied about the pivot, so it doesn't shift the gizmo's
     * origin (still the pivot the Jacobian samples).
     */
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

    /**
     * Whether the element gizmo orients to the element's OWN rotation. Only LOCAL space
     * does (the cube's rotated axes); PARENT keeps the owning group's axes and
     * WORLD the world axes — for this editor both of those are the group frame, so
     * neither applies the cube's own rotation. Matches {@link TransformSpace}: LOCAL
     * = own axes, PARENT = parent axes, WORLD = world axes.
     */
    private boolean gizmoCubeLocalSpace()
    {
        UIGizmoTransformEditor editor = this.gizmoTransform.get();

        return editor != null && editor.getSpace() == TransformSpace.LOCAL;
    }

    /**
     * The same pivot matrix, but for the translate Jacobian. The pre-pivot
     * origin is invariant when the Jacobian perturbs {@code group.initial}, so
     * the pivot offset added here is what makes the Jacobian non-degenerate —
     * which means it must move the way the EDITED translate actually moves the
     * bone. When editing an animation channel the renderer applies it through
     * {@code ICubicRenderer.translateGroup}, which negates local X (while
     * {@code moveToGroupPivot}, used for the rest transform in model mode, does
     * not). Matching that sign here is what keeps X drags — and the X part of
     * screen-space translate — from coming out flipped.
     */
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

    /**
     * A configured armor/item slot's gizmo matrix (pre Y-flip): its bone's pose matrix,
     * turned by the equipment render's own Y flip (the gear renders on captureMatrices'
     * bone matrix, which bakes a second rotateY(PI)), then — for a held item — the extra
     * item frame, then offset by the slot's own transform. That transform is edited in
     * the equipment renderer's units — translate in blocks (no /16), rotate in radians —
     * so it maps 1:1 to how ModelEquipmentRenderer places the piece. LOCAL space also
     * turns the gizmo by the slot's rotation so the handles ride the gear; PARENT/WORLD
     * keep the bone's axes.
     */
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

    /**
     * The extra placement a held item gets on its bone before its slot transform, on top
     * of the shared armor/bone frame — {@code rotateX(90)·rotateY(180)·translate(0,0.125,0)},
     * lifted verbatim from {@link ModelEquipmentRenderer#renderItems}. Armor skips it (it
     * only adds a post-transform {@code rotateX(180)} to the mesh, which the slot frame
     * ignores). Without this the item gizmo runs in the armor frame, so its X reads
     * inverted and Y/Z swap — the "swapped gizmo" symptom.
     */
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

        /* the first-person preview has no ground grid */
        this.grid = !firstPerson;

        super.render(context);

        if (firstPerson)
        {
            /* the preview is a fixed, non-interactive view — no picking, gizmo or hover */
            this.gizmoStencil.clearPicking();
            this.renderFirstPersonHint(context);

            return;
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

        FontRenderer font = context.batcher.getFont();
        int tw = font.getWidth(bone);
        int x = MathUtils.clamp(context.mouseX + 12, this.area.x, this.area.ex() - tw - 4);
        int y = MathUtils.clamp(context.mouseY - 4, this.area.y, this.area.ey() - font.getHeight() - 2);

        context.batcher.box(x - 3, y - 2, x + tw + 3, y + font.getHeight() + 1, Colors.A75);
        context.batcher.text(bone, x, y, Colors.WHITE);
    }

    /**
     * Highlight whatever the picking stencil resolved under the cursor — a
     * hovered bone or gizmo handle — by repainting the picking framebuffer
     * through the picker-preview shader, which recolours the pixels matching
     * the picked index. The same overlay the film/form/model-block editors draw
     * (it was missing here entirely). Not gated on the gizmo being shown, so a
     * bone highlights on hover before it's ever selected.
     */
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
        GlUniform target = previewProgram.getUniform("Target");

        if (target != null)
        {
            target.set(this.gizmoStencil.getIndex());
        }

        GlUniform highlight = previewProgram.getUniform("HighlightColor");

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

        MinecraftClient mc = MinecraftClient.getInstance();
        boolean elementMode = this.elementPickable.get() && this.model.getModel() instanceof Model;

        this.gizmoStencil.setup(Link.bbs("stencil_model_editor"));

        int w = mc.getWindow().getWidth();
        int h = mc.getWindow().getHeight();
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

        /* The base id pickable objects are numbered from — the picker shader adds
         * each object's index to it, so the stencil render must colour with the
         * same base. Captured before the map's running index advances. */
        int pickingBase = this.gizmoStencilMap.objectIndex;

        this.elementIndexMap.clear();

        /* Bone picking numbers the whole model up front; per-element picking fills
         * the maps as it draws each element (see renderElementStencil). */
        if (!elementMode)
        {
            this.model.fillStencilMap(this.gizmoStencilMap, this.pickingForm);
        }

        context.batcher.flush();
        this.gizmoStencil.apply();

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

        this.gizmoStencil.pick((int) mc.mouse.getX(), (int) (h - mc.mouse.getY()));
        this.gizmoStencil.unbind(this.gizmoStencilMap);

        mc.getFramebuffer().beginWrite(true);
    }

    /**
     * Shared setup for a picking pass: depth test on, the camera projection/view
     * and the model's Y-flip applied to a fresh stack. Pair with {@link #endStencilPass}.
     */
    private MatrixStack beginStencilPass(UIContext context)
    {
        RenderSystem.depthFunc(GL11.GL_LEQUAL);

        this.setupPosition();
        this.setupViewport(context);

        MatrixStackUtils.cacheMatrices();
        RenderSystem.setProjectionMatrix(this.camera.projection, VertexSorter.BY_Z);

        MatrixStack stack = new MatrixStack();

        MatrixStackUtils.multiply(stack, this.camera.view);
        stack.translate(-this.camera.position.x, -this.camera.position.y, -this.camera.position.z);
        stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));

        return stack;
    }

    private void endStencilPass()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        RenderSystem.viewport(0, 0, mc.getWindow().getFramebufferWidth(), mc.getWindow().getFramebufferHeight());
        MatrixStackUtils.restoreMatrices();
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
    }

    /**
     * Draw the whole model into the picking framebuffer with the index picker
     * shader, colouring every bone with {@code Target + group.index}: {@code Target}
     * is the base the pick map numbers bones from, so it must be set here or the
     * ids won't match the map (it otherwise carries over from an unrelated pass and
     * every bone resolves to the wrong entry — or none).
     */
    private void renderStencilModel(UIContext context, int pickingBase)
    {
        MatrixStack stack = this.beginStencilPass(context);

        ShaderProgram picker = BBSShaders.getPickerModelsProgram();
        GlUniform target = picker.getUniform("Target");

        if (target != null)
        {
            target.set(pickingBase);
        }

        this.drawModel(stack, () -> picker, this.gizmoStencilMap);

        this.endStencilPass();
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
        GlUniform target = picker.getUniform("Target");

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
        if (this.firstPerson.get())
        {
            /* the first-person preview is a fixed camera — no orbit, picking or gizmo */
            return false;
        }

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

        return super.subMouseClicked(context);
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

    /**
     * Route a viewport click that landed on the bone {@code bone}. In model mode
     * a plain click drills into the individual cube/mesh the picking stencil
     * resolved under the cursor ({@link #elementIndexMap}); holding shift — or any
     * other mode — selects the bone/group itself.
     */
    private void selectPicked(String bone)
    {
        if (this.elementPickable.get() && !Window.isShiftPressed())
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

    /**
     * Ray-drag context for the group gizmo. Group transforms live in model
     * units (16 per block) inside the parent's space, so translation deltas
     * are mapped through a numerically sampled Jacobian, and the rotation
     * axes are recovered from the group's actual pivot matrix — both sampled
     * by re-walking the model's matrices with the transform perturbed.
     */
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

    /**
     * Ray-drag context for a pivoted element's (cube or mesh) gizmo. The edited
     * transform is the element's proxy — its {@code translate} is the pivot (in
     * model units, so /16 to reach the world) and its {@code rotate} the element's
     * own euler — both mapped through the owning group's render frame. Translate
     * moves the whole element; rotate spins it about its pivot.
     */
    private GizmoDrag buildElementGizmoDrag(GizmoDrag drag, Model model, ModelGroup group)
    {
        UIGizmoTransformEditor editor = this.gizmoTransform.get();
        Transform transform = editor == null ? null : editor.getTransform();

        if (transform == null || group.index < 0 || group.index >= this.walkGroupMatrices(model).matrices.size())
        {
            return null;
        }

        Matrix4f world = new Matrix4f().rotateY(MathUtils.PI).mul(this.walkGroupMatrices(model).matrices.get(group.index));

        /* Orient the handles from the CURRENT space here, not off the last-rendered
         * gizmo: a hotkey op forces WORLD before the next frame draws, so the
         * rendered placement still carries the previous space's rotation for a
         * frame — reading it would drag along stale local axes while the space
         * already reads WORLD. LOCAL follows the cube's own rotation; WORLD/PARENT
         * stay on the owning group's axes. */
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

    /**
     * Ray-drag context for a configured armor/item slot's gizmo. The edited transform is
     * the slot's own {@link Transform}: {@code translate} is the slot offset in blocks (the
     * equipment renderer applies it with no /16) and {@code rotate} the slot's euler, both
     * mapped through the slot's bone frame — its pose matrix plus the equipment render's own
     * Y flip, and for a held item the extra item frame (see {@link #computeArmorSlotMatrix}).
     * Translate moves the gear, rotate spins it about the slot origin.
     */
    private GizmoDrag buildArmorSlotGizmoDrag(GizmoDrag drag, ModelGroup group)
    {
        UIGizmoTransformEditor editor = this.gizmoTransform.get();
        Transform transform = editor == null ? null : editor.getTransform();
        Matrix4f pose = this.computeGroupPoseMatrix(group);

        if (transform == null || pose == null)
        {
            return null;
        }

        /* The slot frame in the viewport's world space: the renderer's Y flip, the bone's
         * pose matrix and the equipment render's own second Y flip. */
        Matrix4f world = new Matrix4f().rotateY(MathUtils.PI).mul(pose).rotateY(MathUtils.PI);

        /* held items carry the same extra item frame the renderer applies, so the drag
         * axes match how the item actually moves (otherwise X inverts and Y/Z swap) */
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

    /** The cube's world orientation: its owning group's frame with the cube's own Z·Y·X euler (radians) on top. */
    private Matrix4f cubeWorldRotation(Matrix4f world, Transform transform)
    {
        return new Matrix4f(world)
            .rotateZ(transform.rotate.z)
            .rotateY(transform.rotate.y)
            .rotateX(transform.rotate.x);
    }

    /**
     * The group's pivot matrix in the viewport's world space (Y-flip
     * included), recomputed from the model's current transforms. Position only —
     * feeds the translate Jacobian.
     */
    private Matrix4f sampleGroupOrigin(ModelGroup group)
    {
        Matrix4f origin = this.computeGroupJacobianMatrix(group);

        return origin == null ? new Matrix4f() : new Matrix4f().rotateY(MathUtils.PI).mul(origin);
    }

    /**
     * The group's full matrix (rotation included) in the viewport's world space
     * — feeds the rotation axes, which need the bone's own orientation.
     */
    private Matrix4f sampleGroupPose(ModelGroup group)
    {
        Matrix4f pose = this.computeGroupPoseMatrix(group);

        return pose == null ? new Matrix4f() : new Matrix4f().rotateY(MathUtils.PI).mul(pose);
    }

    /**
     * A viewport element pick: the group whose geometry was hit and, within it,
     * the specific cube or mesh (exactly one of the two is non-null).
     */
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