package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelUV;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.colors.Colors;
import org.joml.Vector2f;

import java.util.function.Consumer;

/**
 * The visual UV editor for a cube: the model's texture is drawn in UV space
 * with every face's rect on top. Faces are picked by clicking, moved by
 * dragging and resized by dragging their end corner (crossing over the
 * origin mirrors the face, matching how negative UV sizes work). The strip
 * below offers exact numbers, 90° rotation steps and box UV auto-layout.
 */
public class UICubeUVOverlayPanel extends UIOverlayPanel
{
    private static final String[] FACE_NAMES = {"front", "back", "right", "left", "top", "bottom"};
    private static final int[] FACE_COLORS = {0xFF5555, 0xFFAA00, 0x55FF55, 0x00AAAA, 0x5555FF, 0xFF55FF};

    private static final int HANDLE_SIZE = 8;
    private static final int CONTROLS_HEIGHT = (UIConstants.CONTROL_HEIGHT + UIConstants.MARGIN) * 2 + 20;

    private final UIModelEditorPanel panel;
    private final Model model;
    private final ModelCube cube;

    private final UICanvas canvas;

    private final UITrackpad x;
    private final UITrackpad y;
    private final UITrackpad w;
    private final UITrackpad h;
    private final UITrackpad rotation;

    private final UITrackpad boxU;
    private final UITrackpad boxV;
    private final UIToggle boxMirror;

    private int selected = -1;

    public UICubeUVOverlayPanel(UIModelEditorPanel panel, Model model, ModelCube cube)
    {
        super(UIKeys.MODEL_EDITOR_UV_TITLE);

        this.panel = panel;
        this.model = model;
        this.cube = cube;

        this.canvas = new UICanvas();
        this.canvas.relative(this.content).w(1F).h(1F, -CONTROLS_HEIGHT);

        this.x = this.uvTrackpad((v) -> this.face().origin.x = v);
        this.y = this.uvTrackpad((v) -> this.face().origin.y = v);
        this.w = this.uvTrackpad((v) -> this.face().size.x = v);
        this.h = this.uvTrackpad((v) -> this.face().size.y = v);
        this.rotation = new UITrackpad(this::rotateFace);
        this.rotation.increment(90D);

        this.boxU = new UITrackpad(null);
        this.boxU.limit(0D, 4096D, true);
        this.boxV = new UITrackpad(null);
        this.boxV.limit(0D, 4096D, true);
        this.boxMirror = new UIToggle(UIKeys.MODEL_EDITOR_UV_MIRROR, (b) -> {});

        UIButton boxApply = new UIButton(UIKeys.MODEL_EDITOR_UV_BOX, (b) ->
        {
            this.cube.setupBoxUV(new Vector2f((float) this.boxU.getValue(), (float) this.boxV.getValue()), this.boxMirror.getValue());
            this.uvChanged();
            this.fillFace();
        });

        UIElement faceRow = UI.row(this.x, this.y, this.w, this.h, this.rotation);
        UIElement boxRow = UI.row(this.boxU, this.boxV, this.boxMirror, boxApply);
        UIElement controls = UI.column(
            UI.label(UIKeys.MODEL_EDITOR_UV_FACE), faceRow,
            UI.label(UIKeys.MODEL_EDITOR_UV_BOX), boxRow
        );

        controls.relative(this.content).y(1F, -CONTROLS_HEIGHT).w(1F).h(CONTROLS_HEIGHT);

        this.content.add(this.canvas, controls);

        this.pickFace(0);
    }

    @Override
    public void applyDefaultSize()
    {
        this.wh(0.75F, 0.75F);
    }

    private void rotateFace(Double value)
    {
        ModelUV face = this.face();

        if (face != null)
        {
            /* quads rotate in quarter turns only */
            face.rotation = Math.round(value.floatValue() / 90F) * 90F;
            this.rotation.setValue(face.rotation);
            this.uvChanged();
        }
    }

    private UITrackpad uvTrackpad(Consumer<Float> apply)
    {
        UITrackpad trackpad = new UITrackpad((v) ->
        {
            if (this.face() != null)
            {
                apply.accept(v.floatValue());
                this.uvChanged();
            }
        });

        trackpad.limit(-4096D, 4096D, true);

        return trackpad;
    }

    private ModelUV[] faces()
    {
        return new ModelUV[] {this.cube.front, this.cube.back, this.cube.right, this.cube.left, this.cube.top, this.cube.bottom};
    }

    private ModelUV face()
    {
        ModelUV[] faces = this.faces();

        return this.selected >= 0 && this.selected < faces.length ? faces[this.selected] : null;
    }

    private void pickFace(int index)
    {
        this.selected = index;

        this.fillFace();
    }

    private void fillFace()
    {
        ModelUV face = this.face();

        this.x.setEnabled(face != null);
        this.y.setEnabled(face != null);
        this.w.setEnabled(face != null);
        this.h.setEnabled(face != null);
        this.rotation.setEnabled(face != null);

        if (face != null)
        {
            this.x.setValue(face.origin.x);
            this.y.setValue(face.origin.y);
            this.w.setValue(face.size.x);
            this.h.setValue(face.size.y);
            this.rotation.setValue(face.rotation);
        }
    }

    private void uvChanged()
    {
        this.cube.generateQuads(this.model.textureWidth, this.model.textureHeight);
        this.panel.geometryChanged();
    }

    /**
     * The texture canvas: UV space is fit into the element, faces render as
     * translucent rects with an end-corner resize handle on the selection.
     */
    private class UICanvas extends UIElement
    {
        /** 0 = none, 1 = move, 2 = resize (dragging the end corner) */
        private int dragging;
        private int lastX;
        private int lastY;
        private final Vector2f dragOrigin = new Vector2f();
        private final Vector2f dragSize = new Vector2f();

        private float getScale()
        {
            UICubeUVOverlayPanel editor = UICubeUVOverlayPanel.this;
            float scaleX = this.area.w / (float) editor.model.textureWidth;
            float scaleY = this.area.h / (float) editor.model.textureHeight;

            return Math.min(scaleX, scaleY) * 0.9F;
        }

        private float getOffsetX(float scale)
        {
            return this.area.mx() - UICubeUVOverlayPanel.this.model.textureWidth * scale / 2F;
        }

        private float getOffsetY(float scale)
        {
            return this.area.my() - UICubeUVOverlayPanel.this.model.textureHeight * scale / 2F;
        }

        @Override
        public boolean subMouseClicked(UIContext context)
        {
            if (!this.area.isInside(context) || context.mouseButton != 0)
            {
                return super.subMouseClicked(context);
            }

            UICubeUVOverlayPanel editor = UICubeUVOverlayPanel.this;
            float scale = this.getScale();
            float offsetX = this.getOffsetX(scale);
            float offsetY = this.getOffsetY(scale);
            ModelUV[] faces = editor.faces();

            /* the selected face's end corner has a resize handle */
            ModelUV selected = editor.face();

            if (selected != null)
            {
                float ex = offsetX + selected.ex() * scale;
                float ey = offsetY + selected.ey() * scale;

                if (Math.abs(context.mouseX - ex) <= HANDLE_SIZE && Math.abs(context.mouseY - ey) <= HANDLE_SIZE)
                {
                    this.beginDrag(context, 2, selected);

                    return true;
                }
            }

            for (int i = faces.length - 1; i >= 0; i--)
            {
                ModelUV face = faces[i];

                if (face == null)
                {
                    continue;
                }

                float x1 = offsetX + Math.min(face.sx(), face.ex()) * scale;
                float y1 = offsetY + Math.min(face.sy(), face.ey()) * scale;
                float x2 = offsetX + Math.max(face.sx(), face.ex()) * scale;
                float y2 = offsetY + Math.max(face.sy(), face.ey()) * scale;

                if (context.mouseX >= x1 && context.mouseX <= x2 && context.mouseY >= y1 && context.mouseY <= y2)
                {
                    editor.pickFace(i);
                    this.beginDrag(context, 1, face);

                    return true;
                }
            }

            return super.subMouseClicked(context);
        }

        private void beginDrag(UIContext context, int mode, ModelUV face)
        {
            this.dragging = mode;
            this.lastX = context.mouseX;
            this.lastY = context.mouseY;
            this.dragOrigin.set(face.origin);
            this.dragSize.set(face.size);
        }

        @Override
        public boolean subMouseReleased(UIContext context)
        {
            this.dragging = 0;

            return super.subMouseReleased(context);
        }

        @Override
        public void render(UIContext context)
        {
            UICubeUVOverlayPanel editor = UICubeUVOverlayPanel.this;
            float scale = this.getScale();
            float offsetX = this.getOffsetX(scale);
            float offsetY = this.getOffsetY(scale);

            this.handleDragging(context, editor, scale);

            /* backdrop + texture stretched over the UV space */
            context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), Colors.A100);

            float tw = editor.model.textureWidth * scale;
            float th = editor.model.textureHeight * scale;
            Link link = editor.panel.getData() == null ? null : editor.panel.getData().getModelInstance().getTexture();
            Texture texture = link == null ? null : BBSModClient.getTextures().getTexture(link);

            if (texture != null)
            {
                context.batcher.fullTexturedBox(texture, offsetX, offsetY, tw, th);
            }

            context.batcher.outline((int) offsetX, (int) offsetY, (int) (offsetX + tw), (int) (offsetY + th), Colors.WHITE);

            ModelUV[] faces = editor.faces();

            for (int i = 0; i < faces.length; i++)
            {
                ModelUV face = faces[i];

                if (face == null)
                {
                    continue;
                }

                boolean isSelected = i == editor.selected;
                int color = FACE_COLORS[i];
                float x1 = offsetX + Math.min(face.sx(), face.ex()) * scale;
                float y1 = offsetY + Math.min(face.sy(), face.ey()) * scale;
                float x2 = offsetX + Math.max(face.sx(), face.ex()) * scale;
                float y2 = offsetY + Math.max(face.sy(), face.ey()) * scale;

                context.batcher.box(x1, y1, x2, y2, Colors.A25 | color);
                context.batcher.outline((int) x1, (int) y1, (int) x2, (int) y2, isSelected ? Colors.WHITE : Colors.A100 | color);
                context.batcher.textCard(FACE_NAMES[i], (int) x1 + 2, (int) y1 + 2);

                if (isSelected)
                {
                    float ex = offsetX + face.ex() * scale;
                    float ey = offsetY + face.ey() * scale;

                    context.batcher.box(ex - 3, ey - 3, ex + 3, ey + 3, Colors.WHITE);
                }
            }

            super.render(context);
        }

        private void handleDragging(UIContext context, UICubeUVOverlayPanel editor, float scale)
        {
            ModelUV face = editor.face();

            if (this.dragging == 0 || face == null)
            {
                return;
            }

            float dx = Math.round((context.mouseX - this.lastX) / scale);
            float dy = Math.round((context.mouseY - this.lastY) / scale);

            if (this.dragging == 1)
            {
                float newX = this.dragOrigin.x + dx;
                float newY = this.dragOrigin.y + dy;

                if (newX != face.origin.x || newY != face.origin.y)
                {
                    face.origin.set(newX, newY);
                    editor.uvChanged();
                    editor.fillFace();
                }
            }
            else
            {
                float newW = this.dragSize.x + dx;
                float newH = this.dragSize.y + dy;

                if (newW != face.size.x || newH != face.size.y)
                {
                    face.size.set(newW, newH);
                    editor.uvChanged();
                    editor.fillFace();
                }
            }
        }
    }
}