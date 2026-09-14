package mchorse.bbs_mod.ui.film.controller;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.FilmControllerContext;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.FrameMatrixCache;
import mchorse.bbs_mod.graphics.InverseView;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.film.OverlayGizmo;
import mchorse.bbs_mod.ui.film.clips.UIClip;
import mchorse.bbs_mod.ui.film.replays.UIFilmFormEditor;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditorUtils;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoInteraction;
import mchorse.bbs_mod.ui.utils.GizmoViewport;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.colors.Colors;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The film viewport's picking and gizmo layer. It owns the stencil framebuffer (used to
 * pick forms, bones and replays out of the rendered scene) and the {@link GizmoInteraction}
 * (the transform handles + trackball), and it decides which gizmo the current selection
 * drives (a form bone, the form anchor, or the whole replay entity).
 *
 * <p>It reads editor state through the {@link UIFilmController} it belongs to (current
 * entity/replay, POV, actor-control state) and renders into the film preview. The controller
 * keeps the mouse/render entry points as orchestrators and delegates the gizmo/pick fragments
 * here; it also keeps thin delegating getters ({@code getBone}/{@code isAnchorGizmo}/
 * {@code isEntityGizmo}/{@code getAnchorSpace}/{@code getStencil}) that other subsystems call.</p>
 */
public class FilmViewportPicker implements GizmoViewport
{
    private static final int REPLAY_STENCIL_OFFSET = Gizmo.STENCIL_MAX + 1;
    private static final int PICK_INTERVAL = 3;

    private final UIFilmController controller;

    private final StencilFormFramebuffer stencil = new StencilFormFramebuffer();
    private final StencilMap stencilMap = new StencilMap();
    private final GizmoInteraction gizmo = new GizmoInteraction(this);

    private int hoveredReplayIndex = -1;
    private int pickFrame;
    private WorldRenderContext worldRenderContext;
    private final Matrix4f overlayProjection = new Matrix4f();

    public FilmViewportPicker(UIFilmController controller)
    {
        this.controller = controller;
    }

    public StencilFormFramebuffer getStencil()
    {
        return this.stencil;
    }

    /** Capture the world render context (from the controller's render frame) for the deferred stencil pass. */
    public void setWorldRenderContext(WorldRenderContext context)
    {
        this.worldRenderContext = context;
    }

    /* GizmoViewport */

    @Override
    public StencilFormFramebuffer getGizmoStencil()
    {
        return this.stencil;
    }

    @Override
    public Matrix4f getGizmoProjection()
    {
        return this.isOverlayGizmo() ? this.overlayProjection : this.controller.panel.lastProjection;
    }

    @Override
    public Area getGizmoArea()
    {
        return this.controller.panel.preview.getViewport();
    }

    @Override
    public boolean startGizmo(UIContext context, int stencilIndex)
    {
        float gizmoTransition = this.controller.isPlaying() ? context.getTransition() : 0F;

        return UIReplaysEditorUtils.startFilmGizmo(this.controller.panel, context, stencilIndex, gizmoTransition);
    }

    @Override
    public void pickGizmoForm(UIContext context, Form form, String bone)
    {
        this.controller.panel.replayEditor.pickForm(form, bone);
    }

    /* Gizmo selection mode */

    /**
     * Whether the film viewport gizmo edits the replay's own placement (position + yaw)
     * rather than a form bone/anchor: the replay properties tab is up, we're in replay
     * mode, and a scene entity exists. It takes priority over the form gizmo.
     */
    public boolean isEntityGizmo()
    {
        return this.controller.panel.parameters.isEntityTabActive()
            && this.controller.panel.isReplayMode()
            && this.controller.getCurrentEntity() != null;
    }

    public Pair<String, TransformSpace> getBone()
    {
        if (this.isEntityGizmo())
        {
            return null;
        }

        UIFilmFormEditor formEditor = this.controller.panel.getActiveFormEditor();

        return formEditor != null ? formEditor.getBone() : null;
    }

    /** Whether the selected keyframe is the form's anchor track, so its transform gets a gizmo. */
    public boolean isAnchorGizmo()
    {
        /* The entity gizmo is a distinct mode; it's not the anchor */
        if (this.isEntityGizmo())
        {
            return false;
        }

        /* In replay mode the inline form editor drives the gizmo: its anchor tab (when
         * active) uses the anchor path, every other tab a bone/form transform */
        UIFilmFormEditor formEditor = this.controller.panel.getActiveFormEditor();

        return formEditor != null && formEditor.isAnchorPanelActive();
    }

    public TransformSpace getAnchorSpace()
    {
        UIFilmFormEditor formEditor = this.controller.panel.getActiveFormEditor();

        return formEditor != null ? formEditor.getAnchorSpace() : TransformSpace.PARENT;
    }

    public boolean isOverlayGizmo()
    {
        return !this.controller.panel.isReplayMode()
            && OverlayGizmo.isOverlayClip(this.controller.panel.cameraEditor.getClip())
            && this.getOverlayTransform() != null;
    }

    public UIPropTransform getOverlayTransform()
    {
        UIClip panel = this.controller.panel.parameters.getClipPanel();

        return OverlayGizmo.transformOf(panel);
    }

    private boolean canShowGizmo()
    {
        return UIBaseMenu.shouldRenderAxes() && !this.controller.isRecording()
            && (this.getBone() != null || this.isAnchorGizmo() || this.isEntityGizmo() || this.isOverlayGizmo());
    }

    private void captureOverlayGizmo()
    {
        Clip clip = this.controller.panel.cameraEditor.getClip();
        UIPropTransform transform = this.getOverlayTransform();

        if (clip == null || transform == null || transform.getTransform() == null)
        {
            return;
        }

        Camera camera = OverlayGizmo.capture(clip, transform.getTransform(), transform.isLocal());

        this.overlayProjection.set(camera.projection);
    }

    /* Input */

    public boolean mouseClicked(UIContext context)
    {
        if (!this.isViewportInteractive(context))
        {
            return false;
        }

        boolean gizmoShown = this.canShowGizmo();
        if (gizmoShown && this.gizmo.mouseClickedHandle(context))
        {
            return true;
        }

        /* Alt pick the replay */
        if (context.mouseButton == 0 && this.hoveredReplayIndex >= 0)
        {
            this.pickReplay(this.hoveredReplayIndex);

            return true;
        }

        return gizmoShown && this.gizmo.mouseClickedSphere(context);
    }

    /**
     * Handle and sphere clicks only count inside the letterboxed film
     * viewport, and never while flying or puppeteering.
     */
    private boolean isViewportInteractive(UIContext context)
    {
        Area area = this.getGizmoArea();

        return area != null
            && area.isInside(context)
            && !this.controller.panel.isFlying()
            && this.controller.getControlled() == null;
    }

    /** The gizmo fragment of the viewport release; returns true when the gizmo consumed it. */
    public boolean mouseReleased(UIContext context)
    {
        boolean consumed = this.gizmo.mouseReleased(context);

        this.stopGizmo();

        return consumed;
    }

    public void stopGizmo()
    {
        this.gizmo.stop();
    }

    private void pickReplay(int index)
    {
        this.controller.panel.replayEditor.setReplay(this.controller.panel.getData().replays.getList().get(index));

        if (!this.controller.panel.isReplayMode())
        {
            this.controller.panel.showPanel(this.controller.panel.replayEditor);
        }
    }

    /* Render */

    /** Draw the visual gizmo, before the picking preview, so hover highlights composite on top. */
    public void renderGizmo(UIContext context)
    {
        if (!this.canShowGizmo())
        {
            return;
        }

        if (this.isOverlayGizmo())
        {
            this.captureOverlayGizmo();
        }

        this.gizmo.renderGizmo(context);
    }

    private void renderOverlayStencil(UIContext context, Area area)
    {
        if (!area.isInside(context) || this.controller.getControlled() != null)
        {
            this.stencil.clearPicking();

            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();

        this.stencil.setup(Link.bbs("stencil_film"));

        int w = mc.getWindow().getWidth();
        int h = mc.getWindow().getHeight();
        Texture mainTexture = this.stencil.getFramebuffer().getMainTexture();

        if (mainTexture.width != w || mainTexture.height != h)
        {
            this.stencil.resize(w, h);
        }

        this.stencilMap.setup();
        context.batcher.flush();
        this.stencil.apply();
        Gizmo.INSTANCE.setViewportScale(context.menu.height / (float) area.h);
        Gizmo.INSTANCE.renderStencilInterface(context, this.getGizmoProjection(), area, this.stencilMap);
        this.stencil.pick((int) mc.mouse.getX(), (int) (h - mc.mouse.getY()));
        this.stencil.unbind(this.stencilMap);
        mc.getFramebuffer().beginWrite(true);
    }

    private void renderPickingOverlay(UIContext context, Area area)
    {
        this.hoveredReplayIndex = -1;

        if (this.canShowGizmo())
        {
            this.gizmo.update(context);
            this.gizmo.renderSphereHighlight(context);
        }

        if (!this.stencil.hasPicked())
        {
            return;
        }

        int index = this.stencil.getIndex();
        Texture texture = this.stencil.getFramebuffer().getMainTexture();
        int tw = texture.width;
        int th = texture.height;
        ShaderProgram previewProgram = BBSShaders.getPickerPreviewProgram();
        GlUniform target = previewProgram.getUniform("Target");

        if (target != null)
        {
            target.set(index);
        }

        GlUniform highlight = previewProgram.getUniform("HighlightColor");

        if (highlight != null)
        {
            int color = BBSSettings.stencilHighlightColor.get();

            highlight.set(Colors.getR(color), Colors.getG(color), Colors.getB(color), Colors.getA(color));
        }

        RenderSystem.enableBlend();
        context.batcher.clip(area, context);
        context.batcher.texturedBox(BBSShaders::getPickerPreviewProgram, texture.id, Colors.WHITE, 0, 0, context.menu.width, context.menu.height, 0, th, tw, 0, tw, th);
        context.batcher.unclip(context);
    }

    public void renderPickingPreview(UIContext context, Area area)
    {
        if (this.controller.panel.isFlying())
        {
            this.hoveredReplayIndex = -1;
            this.stencil.clearPicking();
            this.gizmo.clearHover();

            return;
        }

        if (!area.isInside(context) || this.controller.getControlled() != null)
        {
            this.pickFrame = 0;
            this.hoveredReplayIndex = -1;
            this.stencil.clearPicking();
            this.gizmo.update(context);

            return;
        }

        boolean pick = this.pickFrame % PICK_INTERVAL == 0;

        this.pickFrame += 1;

        boolean altPressed = Window.isAltPressed();
        boolean overlay = this.isOverlayGizmo() && !altPressed;

        if (overlay)
        {
            if (pick)
            {
                this.renderOverlayStencil(context, area);
            }

            this.renderPickingOverlay(context, area);

            return;
        }

        if (this.worldRenderContext == null)
        {
            return;
        }

        if (pick)
        {
            RenderStates.depthLess();

            /* Cache the global stuff */
            MatrixStackUtils.cacheMatrices();

            RenderSystem.setProjectionMatrix(this.controller.panel.lastProjection, VertexSorter.BY_Z);
            InverseView.set(new Matrix3f(this.controller.panel.lastView).invert());

            /* Render the stencil */
            MatrixStack worldStack = this.worldRenderContext.matrixStack();

            worldStack.push();
            worldStack.loadIdentity();
            MatrixStackUtils.multiply(worldStack, this.controller.panel.lastView);
            this.renderStencil(this.worldRenderContext, this.controller.getContext(), altPressed);
            worldStack.pop();

            /* Return back to orthographic projection */
            MatrixStackUtils.restoreMatrices();

            RenderStates.depthAlways();
        }

        this.hoveredReplayIndex = -1;

        if (this.canShowGizmo())
        {
            this.gizmo.update(context);
            this.gizmo.renderSphereHighlight(context);
        }

        if (!this.stencil.hasPicked())
        {
            return;
        }

        int index = this.stencil.getIndex();
        Texture texture = this.stencil.getFramebuffer().getMainTexture();
        Pair<Form, String> pair = this.stencil.getPicked();
        int w = texture.width;
        int h = texture.height;

        ShaderProgram previewProgram = BBSShaders.getPickerPreviewProgram();
        Supplier<ShaderProgram> getPickerPreviewProgram = BBSShaders::getPickerPreviewProgram;
        GlUniform target = previewProgram.getUniform("Target");

        if (target != null)
        {
            target.set(index);
        }

        GlUniform highlight = previewProgram.getUniform("HighlightColor");

        if (highlight != null)
        {
            int color = BBSSettings.stencilHighlightColor.get();
            highlight.set(Colors.getR(color), Colors.getG(color), Colors.getB(color), Colors.getA(color));
        }

        RenderSystem.enableBlend();
        context.batcher.texturedBox(getPickerPreviewProgram, texture.id, Colors.WHITE, area.x, area.y, area.w, area.h, 0, h, w, 0, w, h);

        if (altPressed)
        {
            int selectedReplayIndex = this.controller.getCurrentReplayIndex();
            int stencilIndex = index - REPLAY_STENCIL_OFFSET;

            if (stencilIndex >= 0 && stencilIndex < this.controller.panel.getData().replays.getList().size() && stencilIndex != selectedReplayIndex)
            {
                this.hoveredReplayIndex = stencilIndex;

                String label = this.controller.panel.getData().replays.getList().get(stencilIndex).getName();

                context.batcher.hoverLabel(context, area, label);
            }
            else if (pair != null && pair.a != null)
            {
                String label = pair.a.getFormIdOrName();

                if (!pair.b.isEmpty())
                {
                    label += " - " + pair.b;
                }

                context.batcher.hoverLabel(context, area, label);
            }
        }
        else if (pair != null && pair.a != null)
        {
            String label = pair.a.getFormIdOrName();

            if (!pair.b.isEmpty())
            {
                label += " - " + pair.b;
            }

            context.batcher.hoverLabel(context, area, label);
        }
    }

    private void renderStencil(WorldRenderContext renderContext, UIContext context, boolean altPressed)
    {
        Area viewport = this.controller.panel.preview.getViewport();

        if (!viewport.isInside(context) || this.controller.getControlled() != null)
        {
            this.stencil.clearPicking();

            return;
        }

        IEntity entity = this.controller.getCurrentEntity();

        if (!altPressed)
        {
            Replay replay = this.controller.panel.replayEditor.getReplay();
            float tick = this.controller.panel.getCursor() + (this.controller.isPlaying() ? renderContext.tickCounter().getTickDelta(false) : 0F);

            if (replay == null || !replay.isEnabled(tick))
            {
                this.stencil.clearPicking();

                return;
            }
        }

        if ((entity == null || (this.controller.getPovMode() == UIFilmController.CAMERA_MODE_FIRST_PERSON && entity == this.controller.getCurrentEntity())) && !altPressed)
        {
            return;
        }

        this.ensureStencilFramebuffer();

        /* Match the visual gizmo's on-screen size compensation (see
         * Gizmo#setViewportScale) so the pick handles line up with what is drawn. */
        Gizmo.INSTANCE.setViewportScale(context.menu.height / (float) viewport.h);

        boolean isPlaying = this.controller.isPlaying();
        Texture mainTexture = this.stencil.getFramebuffer().getMainTexture();

        this.stencilMap.setup();
        this.stencil.apply();

        /* Same per-pass matrix cache as the visual render (the pose is frozen here too) */
        FrameMatrixCache.begin();

        try
        {
            if (altPressed)
            {
                List<Replay> replays = this.controller.panel.getData().replays.getList();
                int selectedReplayIndex = this.controller.getCurrentReplayIndex();
                Pair<String, TransformSpace> bone = this.getBone();

                for (Map.Entry<Integer, IEntity> entry : this.controller.getEntities().entrySet())
                {
                    Replay replay = CollectionUtils.getSafe(replays, entry.getKey());

                    if (replay == null || !replay.isEnabled(this.controller.panel.getCursor() + (isPlaying ? renderContext.tickCounter().getTickDelta(false) : 0F)))
                    {
                        continue;
                    }

                    FilmControllerContext filmContext = FilmControllerContext.instance
                        .setup(this.controller.getEntities(), entry.getValue(), replay, renderContext)
                        .transition(isPlaying ? renderContext.tickCounter().getTickDelta(false) : 0)
                        .stencil(this.stencilMap)
                        .relative(replay.relative.get());

                    if (entry.getKey() == selectedReplayIndex)
                    {
                        this.stencilMap.objectIndex = replays.size() + REPLAY_STENCIL_OFFSET;
                        this.stencilMap.setIncrement(true);

                        filmContext
                            .bone(bone == null ? null : bone.a, bone == null ? TransformSpace.PARENT : bone.b)
                            .anchorGizmo(this.isAnchorGizmo(), this.getAnchorSpace())
                            .entityGizmo(this.isEntityGizmo());
                    }
                    else
                    {
                        this.stencilMap.objectIndex = entry.getKey() + REPLAY_STENCIL_OFFSET;
                        this.stencilMap.setIncrement(false);
                    }

                    BaseFilmController.renderEntity(filmContext);
                }
            }
            else
            {
                Replay replay = this.controller.panel.replayEditor.getReplay();
                Pair<String, TransformSpace> bone = this.getBone();

                this.stencilMap.setIncrement(true);

                BaseFilmController.renderEntity(FilmControllerContext.instance
                    .setup(this.controller.getEntities(), entity, replay, renderContext)
                    .transition(isPlaying ? renderContext.tickCounter().getTickDelta(false) : 0)
                    .stencil(this.stencilMap)
                    .relative(replay.relative.get())
                    .bone(bone == null ? null : bone.a, bone == null ? TransformSpace.PARENT : bone.b)
                    .anchorGizmo(this.isAnchorGizmo(), this.getAnchorSpace())
                    .entityGizmo(this.isEntityGizmo()));
            }
        }
        finally
        {
            FrameMatrixCache.end();
        }

        int x = (int) ((context.mouseX - viewport.x) / (float) viewport.w * mainTexture.width);
        int y = (int) ((1F - (context.mouseY - viewport.y) / (float) viewport.h) * mainTexture.height);

        this.stencil.pick(x, y);
        this.stencil.unbind(this.stencilMap);

        MinecraftClient.getInstance().getFramebuffer().beginWrite(true);
    }

    private void ensureStencilFramebuffer()
    {
        this.stencil.setup(Link.bbs("stencil_film"));

        Texture mainTexture = this.stencil.getFramebuffer().getMainTexture();
        int w = BBSRendering.getVideoWidth();
        int h = BBSRendering.getVideoHeight();

        if (mainTexture.width != w || mainTexture.height != h)
        {
            this.stencil.resizeGUI(w, h);
        }
    }
}
