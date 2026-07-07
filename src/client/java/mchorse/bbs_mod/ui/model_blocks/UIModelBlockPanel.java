package mchorse.bbs_mod.ui.model_blocks;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.camera.CameraUtils;
import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.IFlightSupported;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.forms.UIFormPalette;
import mchorse.bbs_mod.ui.forms.UINestedEdit;
import mchorse.bbs_mod.ui.forms.UIToggleEditorEvent;
import mchorse.bbs_mod.ui.forms.editors.panels.widgets.UIItemStack;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggleIcons;
import mchorse.bbs_mod.ui.framework.elements.events.UIRemovedEvent;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.list.UISearchList;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.ui.framework.elements.utils.UIDraggable;
import mchorse.bbs_mod.ui.model_blocks.camera.ImmersiveModelBlockCameraController;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.GizmoInteraction;
import mchorse.bbs_mod.ui.utils.GizmoViewport;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.AABB;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.PlayerUtils;
import mchorse.bbs_mod.utils.RayTracing;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.Transform;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

public class UIModelBlockPanel extends UIDashboardPanel implements IFlightSupported, GizmoViewport
{
    public static boolean toggleRendering;

    private static final int FLAG_ENABLED = 0b1;
    private static final int FLAG_SHADOW = 0b10;
    private static final int FLAG_GLOBAL = 0b100;
    private static final int FLAG_LOOK_AT = 0b1000;

    /* The sidebar width fraction the user last dragged it to (session-only). */
    private static float sidebarWidth = 0.16F;

    public UIElement sidebar;
    public UISearchList<ModelBlockEntity> searchList;
    public UISection editor;
    public UIModelBlockEntityList modelBlocks;
    public UINestedEdit pickEdit;
    public UIToggleIcons toggles;
    public UIPropTransform transform;
    public UISection equipment;
    public UIItemStack mainHand;
    public UIItemStack offHand;
    public UIItemStack armorHead;
    public UIItemStack armorChest;
    public UIItemStack armorLegs;
    public UIItemStack armorFeet;
    public UIDraggable draggable;

    private final StencilFormFramebuffer gizmoStencil = new StencilFormFramebuffer();
    private final StencilMap gizmoStencilMap = new StencilMap();
    private final GizmoInteraction gizmo = new GizmoInteraction(this);
    private final mchorse.bbs_mod.camera.Camera gizmoCamera = new mchorse.bbs_mod.camera.Camera();
    private final Matrix4f gizmoProjection = new Matrix4f();

    private ModelBlockEntity modelBlock;
    private ModelBlockEntity hovered;
    private Vector3f mouseDirection = new Vector3f();

    private Set<ModelBlockEntity> toSave = new HashSet<>();

    private ImmersiveModelBlockCameraController cameraController;
    private UIElement keyDude;

    public UIModelBlockPanel(UIDashboard dashboard)
    {
        super(dashboard);

        this.keyDude = new UIElement().noCulling();
        this.keyDude.keys().register(Keys.MODEL_BLOCKS_MOVE_TO, () ->
        {
            MinecraftClient mc = MinecraftClient.getInstance();
            Camera camera = mc.gameRenderer.getCamera();
            BlockHitResult blockHitResult = RayTracing.rayTrace(mc.world, camera.getPos(), RayTracing.fromVector3f(this.mouseDirection), 512F);

            if (blockHitResult.getType() != HitResult.Type.MISS)
            {
                Vec3d hit = blockHitResult.getPos();
                BlockPos pos = this.modelBlock.getPos();

                this.modelBlock.getProperties().getTransform().translate.set(hit.x - pos.getX() - 0.5F, hit.y - pos.getY(), hit.z - pos.getZ() - 0.5F);
                this.fillData();
            }
        }).active(() -> this.modelBlock != null);

        this.modelBlocks = new UIModelBlockEntityList((l) -> this.fill(l.get(0), false));
        this.modelBlocks.context((menu) ->
        {
            if (this.modelBlock != null)
            {
                menu.action(Icons.MOVE_TO, UIKeys.MODEL_BLOCKS_KEYS_TELEPORT, this::teleport);
                menu.action(Icons.CAMERA, UIKeys.MODEL_BLOCKS_CONTEXT_MOVE_CAMERA, this::moveCameraToModelBlock);
            }
        });
        this.searchList = new UISearchList<>(this.modelBlocks);
        this.searchList.label(UIKeys.GENERAL_SEARCH);

        this.pickEdit = new UINestedEdit((editing) ->
        {
            UIFormPalette palette = UIFormPalette.open(this, editing, this.modelBlock.getProperties().getForm(), (f) ->
            {
                this.pickEdit.setForm(f);

                if (this.modelBlock != null)
                {
                    this.modelBlock.getProperties().setForm(f);
                }
            });

            palette.immersive();
            palette.editor.keys().register(Keys.MODEL_BLOCKS_TOGGLE_RENDERING, () -> toggleRendering = !toggleRendering);
            palette.editor.renderer.full(dashboard.getRoot());
            palette.editor.renderer.setTarget(this.modelBlock.getEntity());
            palette.editor.renderer.setRenderForm(() -> !toggleRendering);
            palette.getEvents().register(UIToggleEditorEvent.class, (e) ->
            {
                if (e.editing)
                {
                    this.addCameraController(palette);
                }
                else
                {
                    this.removeCameraController();
                }
            });
            palette.getEvents().register(UIRemovedEvent.class, (e) ->
            {
                /* Closing the immersive editor must also drop its camera controller, or it lingers
                 * in the controller list and the immersive camera stays stuck. */
                this.removeCameraController();
                this.sidebar.setVisible(true);
            });

            palette.resize();

            if (editing)
            {
                this.addCameraController(palette);
            }

            this.sidebar.setVisible(false);
        });
        this.pickEdit.alternativeKeybinds();

        this.toggles = new UIToggleIcons((b) ->
        {
            ModelProperties properties = this.modelBlock.getProperties();
            int value = b.getValue();
            boolean global = (value & FLAG_GLOBAL) != 0;

            properties.setEnabled((value & FLAG_ENABLED) != 0);
            properties.setShadow((value & FLAG_SHADOW) != 0);
            properties.setLookAt((value & FLAG_LOOK_AT) != 0);

            if (properties.isGlobal() != global)
            {
                properties.setGlobal(global);
                MinecraftClient.getInstance().worldRenderer.reload();
            }
        });
        this.toggles.add(Icons.VISIBLE, UIKeys.CAMERA_PANELS_ENABLED, FLAG_ENABLED);
        this.toggles.add(Icons.SUN, UIKeys.MODEL_BLOCKS_SHADOW, FLAG_SHADOW);
        this.toggles.add(Icons.GLOBE, UIKeys.MODEL_BLOCKS_GLOBAL, FLAG_GLOBAL);
        this.toggles.add(Icons.LOOKING, UIKeys.CAMERA_PANELS_LOOK_AT, FLAG_LOOK_AT);
        this.toggles.margin(0, UIConstants.MARGIN);

        this.transform = new UIPropTransform();
        this.transform.enableHotkeys();
        this.transform.hotkeyDrag(this::buildGizmoDrag);

        this.editor = new UISection(UIKeys.MODEL_BLOCKS_TITLE);
        this.editor.rememberAs("model_block_editor");
        this.editor.fields.add(this.pickEdit, this.toggles, this.transform);

        /* Equipment the model block's entity holds and wears, laid out like the film
         * editor's replay equipment (see UIReplayEntityProperties). */
        this.mainHand = this.item(ModelProperties::setMainHand);
        this.offHand = this.item(ModelProperties::setOffHand);
        this.armorHead = this.item(ModelProperties::setArmorHead);
        this.armorChest = this.item(ModelProperties::setArmorChest);
        this.armorLegs = this.item(ModelProperties::setArmorLegs);
        this.armorFeet = this.item(ModelProperties::setArmorFeet);

        this.equipment = new UISection(UIKeys.MODEL_BLOCKS_EQUIPMENT, false);
        this.equipment.rememberAs("model_block_equipment");
        this.equipment.fields.add(
            UI.row(this.labeled(UIKeys.MODEL_BLOCKS_EQUIPMENT_MAIN_HAND, this.mainHand), this.labeled(UIKeys.MODEL_BLOCKS_EQUIPMENT_OFF_HAND, this.offHand)),
            UI.row(this.labeled(UIKeys.MODEL_BLOCKS_EQUIPMENT_ARMOR_HEAD, this.armorHead), this.labeled(UIKeys.MODEL_BLOCKS_EQUIPMENT_ARMOR_CHEST, this.armorChest)),
            UI.row(this.labeled(UIKeys.MODEL_BLOCKS_EQUIPMENT_ARMOR_LEGS, this.armorLegs), this.labeled(UIKeys.MODEL_BLOCKS_EQUIPMENT_ARMOR_FEET, this.armorFeet))
        );

        /* The editor and equipment sections stack at the sidebar's bottom at their
         * natural heights, which are only known after a first layout pass — so the
         * sidebar lays itself out twice, stretching the list into the space that
         * remains above both. */
        this.sidebar = new UIElement()
        {
            @Override
            public void resize()
            {
                super.resize();

                UIModelBlockPanel panel = UIModelBlockPanel.this;
                int bottom = 0;

                /* The two sections toggle together (see fill()) and sit in the film properties panel's
                 * spacing: padding above and below the stack plus a margin between the two, so that's
                 * what the search list must leave room for above them. */
                if (panel.editor.isVisible())
                {
                    bottom = UIConstants.SCROLL_PADDING * 2 + panel.editor.area.h + UIConstants.MARGIN + panel.equipment.area.h;
                }

                panel.searchList.h(1F, -bottom);
                super.resize();
            }
        };
        this.sidebar.relative(this).x(0).y(0).w(sidebarWidth).minW(200).h(1F);

        this.searchList.relative(this.sidebar).x(0).y(0).w(1F).h(1F);
        this.equipment.relative(this.sidebar).x(UIConstants.SCROLL_PADDING).y(1F, -UIConstants.SCROLL_PADDING).w(1F, -UIConstants.SCROLL_PADDING * 2).anchorY(1F);
        this.editor.relative(this.equipment).x(0).y(0, -UIConstants.MARGIN).w(1F).anchorY(1F);

        this.draggable = new UIDraggable((context) ->
        {
            float w = MathUtils.clamp((context.mouseX - this.area.x) / (float) this.area.w, 0.1F, 0.5F);

            sidebarWidth = w;
            this.sidebar.w(w);
            this.resize();
        });
        this.draggable.cursors(GLFW.GLFW_HRESIZE_CURSOR, GLFW.GLFW_HRESIZE_CURSOR);
        this.draggable.relative(this.sidebar).x(1F).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);

        this.sidebar.add(this.searchList, this.equipment, this.editor, this.draggable);

        this.fill(null, false);

        this.keys().register(Keys.MODEL_BLOCKS_TELEPORT, this::teleport);

        this.add(this.sidebar);
    }

    private void teleport()
    {
        if (this.modelBlock != null)
        {
            BlockPos pos = this.modelBlock.getPos();

            PlayerUtils.teleport(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
            UIUtils.playClick();
        }
    }

    /**
     * Fly the editor's orbit camera to the selected model block: three blocks
     * away on the Z axis from the block's transformed origin, angled back at it.
     */
    private void moveCameraToModelBlock()
    {
        if (this.modelBlock == null)
        {
            return;
        }

        BlockPos pos = this.modelBlock.getPos();
        Transform transform = this.modelBlock.getProperties().getTransform();

        Point target = new Point(
            pos.getX() + 0.5D + transform.translate.x,
            pos.getY() + 1D + transform.translate.y,
            pos.getZ() + 0.5D + transform.translate.z
        );
        Point camera = new Point(target.x, target.y, target.z + 3D);
        Angle angle = Angle.angle(camera, target);

        angle.fov = MathUtils.toDeg(this.dashboard.orbit.fov);

        this.dashboard.orbit.from(new Position(camera, angle));
        UIUtils.playClick();
    }

    @Override
    public boolean supportsRollFOVControl()
    {
        return false;
    }

    @Override
    public void appear()
    {
        super.appear();

        this.getContext().menu.main.add(this.keyDude);
        this.dashboard.orbitKeysUI.setEnabled(() -> this.getChildren(UIFormPalette.class).isEmpty());

        /* Re-establish the immersive camera only when a form is still being edited (its palette
         * survived the tab switch as a nested child); otherwise the orbit camera stays in charge. */
        UIFormPalette palette = this.getEditingPalette();

        if (palette != null)
        {
            this.addCameraController(palette);
        }
    }

    @Override
    public void disappear()
    {
        super.disappear();

        this.keyDude.removeFromParent();
        this.dashboard.orbitKeysUI.setEnabled(null);
        this.gizmo.stop();

        /* Fully drop the immersive camera controller so it can't linger in the controller list on
         * another tab (which left the immersive camera stuck). It is re-established in appear() when
         * the form is still being edited. */
        this.removeCameraController();
    }

    /* Gizmo (editing the selected model block's transform in the world) */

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

    /**
     * The screen region the gizmo actually renders into: the full UI viewport, NOT this panel's own
     * area. The dashboard shrinks a panel by the 20px taskbar ({@code h(1F, -20)}), but the block
     * gizmo is drawn straight onto Minecraft's full-screen world — so its on-screen projection,
     * trackball sphere highlight and sphere pick must map against the whole screen. Using the shorter
     * panel area squishes/shifts them by that 20px (a constant, camera-independent offset).
     */
    @Override
    public Area getGizmoArea()
    {
        UIContext context = this.getContext();

        return context != null ? context.menu.viewport : this.area;
    }

    @Override
    public boolean startGizmo(UIContext context, int stencilIndex)
    {
        if (this.modelBlock == null)
        {
            return false;
        }

        return Gizmo.INSTANCE.start(stencilIndex, context.mouseX, context.mouseY, this.transform, this.buildGizmoDrag());
    }

    @Override
    public void pickGizmoForm(UIContext context, Form form, String bone)
    {
        /* The model block gizmo only renders its own handles into the stencil,
         * so the deferred sphere-vs-form pick never resolves to a form here. */
    }

    /**
     * Ray-drag context for the model block gizmo. Translation is one world unit
     * per local unit, so the Jacobian comes out as identity — but the rotation
     * handles still need {@link GizmoDrag#computeRotateAxes}: the transform's
     * Euler angles compose ({@code Rz·Ry·Rx·Rz2·Ry2·Rx2}), so {@code rotate.x/y/z}
     * do not turn about the world axes once the block is rotated. Sampling the
     * block's actual rotation matrix recovers the real per-component axes, which
     * is what keeps the arcball and trackball accurate at any orientation.
     */
    private GizmoDrag buildGizmoDrag()
    {
        if (this.modelBlock == null)
        {
            return null;
        }

        GizmoDrag drag = GizmoDrag.fromRenderedGizmo(this.gizmoCamera, this.getGizmoArea());
        Transform transform = this.modelBlock.getProperties().getTransform();

        if (drag != null && transform != null)
        {
            BlockPos pos = this.modelBlock.getPos();

            drag.setJacobian(GizmoDrag.computeTranslateJacobian(
                transform,
                () -> new Vector3f(
                    pos.getX() + 0.5F + transform.translate.x,
                    pos.getY() + transform.translate.y,
                    pos.getZ() + 0.5F + transform.translate.z
                )
            ));
            drag.setRotateAxes(GizmoDrag.computeRotateAxes(
                transform,
                () -> MatrixStackUtils.stripScale(new Matrix4f(transform.createMatrix()))
            ));
        }

        return drag;
    }

    /**
     * Whether the interactive gizmo is shown for {@code entity} — the selected
     * block, with gizmos enabled and the form palette closed. Lets the block
     * renderer drop its plain axes in favour of the gizmo.
     */
    public boolean isShowingGizmo(ModelBlockEntity entity)
    {
        return this.modelBlock == entity && this.canShowGizmo();
    }

    private boolean canShowGizmo()
    {
        return this.modelBlock != null
            && BBSSettings.gizmos.get()
            && !UIBaseMenu.isHideGizmoHeld()
            && this.getChildren(UIFormPalette.class).isEmpty();
    }

    private void renderGizmo(WorldRenderContext context, Vec3d cameraPos)
    {
        if (!this.canShowGizmo())
        {
            return;
        }

        MatrixStack stack = context.matrixStack();

        /* Capture the on-screen camera frame for the drag math and the deferred UI
         * passes: the gizmo's visual and its pick stencil are both drawn later in
         * the UI pass (GizmoInteraction.renderGizmo / renderGizmoStencilInterface)
         * from this frame, so rendering, picking and dragging share one coordinate
         * frame. */
        this.gizmoProjection.set(RenderSystem.getProjectionMatrix());
        this.gizmoCamera.projection.set(this.gizmoProjection);
        this.gizmoCamera.view.set(stack.peek().getPositionMatrix());
        this.gizmoCamera.position.set(cameraPos.x, cameraPos.y, cameraPos.z);

        /* Record the model-view at the block's gizmo origin so the UI-pass visual
         * and stencil (both read Gizmo#lastRenderMatrix) draw at the right place. */
        stack.push();
        this.applyGizmoOrigin(stack, cameraPos);
        Gizmo.INSTANCE.captureVisual(stack);
        stack.pop();
    }

    /**
     * Move the stack to where the gizmo handles are drawn: the block's
     * transformed origin (camera-relative). In global mode the handles stay
     * world-aligned (position only); in local mode they follow the block's
     * rotation, matching how the form editor's {@code getOrigin} behaves.
     * Caller owns the surrounding {@code push}/{@code pop}.
     */
    private void applyGizmoOrigin(MatrixStack stack, Vec3d cameraPos)
    {
        BlockPos pos = this.modelBlock.getPos();
        Transform transform = this.modelBlock.getProperties().getTransform();

        stack.translate(
            pos.getX() + 0.5D + transform.translate.x - cameraPos.x,
            pos.getY() + transform.translate.y - cameraPos.y,
            pos.getZ() + 0.5D + transform.translate.z - cameraPos.z
        );

        if (this.transform.isLocal())
        {
            MatrixStackUtils.multiply(stack, new Matrix4f().set(transform.createRotationMatrix()));
        }
    }

    /**
     * Render the gizmo handles into the picking framebuffer in the UI pass (the
     * new way) and read the handle under the cursor. Uses the same area /
     * projection / captured matrix as the visual ({@link Gizmo#renderInterface}),
     * so the picked pixel matches the drawn handle. The main framebuffer is handed
     * back afterwards so the rest of the UI keeps rendering normally.
     */
    private void renderGizmoStencilInterface(UIContext context)
    {
        if (!this.canShowGizmo())
        {
            this.gizmoStencil.clearPicking();

            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();

        this.gizmoStencil.setup(Link.bbs("stencil_model_block"));

        int w = mc.getWindow().getWidth();
        int h = mc.getWindow().getHeight();
        Texture texture = this.gizmoStencil.getFramebuffer().getMainTexture();

        if (texture.width != w || texture.height != h)
        {
            this.gizmoStencil.resize(w, h);
        }

        this.gizmoStencilMap.setup();

        /* Flush queued UI before binding the pick buffer, so pending batches go to
         * the screen and not into the stencil. */
        context.batcher.flush();
        this.gizmoStencil.apply();

        Gizmo.INSTANCE.renderStencilInterface(context, this.gizmoProjection, this.getGizmoArea(), this.gizmoStencilMap);

        this.gizmoStencil.pick((int) mc.mouse.getX(), (int) (h - mc.mouse.getY()));
        this.gizmoStencil.unbind(this.gizmoStencilMap);

        mc.getFramebuffer().beginWrite(true);
    }

    private void addCameraController(UIFormPalette palette)
    {
        if (this.cameraController == null)
        {
            this.cameraController = new ImmersiveModelBlockCameraController(palette.editor.renderer, this.modelBlock);

            BBSModClient.getCameraController().add(this.cameraController);

            Transform transform = this.modelBlock.getProperties().getTransform().copy();

            transform.translate.set(0F, 0F, 0F);
            palette.editor.renderer.setTransform(new Matrix4f(transform.createMatrix()));
        }
    }

    private void removeCameraController()
    {
        if (this.cameraController != null)
        {
            BBSModClient.getCameraController().remove(this.cameraController);

            this.cameraController = null;
        }
    }

    /**
     * The immersive form-editing palette currently open on this panel, or {@code null} when no form
     * is being edited. Drives whether the immersive camera should be (re-)established.
     */
    private UIFormPalette getEditingPalette()
    {
        for (UIFormPalette palette : this.getChildren(UIFormPalette.class))
        {
            if (palette.editor.isEditing())
            {
                return palette;
            }
        }

        return null;
    }

    @Override
    public boolean needsBackground()
    {
        return false;
    }

    @Override
    public boolean canPause()
    {
        return false;
    }

    @Override
    public void open()
    {
        super.open();

        this.updateList();

        if (this.modelBlock != null && this.modelBlock.isRemoved())
        {
            this.fill(null, true);
        }
    }

    @Override
    public void close()
    {
        super.close();

        this.gizmo.stop();
        this.removeCameraController();

        for (ModelBlockEntity entity : this.toSave)
        {
            this.save(entity);
        }

        this.toSave.clear();
    }

    private void updateList()
    {
        this.modelBlocks.clear();

        for (ModelBlockEntity modelBlock : BBSRendering.capturedModelBlocks)
        {
            this.modelBlocks.add(modelBlock);
        }

        /* Clearing the list resets its filter, so bring it back in sync with
         * whatever is still typed into the search field. */
        this.searchList.filter(this.searchList.search.getText(), false);

        this.fill(this.modelBlock, true);
    }

    public void fill(ModelBlockEntity modelBlock, boolean select)
    {
        if (modelBlock != null)
        {
            this.toSave.add(modelBlock);
        }

        this.modelBlock = modelBlock;

        if (modelBlock != null)
        {
            this.fillData();
        }

        if (this.editor.isVisible() != (modelBlock != null))
        {
            this.editor.setVisible(modelBlock != null);
            this.equipment.setVisible(modelBlock != null);
            this.sidebar.resize();
        }

        if (select)
        {
            this.modelBlocks.setCurrentScroll(modelBlock);
        }
    }

    private void fillData()
    {
        ModelProperties properties = this.modelBlock.getProperties();

        int value = (properties.isEnabled() ? FLAG_ENABLED : 0)
            | (properties.isShadow() ? FLAG_SHADOW : 0)
            | (properties.isGlobal() ? FLAG_GLOBAL : 0)
            | (properties.isLookAt() ? FLAG_LOOK_AT : 0);

        this.pickEdit.setForm(properties.getForm());
        this.transform.setTransform(properties.getTransform());
        this.toggles.setValue(value);

        this.mainHand.setStack(properties.getMainHand());
        this.offHand.setStack(properties.getOffHand());
        this.armorHead.setStack(properties.getArmorHead());
        this.armorChest.setStack(properties.getArmorChest());
        this.armorLegs.setStack(properties.getArmorLegs());
        this.armorFeet.setStack(properties.getArmorFeet());
    }

    /**
     * Build an item slot widget that writes the picked stack into the selected model
     * block's properties through {@code setter}. The edit is persisted on panel close
     * (the block is already in {@link #toSave} from selection) and shows live because
     * {@link ModelProperties#update} pushes the items onto the render entity each tick.
     */
    private UIItemStack item(BiConsumer<ModelProperties, ItemStack> setter)
    {
        return new UIItemStack((stack) ->
        {
            if (this.modelBlock != null)
            {
                setter.accept(this.modelBlock.getProperties(), stack);
            }
        });
    }

    /** A slot with its name labelled above it, so it's clear which equipment slot it is. */
    private UIElement labeled(IKey label, UIItemStack item)
    {
        return UI.column(2, UI.label(label), item);
    }

    private void save(ModelBlockEntity modelBlock)
    {
        if (modelBlock != null)
        {
            ClientNetwork.sendModelBlockForm(modelBlock.getPos(), modelBlock);
        }
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (super.subMouseClicked(context))
        {
            return true;
        }

        /* Gizmo handles first. The trackball sphere is otherwise deferred to the end so its screen
         * disc doesn't block a click on the model block under it - but while the sphere is hovered the
         * block fill is skipped, so the rotate disc can actually be grabbed (the gizmo sits on the
         * selected block, so this.hovered is almost always non-null and would steal the click). */
        if (this.canShowGizmo() && this.gizmo.mouseClickedHandle(context))
        {
            return true;
        }

        boolean sphereHovered = this.canShowGizmo() && this.gizmo.isSphereHovered();

        if (this.hovered != null && context.mouseButton == 0 && BBSSettings.clickModelBlocks.get() && !sphereHovered)
        {
            this.fill(this.hovered, true);

            return false;
        }

        return this.canShowGizmo() && this.gizmo.mouseClickedSphere(context);
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        boolean consumed = this.canShowGizmo() && this.gizmo.mouseReleased(context);

        this.gizmo.stop();

        return super.subMouseReleased(context) || consumed;
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        return super.subKeyPressed(context);
    }

    @Override
    public void render(UIContext context)
    {
        /* Pick first (UI pass): the stencil must be read before the visual's hover
         * (gizmo.update / renderGizmoHover both consume the picked index). */
        this.renderGizmoStencilInterface(context);

        if (this.canShowGizmo())
        {
            this.gizmo.renderGizmo(context);
            this.gizmo.update(context);
        }

        String label = UIKeys.FILM_CONTROLLER_SPEED.format(this.dashboard.orbit.speed.getValue()).get();
        FontRenderer font = context.batcher.getFont();
        int w = font.getWidth(label);
        int x = this.area.w - w - 5;
        int y = this.area.ey() - font.getHeight() - 5;

        context.batcher.textCard(label, x, y, Colors.WHITE, Colors.A50);

        if (this.sidebar.isVisible())
        {
            this.sidebar.area.render(context.batcher, BBSColors.a50());
        }

        super.render(context);

        this.renderGizmoHover(context);

        if (this.canShowGizmo())
        {
            this.gizmo.renderSphereHighlight(context);
        }
    }

    /**
     * Highlight the gizmo handle under the cursor by painting the picking
     * framebuffer back over the viewport through the picker-preview shader,
     * which recolours the pixels matching the hovered stencil index — the same
     * hover overlay the film and form editors draw.
     */
    private void renderGizmoHover(UIContext context)
    {
        if (!this.canShowGizmo() || !this.gizmoStencil.hasPicked())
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

    @Override
    public void renderInWorld(WorldRenderContext context)
    {
        super.renderInWorld(context);

        Camera camera = context.camera();
        Vec3d pos = camera.getPos();

        MinecraftClient mc = MinecraftClient.getInstance();
        double x = mc.mouse.getX();
        double y = mc.mouse.getY();

        this.mouseDirection.set(CameraUtils.getMouseDirection(
            RenderSystem.getProjectionMatrix(),
            context.matrixStack().peek().getPositionMatrix(),
            (int) x, (int) y, 0, 0, mc.getWindow().getWidth(), mc.getWindow().getHeight()
        ));
        this.hovered = this.getClosestObject(new Vector3d(pos.x, pos.y, pos.z), this.mouseDirection);

        RenderSystem.enableDepthTest();

        for (ModelBlockEntity entity : this.modelBlocks.getList())
        {
            BlockPos blockPos = entity.getPos();

            if (!this.isEditing(entity))
            {
                context.matrixStack().push();
                context.matrixStack().translate(blockPos.getX() - pos.x, blockPos.getY() - pos.y, blockPos.getZ() - pos.z);

                if (this.hovered == entity || entity == this.modelBlock)
                {
                    Draw.renderBox(context.matrixStack(), 0D, 0D, 0D, 1D, 1D, 1D, 0, 0.5F, 1F);
                }
                else
                {
                    Draw.renderBox(context.matrixStack(), 0D, 0D, 0D, 1D, 1D, 1D);
                }

                context.matrixStack().pop();
            }
        }

        RenderSystem.disableDepthTest();

        this.renderGizmo(context, pos);
    }

    private ModelBlockEntity getClosestObject(Vector3d finalPosition, Vector3f mouseDirection)
    {
        ModelBlockEntity closest = null;

        for (ModelBlockEntity object : this.modelBlocks.getList())
        {
            AABB aabb = this.getHitbox(object);

            if (aabb.intersectsRay(finalPosition, mouseDirection))
            {
                if (closest == null)
                {
                    closest = object;
                }
                else
                {
                    AABB aabb2 = this.getHitbox(closest);

                    if (finalPosition.distanceSquared(aabb.x, aabb.y, aabb.z) < finalPosition.distanceSquared(aabb2.x, aabb2.y, aabb2.z))
                    {
                        closest = object;
                    }
                }
            }
        }
        return closest;
    }

    private AABB getHitbox(ModelBlockEntity closest)
    {
        BlockPos pos = closest.getPos();

        return new AABB(pos.getX(), pos.getY(), pos.getZ(), 1D, 1D, 1D);
    }

    public boolean isEditing(ModelBlockEntity entity)
    {
        if (this.modelBlock == entity)
        {
            List<UIFormPalette> children = this.getChildren(UIFormPalette.class);

            if (!children.isEmpty())
            {
                return children.get(0).editor.isEditing();
            }
        }

        return false;
    }
}