package mchorse.bbs_mod.ui.dashboard.textures;

import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.utils.CollectionUtils;

import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelQuad;
import mchorse.bbs_mod.cubic.render.IModelRenderPass;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.graphics.RenderState;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.utils.UIFormRenderer;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import mchorse.bbs_mod.graphics.LightmapTextureManager;
import mchorse.bbs_mod.graphics.OverlayTexture;
import mchorse.bbs_mod.graphics.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector2d;
import org.joml.Vector2i;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

public class UIModelPaintRenderer extends UIFormRenderer
{
    private final UIModelPreviewPanel panel;
    private final ModelPaintProjection projection = new ModelPaintProjection();
    private final Matrix4f viewMatrix = new Matrix4f();
    private final Matrix3f normalMatrix = new Matrix3f();
    private final Matrix4f projectionMatrix = new Matrix4f();
    private final int[] viewport = new int[4];
    private final List<Object> pickedParts = new ArrayList<>();
    private ModelPaintMirror mirror;
    private UITextureEditor strokeEditor;
    private int strokeButton = -1;
    private int cameraButton = -1;
    private Vector2d previous;
    private Vector2d lastStrokeEnd;
    private Vector2i hover;
    private float transition;
    private boolean ready;

    public UIModelPaintRenderer(UIModelPreviewPanel panel)
    {
        this.panel = panel;

        this.keys().register(Keys.PIXEL_MODEL_HIDE, this::hideHoveredCube).inside().active(() -> this.ready && !this.isDragging()).category(UIKeys.TEXTURES_KEYS_CATEGORY);
        this.keys().register(Keys.PIXEL_MODEL_ISOLATE, () ->
        {
            this.finishStroke();
            this.panel.parts.toggleIsolation();
        }).inside().active(() -> !this.isDragging()).category(UIKeys.TEXTURES_KEYS_CATEGORY);
    }

    @Override
    protected void update()
    {}

    @Override
    protected float getTransition(UIContext context)
    {
        return 0F;
    }

    public Vector2i getHoverPixel()
    {
        return this.hover;
    }

    public void invalidate()
    {
        this.ready = false;
        this.mirror = null;
        this.projection.invalidatePreview();
        this.hover = null;
        this.previous = null;
        this.lastStrokeEnd = null;
        this.projection.resetStroke();
    }

    public void finishStroke()
    {
        UITextureEditor editor = this.strokeEditor;
        this.strokeEditor = null;
        this.strokeButton = -1;
        this.previous = null;
        this.projection.resetStroke();

        if (editor != null)
        {
            editor.finishStroke();
        }
    }

    @Override
    public void render(UIContext context)
    {
        this.area.render(context.batcher, BBSColors.a75());

        super.render(context);
    }

    @Override
    protected void renderUserModel(UIContext context)
    {
        UITextureEditor editor = this.panel.painter.getCurrentEditor();

        if (editor == null || editor.getPixels() == null || this.panel.getModel() == null || BBSShaders.getTextureModelPick() == null || BBSShaders.getTextureModelBrush() == null || this.area.w <= 0 || this.area.h <= 0)
        {
            this.finishStroke();
            this.invalidate();
            super.renderUserModel(context);

            return;
        }

        MatrixStack stack = context.batcher.getContext().getMatrices();
        this.viewMatrix.set(RenderSystem.getModelViewMatrix()).mul(stack.peek().getPositionMatrix());
        this.normalMatrix.set(stack.peek().getNormalMatrix());
        this.projectionMatrix.set(this.camera.projection);
        this.transition = this.getTransition(context);
        RenderStates.getIntegers(GL11.GL_VIEWPORT, this.viewport);
        ModelPaintProjection.MirrorBrush mirroredBrush = null;

        try (RenderState state = new RenderState())
        {
            this.prepareModelPainting();
            this.projection.resize(Math.max(1, this.viewport[2]), Math.max(1, this.viewport[3]), editor.getWidth(), editor.getHeight());
            this.projection.pick(() -> this.drawPass(BBSShaders.getTextureModelPick(), false));
            this.ready = true;
            this.hover = this.area.isInside(context) && !this.isDragging() ? this.projection.hover(context.mouseX - this.area.x, context.mouseY - this.area.y, this.area.w, this.area.h) : null;

            if (this.hover != null && this.panel.painter.isMirrorEnabled())
            {
                mirroredBrush = this.projection.getMirroredBrush(context.mouseX - this.area.x, context.mouseY - this.area.y, this.area.w, this.area.h, this::getMirroredFace);
            }

            if (this.strokeEditor != null)
            {
                if (!Window.isMouseButtonPressed(this.strokeButton) || this.strokeEditor != editor)
                {
                    this.finishStroke();
                }
                else
                {
                    this.paintAt(context);
                }
            }
        }

        if (this.strokeEditor != null)
        {
            this.panel.updateTexture();
        }

        super.renderUserModel(context);

        TexturePaintTool tool = this.panel.painter.getActiveTexturePaintTool();

        if (this.hover != null && !this.isDragging() && this.panel.canPaint() && (tool == TexturePaintTool.BRUSH || tool == TexturePaintTool.ERASER))
        {
            try (RenderState state = new RenderState())
            {
                this.prepareModelPainting();
                this.projection.preview(editor, this.hover, mirroredBrush, (shader) -> this.drawPass(shader, true));
            }
        }
    }

    private void prepareModelPainting()
    {
        RenderSystem.disableScissor();
        RenderSystem.depthMask(true);
        RenderSystem.clearColor(0F, 0F, 0F, 0F);
        RenderSystem.getModelViewStack().loadIdentity();
        RenderSystem.applyModelViewMatrix();
    }

    private void drawPass(ShaderProgram shader, boolean preview)
    {
        shader.getUniform("CameraProjection").set(this.projectionMatrix);

        if (!preview)
        {
            this.pickedParts.clear();
            UITextureEditor editor = this.panel.painter.getCurrentEditor();

            shader.getUniform("AlphaLock").set(editor != null && editor.isAlphaLockEnabled() ? 1 : 0);
        }

        MatrixStack stack = new MatrixStack();
        stack.peek().getPositionMatrix().set(this.viewMatrix);
        stack.peek().getNormalMatrix().set(this.normalMatrix);
        FormRenderingContext context = new FormRenderingContext().set(FormRenderType.PREVIEW, this.entity, stack, LightmapTextureManager.pack(15, 15), OverlayTexture.DEFAULT_UV, this.transition).camera(this.camera).modelRenderer().modelPass(new PaintPass(shader, preview));
        FormUtilsClient.render(this.form, context);
    }

    private void paintAt(UIContext context)
    {
        if (this.strokeEditor == null || !this.ready)
        {
            return;
        }

        Vector2i hit = this.projection.hover(context.mouseX - this.area.x, context.mouseY - this.area.y, this.area.w, this.area.h);

        if (hit == null || !this.area.isInside(context))
        {
            this.previous = null;
            this.projection.resetStroke();

            return;
        }

        double x = context.mouseX - this.area.x;
        double y = context.mouseY - this.area.y;

        if (this.previous != null && this.previous.x == x && this.previous.y == y)
        {
            return;
        }

        double fromX = this.previous == null ? x : this.previous.x;
        double fromY = this.previous == null ? y : this.previous.y;
        int drawId = this.projection.paint(this.strokeEditor, fromX, fromY, x, y, this.area.w, this.area.h, this.panel.painter.isMirrorEnabled() ? this::getMirroredFace : null);
        this.recordPaintedPart(drawId);
        this.previous = new Vector2d(x, y);
    }

    private void recordPaintedPart(int drawId)
    {
        if (drawId > 0 && drawId <= this.pickedParts.size())
        {
            this.panel.parts.setLastPaintedPart(this.pickedParts.get(drawId - 1));
        }
    }

    private void hideHoveredCube()
    {
        this.finishStroke();

        UIContext context = this.getContext();

        try (RenderState state = new RenderState())
        {
            this.panel.updateTexture();
            this.prepareModelPainting();
            this.projection.pick(() -> this.drawPass(BBSShaders.getTextureModelPick(), false));

            int drawId = this.projection.getDrawId(context.mouseX - this.area.x, context.mouseY - this.area.y, this.area.w, this.area.h);

            if (drawId > 0 && drawId <= this.pickedParts.size() && this.pickedParts.get(drawId - 1) instanceof ModelCube cube)
            {
                this.panel.parts.hidePart(cube);
            }
        }
    }

    private ModelPaintMirror.Face getMirroredFace(int drawId, int primitive)
    {
        if (drawId <= 0 || drawId > this.pickedParts.size())
        {
            return null;
        }

        if (this.mirror == null)
        {
            ModelInstance instance = this.panel.getModel();

            if (instance == null || !(instance.model instanceof Model model))
            {
                return null;
            }

            this.mirror = new ModelPaintMirror(model, instance.getFlippedParts());
        }

        return this.mirror.getFace(this.pickedParts.get(drawId - 1), primitive);
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (!this.area.isInside(context))
        {
            return false;
        }

        if (this.isDragging())
        {
            return true;
        }

        if (this.keybindsMouseClicked(context))
        {
            return true;
        }

        if (context.mouseButton == 2)
        {
            this.startCameraDrag(context, true);

            return true;
        }

        if (!this.ready)
        {
            return context.mouseButton != 1;
        }

        try (RenderState state = new RenderState())
        {
            this.prepareModelPainting();
            Vector2i pixel = this.projection.hover(context.mouseX - this.area.x, context.mouseY - this.area.y, this.area.w, this.area.h);

            if (pixel == null)
            {
                if (!this.projection.isOverModel(context.mouseX - this.area.x, context.mouseY - this.area.y, this.area.w, this.area.h))
                {
                    if (context.mouseButton == 1)
                    {
                        return false;
                    }

                    if (context.mouseButton == 0 && this.strokeEditor == null)
                    {
                        this.startCameraDrag(context, Window.isShiftPressed());
                    }
                }

                return true;
            }

            UITextureEditor editor = this.panel.painter.getCurrentEditor();
            TexturePaintTool tool = this.panel.painter.getActiveTexturePaintTool();

            if (!this.panel.canPaint() || editor == null || context.mouseButton != 0 && (context.mouseButton != 1 || tool != TexturePaintTool.BRUSH))
            {
                return true;
            }

            if (tool == TexturePaintTool.BRUSH || tool == TexturePaintTool.ERASER)
            {
                this.finishStroke();

                if (editor.beginStroke(context.mouseButton == 1))
                {
                    this.strokeEditor = editor;
                    this.strokeButton = context.mouseButton;
                    this.paintAt(context);
                }
            }
            else if (tool == TexturePaintTool.FILL)
            {
                int drawId = this.projection.getDrawId(context.mouseX - this.area.x, context.mouseY - this.area.y, this.area.w, this.area.h);

                if (drawId > 0 && drawId <= this.pickedParts.size() && this.pickedParts.get(drawId - 1) instanceof ModelCube cube)
                {
                    int primitive = this.projection.getPrimitiveId(context.mouseX - this.area.x, context.mouseY - this.area.y, this.area.w, this.area.h);
                    ModelQuad face = ModelPaintFill.getFace(cube, primitive);

                    if (face != null)
                    {
                        ModelFillMode mode = this.panel.painter.getModelFillMode();
                        BitSet mask = ModelPaintFill.createMask(mode == ModelFillMode.ELEMENT ? cube.quads : CollectionUtils.immutableList(face), editor.getWidth(), editor.getHeight());

                        if (mode == ModelFillMode.CONNECTED_COLORS)
                        {
                            editor.fillColor(pixel, editor.getActiveDrawColor(), Window.isShiftPressed(), mask);
                        }
                        else
                        {
                            editor.fillRegion(mask);
                        }
                    }
                }
                else
                {
                    editor.useToolAt(pixel);
                }

                if (editor.isEditing())
                {
                    this.recordPaintedPart(drawId);
                }
            }
            else
            {
                editor.useToolAt(pixel);
            }
        }

        return true;
    }

    @Override
    protected void startCameraDrag(UIContext context, boolean pan)
    {
        this.finishStroke();
        super.startCameraDrag(context, pan);
        this.cameraButton = context.mouseButton;
        this.invalidate();
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        if (context.mouseButton == this.strokeButton)
        {
            try (RenderState state = new RenderState())
            {
                this.prepareModelPainting();

                if (Window.isShiftPressed() && this.lastStrokeEnd != null)
                {
                    this.previous = this.lastStrokeEnd;
                    this.projection.resetStroke();
                }

                this.paintAt(context);
                this.lastStrokeEnd = this.previous;
                this.finishStroke();
            }

            return true;
        }

        if (context.mouseButton == this.cameraButton)
        {
            super.subMouseReleased(context);
            this.cameraButton = -1;
            this.invalidate();

            return true;
        }

        return false;
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        if (!this.area.isInside(context))
        {
            return false;
        }

        this.finishStroke();
        super.subMouseScrolled(context);
        this.invalidate();

        return true;
    }

    @Override
    protected void processInputs(UIContext context)
    {
        if (this.isDragging() && !Window.isMouseButtonPressed(this.cameraButton))
        {
            this.dragging = 0;
            this.cameraButton = -1;
            this.invalidate();
        }

        super.processInputs(context);

        if (this.isDragging())
        {
            this.invalidate();
        }
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (!this.area.isInside(context))
        {
            return false;
        }

        if (this.keybindsKeyPressed(context))
        {
            return true;
        }

        if (context.isPressed(Keys.PIXEL_VIEW_ALL))
        {
            this.finishStroke();
            this.reset();
            this.invalidate();

            return true;
        }

        UITextureEditor editor = this.panel.painter.getCurrentEditor();

        return editor != null && (editor.keyPressed(context) != null || editor.keys().check(context, true));
    }

    public void cleanUp()
    {
        this.finishStroke();
        this.invalidate();
        this.projection.delete();
        this.pickedParts.clear();
    }

    @Override
    public void resize()
    {
        this.finishStroke();
        this.invalidate();
        super.resize();
    }

    private class PaintPass implements IModelRenderPass
    {
        private final ShaderProgram shader;
        private final boolean preview;

        public PaintPass(ShaderProgram shader, boolean preview)
        {
            this.shader = shader;
            this.preview = preview;
        }

        @Override
        public ShaderProgram getShader()
        {
            return this.shader;
        }

        @Override
        public boolean isVisible(Object part)
        {
            return UIModelPaintRenderer.this.panel.parts.isVisible(part);
        }

        @Override
        public boolean prepare(String material, Object part)
        {
            boolean selected = UIModelPaintRenderer.this.panel.isTargetMaterial(material);

            if (this.preview)
            {
                RenderSystem.disableCull();
                RenderSystem.disableDepthTest();
                RenderSystem.depthMask(false);
                RenderSystem.enableBlend();
                RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
                RenderSystem.defaultBlendFunc();

                return selected;
            }

            RenderSystem.disableBlend();
            UIModelPaintRenderer.this.pickedParts.add(part);
            this.shader.getUniform("Material").set(selected ? 1F : 0F);
            this.shader.getUniform("DrawId").set((float) UIModelPaintRenderer.this.pickedParts.size());

            return true;
        }
    }
}
