package mchorse.bbs_mod.ui.dashboard.debug;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.ui.framework.elements.utils.UIModelRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.GizmoInteraction;
import mchorse.bbs_mod.ui.utils.GizmoViewport;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.function.IntConsumer;

/**
 * Minimal multi-object gizmo host: two blocks, each with its own {@link Transform}.
 * Click a block to select it; the gizmo and G/S/R edit the selection.
 *
 * <p>Stencil order matches production hosts:</p>
 * <ol>
 *   <li>{@link StencilMap#setup} reserves gizmo handle ids</li>
 *   <li>each block is drawn with the picker shader and {@link StencilMap#addPicking}</li>
 *   <li>gizmo handles are drawn last so they win under the cursor</li>
 * </ol>
 */
public class UIGizmoDebugRenderer extends UIModelRenderer implements GizmoViewport
{
    private static final BlockState[] BLOCK_STATES = {
        Blocks.GRASS_BLOCK.defaultBlockState(),
        Blocks.OAK_LOG.defaultBlockState()
    };

    private final UIPropTransform transformEditor;
    private final Transform[] transforms;

    private final StencilFormFramebuffer stencil = new StencilFormFramebuffer();
    private final StencilMap stencilMap = new StencilMap();
    private final GizmoInteraction gizmo = new GizmoInteraction(this);

    private int selected;
    private IntConsumer onSelectionChanged = (i) -> {};

    public UIGizmoDebugRenderer(UIPropTransform transformEditor, Transform[] transforms)
    {
        this.transformEditor = transformEditor;
        this.transforms = transforms;

        this.setDistance(24);
        this.setPosition(1F, 0.5F, 0F);
        this.setRotation(45F, 20F);
    }

    public void onSelectionChanged(IntConsumer callback)
    {
        this.onSelectionChanged = callback == null ? (i) -> {} : callback;
    }

    public int getSelected()
    {
        return this.selected;
    }

    public Transform getSelectedTransform()
    {
        return this.transforms[this.selected];
    }

    public void select(int index)
    {
        if (index < 0 || index >= this.transforms.length || index == this.selected)
        {
            return;
        }

        this.gizmo.stop();
        this.selected = index;
        this.transformEditor.setTransform(this.getSelectedTransform());
        this.onSelectionChanged.accept(this.selected);
    }

    @Override
    public void resize()
    {
        super.resize();

        this.stencil.setup(Link.bbs("stencil_gizmo_debug"));
        this.stencil.resizeGUI(this.area.w, this.area.h);
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (!this.area.isInside(context))
        {
            return super.subMouseClicked(context);
        }

        /* Handles first, scene pick in the middle, sphere last — same split as
         * UIModelBlockPanel / UIModelEditorRenderer. The trackball is screen-space
         * (not in the pick stencil), so while its disc is hovered the block under
         * the gizmo must not steal the press; deferred select still happens on a
         * clean release via pickGizmoForm. */
        if (this.canShowGizmo() && this.gizmo.mouseClickedHandle(context))
        {
            return true;
        }

        boolean sphereHovered = this.canShowGizmo() && this.gizmo.isSphereHovered();

        if (!sphereHovered && this.tryPickBlock(context))
        {
            return true;
        }

        if (this.canShowGizmo() && this.gizmo.mouseClickedSphere(context))
        {
            return true;
        }

        return super.subMouseClicked(context);
    }

    private boolean tryPickBlock(UIContext context)
    {
        if (context.mouseButton != 0 || !this.stencil.hasPicked())
        {
            return false;
        }

        int index = this.stencil.getIndex();

        if (index >= Gizmo.STENCIL_X && index <= Gizmo.STENCIL_MAX)
        {
            return false;
        }

        return this.selectPickedBlock(this.stencil.getPicked());
    }

    private boolean selectPickedBlock(Pair<Form, String> picked)
    {
        if (picked == null || picked.b == null || picked.b.isEmpty())
        {
            return false;
        }

        try
        {
            this.select(Integer.parseInt(picked.b));

            return true;
        }
        catch (NumberFormatException ignored)
        {
            return false;
        }
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        boolean consumed = this.gizmo.mouseReleased(context);

        this.gizmo.stop();

        return super.subMouseReleased(context) || consumed;
    }

    @Override
    protected void renderUserModel(UIContext context)
    {
        PoseStack stack = context.batcher.getContext().pose();

        for (int i = 0; i < this.transforms.length; i++)
        {
            stack.pushPose();
            MatrixStackUtils.multiply(stack, new Matrix4f(this.transforms[i].createMatrix()));
            this.renderBlock(stack, BLOCK_STATES[i], false, 0);
            stack.popPose();
        }

        Gizmo.INSTANCE.setViewportScale(context.menu.height / (float) this.area.h);

        stack.pushPose();
        this.applyGizmoOrigin(stack, this.getSelectedTransform());

        if (this.canShowGizmo() && UIBaseMenu.shouldRenderAxes())
        {
            RenderSystem.disableDepthTest();
            Gizmo.INSTANCE.render(stack);
            RenderSystem.enableDepthTest();
        }
        else
        {
            Gizmo.INSTANCE.captureVisual(stack);
        }

        stack.popPose();

        if (this.area.isInside(context))
        {
            this.renderPickingStencil(context);
        }
        else
        {
            this.stencil.clearPicking();
        }

        if (this.canShowGizmo())
        {
            this.gizmo.update(context);
        }
    }

    private boolean canShowGizmo()
    {
        return BBSSettings.gizmos.get() && !UIBaseMenu.isHideGizmoHeld();
    }

    private void renderBlock(PoseStack stack, BlockState state, boolean picking, int pickIndex)
    {
        CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();

        stack.pushPose();
        stack.translate(-0.5F, 0F, -0.5F);

        if (picking)
        {
            CustomVertexConsumerProvider.hijackVertexFormat((layer) ->
            {
                ShaderInstance program = BBSShaders.getPickerModelsProgram();
                Uniform target = program.getUniform("Target");

                if (target != null)
                {
                    target.set(pickIndex);
                }

                RenderSystem.setShader(BBSShaders::getPickerModelsProgram);
            });
        }

        consumers.setUI(true);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
            state,
            stack,
            consumers,
            picking ? 0 : LightTexture.FULL_BLOCK,
            OverlayTexture.NO_OVERLAY
        );
        consumers.endBatch();
        consumers.setUI(false);

        if (picking)
        {
            CustomVertexConsumerProvider.clearRunnables();
        }

        stack.popPose();

        RenderSystem.enableDepthTest();
    }

    private void applyGizmoOrigin(PoseStack stack, Transform transform)
    {
        stack.translate(transform.translate.x, transform.translate.y, transform.translate.z);

        if (this.transformEditor.isLocal())
        {
            MatrixStackUtils.multiply(stack, new Matrix4f().set(transform.createRotationMatrix()));
        }
    }

    private void renderPickingStencil(UIContext context)
    {
        PoseStack stack = context.batcher.getContext().pose();

        this.stencilMap.setup();
        context.batcher.flush();
        this.stencil.apply();

        /* Blocks first: ids start after STENCIL_MAX (seeded by setup()). */
        for (int i = 0; i < this.transforms.length; i++)
        {
            int pickIndex = this.stencilMap.objectIndex;

            stack.pushPose();
            MatrixStackUtils.multiply(stack, new Matrix4f(this.transforms[i].createMatrix()));
            this.renderBlock(stack, BLOCK_STATES[i], true, pickIndex);
            stack.popPose();

            /* Same order as FormRenderer: Target = objectIndex, then register. */
            this.stencilMap.addPicking(null, String.valueOf(i));
        }

        if (this.canShowGizmo())
        {
            stack.pushPose();
            this.applyGizmoOrigin(stack, this.getSelectedTransform());
            Gizmo.INSTANCE.renderStencil(stack, this.stencilMap);
            stack.popPose();
        }

        this.stencil.pickGUI(context, this.area);
        this.stencil.unbind(this.stencilMap);

        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }

    @Override
    public void render(UIContext context)
    {
        super.render(context);

        this.renderStencilHover(context);

        if (this.canShowGizmo())
        {
            this.gizmo.renderSphereHighlight(context);
        }
    }

    private void renderStencilHover(UIContext context)
    {
        if (!this.stencil.hasPicked())
        {
            return;
        }

        int index = this.stencil.getIndex();
        Texture texture = this.stencil.getFramebuffer().getMainTexture();
        int w = texture.width;
        int h = texture.height;

        ShaderInstance previewProgram = BBSShaders.getPickerPreviewProgram();
        Uniform target = previewProgram.getUniform("Target");

        if (target != null)
        {
            target.set(index);
        }

        Uniform highlight = previewProgram.getUniform("HighlightColor");

        if (highlight != null)
        {
            int color = BBSSettings.stencilHighlightColor.get();

            highlight.setMat2x2(Colors.getR(color), Colors.getG(color), Colors.getB(color), Colors.getA(color));
        }

        RenderSystem.enableBlend();
        context.batcher.texturedBox(
            BBSShaders::getPickerPreviewProgram,
            texture.id,
            Colors.WHITE,
            this.area.x, this.area.y, this.area.w, this.area.h,
            0, h, w, 0, w, h
        );
    }

    /* ---- GizmoViewport ---- */

    @Override
    public StencilFormFramebuffer getGizmoStencil()
    {
        return this.stencil;
    }

    @Override
    public Matrix4f getGizmoProjection()
    {
        return this.camera.projection;
    }

    @Override
    public Area getGizmoArea()
    {
        return this.area;
    }

    @Override
    public boolean startGizmo(UIContext context, int stencilIndex)
    {
        GizmoDrag drag = this.buildGizmoDrag();

        if (drag == null)
        {
            return false;
        }

        this.transformEditor.prepareEditStart();

        return Gizmo.INSTANCE.start(stencilIndex, context.mouseX, context.mouseY, this.transformEditor, drag);
    }

    @Override
    public void pickGizmoForm(UIContext context, Form form, String bone)
    {
        /* Press on a block under the trackball disc without dragging: select it
         * (blocks are registered as Pair(null, index) — form stays unused). */
        this.selectPickedBlock(new Pair<>(form, bone == null ? "" : bone));
    }

    public GizmoDrag buildGizmoDrag()
    {
        Transform transform = this.getSelectedTransform();
        GizmoDrag drag = GizmoDrag.fromRenderedGizmo(this.camera, this.area);

        if (drag == null)
        {
            return null;
        }

        drag.setJacobian(GizmoDrag.computeTranslateJacobian(
            transform,
            () -> new Vector3f(transform.translate)
        ));
        drag.setRotateAxes(GizmoDrag.computeRotateAxes(
            transform,
            () -> MatrixStackUtils.stripScale(new Matrix4f(transform.createMatrix()))
        ));

        return drag;
    }
}
