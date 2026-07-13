package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelUV;
import mchorse.bbs_mod.cubic.editor.ModelEditorData;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.utils.UICanvasEditor;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.colors.Colors;
import org.joml.Vector2f;

import java.util.function.BiConsumer;

/**
 * The UV editor in Model mode's right sidebar. A pan/zoom texture map (a
 * {@link UICanvasEditor}, like the crop editor) draws the model's texture with the
 * six per-face UV rects on top — pick/move/resize a face, or slide the whole box
 * net — plus two field sections: <b>UV</b> (per-face U/V, Width/Height, Rotation)
 * and <b>Box UV</b> (the layout toggle, mirror and the net's U/V offset).
 *
 * <p>The six per-face UVs are the canonical, always-rendered representation. The
 * Box UV Layout toggle does not switch to a different data mode — while on, the
 * editor lays the faces out as a box net (from the U/V offset and mirror) and keeps
 * them in sync as the cube resizes, writing into those same per-face UVs; the UV
 * section then goes read-only. Off, the faces stay put and edit face by face.</p>
 */
public class UIModelUVEditor extends UIElement
{
    private static final String[] FACE_NAMES = {"front", "back", "right", "left", "top", "bottom"};
    private static final int[] FACE_COLORS = {0xFF5555, 0xFFAA00, 0x55FF55, 0x00AAAA, 0x5555FF, 0xFF55FF};

    private static final int HANDLE_SIZE = 8;
    private static final int CANVAS_HEIGHT = 220;

    private final UIModelEditorPanel panel;
    private Model model;
    private ModelCube cube;
    private int selected;

    private final UICanvas canvas;

    private final UITrackpad u;
    private final UITrackpad v;
    private final UITrackpad width;
    private final UITrackpad height;
    private final UITrackpad rotation;

    private final UIToggle boxToggle;
    private final UIToggle boxMirror;
    private final UITrackpad boxU;
    private final UITrackpad boxV;

    public UIModelUVEditor(UIModelEditorPanel panel)
    {
        super();

        this.panel = panel;

        this.canvas = new UICanvas();
        this.canvas.h(CANVAS_HEIGHT);
        /* the base's corner controls panel is unused here — the fields live in the sections below */
        this.canvas.editor.setVisible(false);

        this.u = this.faceTrackpad((face, value) -> face.origin.x = value);
        this.v = this.faceTrackpad((face, value) -> face.origin.y = value);
        this.width = this.faceTrackpad((face, value) -> face.size.x = value);
        this.height = this.faceTrackpad((face, value) -> face.size.y = value);
        this.rotation = new UITrackpad(this::rotateFace);
        this.rotation.increment(90D);

        this.boxToggle = new UIToggle(UIKeys.MODEL_EDITOR_UV_LAYOUT, (b) -> this.toggleBoxUV());
        this.boxMirror = new UIToggle(UIKeys.MODEL_EDITOR_UV_MIRROR, (b) -> this.applyBoxLayout());
        this.boxU = this.boxTrackpad(true);
        this.boxV = this.boxTrackpad(false);

        /* UV section: per-face U/V, Width/Height, Rotation (each row labelled on top) */
        UISection uvSection = new UISection(UIKeys.MODEL_EDITOR_UV_UV);
        uvSection.rememberAs("model_editor_uv_faces");
        uvSection.fields.add(UI.row(UI.label(UIKeys.MODEL_EDITOR_UV_U), UI.label(UIKeys.MODEL_EDITOR_UV_V)));
        uvSection.fields.add(UI.row(this.u, this.v));
        uvSection.fields.add(UI.row(UI.label(UIKeys.MODEL_EDITOR_UV_WIDTH), UI.label(UIKeys.MODEL_EDITOR_UV_HEIGHT)));
        uvSection.fields.add(UI.row(this.width, this.height));
        uvSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_UV_ROTATION));
        uvSection.fields.add(this.rotation);

        /* Box UV section: the maintained-net toggle, mirror and the net's U/V offset */
        UISection boxSection = new UISection(UIKeys.MODEL_EDITOR_UV_BOX_UV);
        boxSection.rememberAs("model_editor_uv_box");
        boxSection.fields.add(this.boxToggle, this.boxMirror);
        boxSection.fields.add(UI.row(UI.label(UIKeys.MODEL_EDITOR_UV_U), UI.label(UIKeys.MODEL_EDITOR_UV_V)));
        boxSection.fields.add(UI.row(this.boxU, this.boxV));

        this.column(UIConstants.MARGIN).vertical().stretch();
        this.add(UI.label(UIKeys.MODEL_EDITOR_UV_TITLE), this.canvas, uvSection, boxSection);
    }

    /** Point the editor at a cube (or null when a group/mesh is selected — everything then disables). */
    public void setCube(ModelCube cube)
    {
        ModelEditorData data = this.panel.getData();

        this.model = data != null && data.getModelInstance().getModel() instanceof Model m ? m : null;
        this.cube = cube;
        this.selected = 0;

        /* size the canvas to the texture once (keep the pan/zoom across cube selections) */
        if (this.model != null && (this.canvas.getWidth() != this.model.textureWidth || this.canvas.getHeight() != this.model.textureHeight))
        {
            this.canvas.setSize(this.model.textureWidth, this.model.textureHeight);
        }

        this.fillFields();
        this.updateEnabled();
    }

    /** Re-read the current values into the fields (after a box relayout or a canvas drag). */
    public void refreshFaces()
    {
        this.fillFields();
    }

    /** Fit the texture into the map — called once the sidebar is shown and its area is valid. */
    public void fitCanvas()
    {
        this.canvas.resetView();
    }

    private void toggleBoxUV()
    {
        if (this.cube == null)
        {
            return;
        }

        this.cube.boxUV = this.boxToggle.getValue();

        if (this.cube.boxUV)
        {
            /* first time on: seed the offset from where the faces already sit; a set offset is kept */
            if (this.cube.boxUVOffset.x == 0F && this.cube.boxUVOffset.y == 0F)
            {
                this.cube.boxUVOffset.set(this.detectBoxOffset(this.cube));
            }

            this.cube.boxUVMirror = this.boxMirror.getValue();
            this.cube.setupBoxUV(this.cube.boxUVOffset, this.cube.boxUVMirror);
        }

        this.fillFields();
        this.updateEnabled();
        this.uvChanged();
    }

    /** Re-lay the box net from the cube's stored offset/mirror and mirror the result into the fields. */
    private void applyBoxLayout()
    {
        if (this.cube == null || !this.cube.boxUV)
        {
            return;
        }

        this.cube.boxUVMirror = this.boxMirror.getValue();
        this.cube.setupBoxUV(this.cube.boxUVOffset, this.cube.boxUVMirror);

        this.fillFields();
        this.uvChanged();
    }

    /**
     * A candidate box UV offset for a cube not yet in box mode: the top-left corner
     * of its current UV footprint, so enabling the toggle lays the net out roughly
     * where the faces already are rather than jumping to the texture origin.
     */
    private Vector2f detectBoxOffset(ModelCube cube)
    {
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;

        for (ModelUV face : this.facesOf(cube))
        {
            if (face != null)
            {
                minX = Math.min(minX, Math.min(face.sx(), face.ex()));
                minY = Math.min(minY, Math.min(face.sy(), face.ey()));
            }
        }

        if (minX == Float.MAX_VALUE)
        {
            return new Vector2f();
        }

        return new Vector2f(Math.max(0F, minX), Math.max(0F, minY));
    }

    private void rotateFace(Double value)
    {
        ModelUV face = this.face();

        if (face != null && !this.isBoxUV())
        {
            /* quads rotate in quarter turns only */
            face.rotation = Math.round(value.floatValue() / 90F) * 90F;
            this.rotation.setValue(face.rotation);
            this.uvChanged();
        }
    }

    /** A per-face field: applies to the selected face's UV (per-face mode only). */
    private UITrackpad faceTrackpad(BiConsumer<ModelUV, Float> apply)
    {
        UITrackpad trackpad = new UITrackpad((value) ->
        {
            ModelUV face = this.face();

            if (face != null && !this.isBoxUV())
            {
                apply.accept(face, value.floatValue());
                this.uvChanged();
            }
        });

        trackpad.limit(-4096D, 4096D, true);

        return trackpad;
    }

    /** A box-offset field: edits the net's U/V offset (box mode only). */
    private UITrackpad boxTrackpad(boolean horizontal)
    {
        UITrackpad trackpad = new UITrackpad((value) ->
        {
            if (this.cube != null && this.isBoxUV())
            {
                if (horizontal)
                {
                    this.cube.boxUVOffset.x = value.floatValue();
                }
                else
                {
                    this.cube.boxUVOffset.y = value.floatValue();
                }

                this.applyBoxLayout();
            }
        });

        trackpad.limit(-4096D, 4096D, true);

        return trackpad;
    }

    private boolean isBoxUV()
    {
        return this.cube != null && this.cube.boxUV;
    }

    private ModelUV[] facesOf(ModelCube cube)
    {
        return new ModelUV[] {cube.front, cube.back, cube.right, cube.left, cube.top, cube.bottom};
    }

    private ModelUV[] faces()
    {
        return this.cube == null ? new ModelUV[6] : this.facesOf(this.cube);
    }

    private ModelUV face()
    {
        ModelUV[] faces = this.faces();

        return this.selected >= 0 && this.selected < faces.length ? faces[this.selected] : null;
    }

    private void pickFace(int index)
    {
        this.selected = index;

        this.fillFields();
    }

    /** Fill both sections' fields from the current face/cube. */
    private void fillFields()
    {
        ModelUV face = this.face();

        if (face != null)
        {
            this.u.setValue(face.origin.x);
            this.v.setValue(face.origin.y);
            this.width.setValue(face.size.x);
            this.height.setValue(face.size.y);
            this.rotation.setValue(face.rotation);
        }

        if (this.cube != null)
        {
            this.boxToggle.setValue(this.cube.boxUV);
            this.boxMirror.setValue(this.cube.boxUVMirror);
            this.boxU.setValue(this.cube.boxUVOffset.x);
            this.boxV.setValue(this.cube.boxUVOffset.y);
        }
    }

    /** Enable per-face fields only when a cube is selected and box UV is off; box fields only when it is on. */
    private void updateEnabled()
    {
        boolean hasCube = this.cube != null;
        boolean box = this.isBoxUV();
        boolean perFace = hasCube && !box;

        this.u.setEnabled(perFace);
        this.v.setEnabled(perFace);
        this.width.setEnabled(perFace);
        this.height.setEnabled(perFace);
        this.rotation.setEnabled(perFace);

        this.boxToggle.setEnabled(hasCube);
        this.boxMirror.setEnabled(box);
        this.boxU.setEnabled(box);
        this.boxV.setEnabled(box);
    }

    private void uvChanged()
    {
        if (this.model != null && this.cube != null)
        {
            this.cube.generateQuads(this.model.textureWidth, this.model.textureHeight);
            this.panel.geometryChanged();
        }
    }

    /**
     * The pan/zoom UV map. Panning (middle-mouse or Ctrl+drag) and zooming (wheel)
     * come from {@link UICanvasEditor}; a plain drag edits — a face's move/resize in
     * per-face mode, or the whole net's offset in box mode.
     */
    private class UICanvas extends UICanvasEditor
    {
        /** 0 = none, 1 = move face, 2 = resize face, 3 = move the box net offset. */
        private int editMode;
        private final Vector2f dragStart = new Vector2f();

        @Override
        protected void startDragging(UIContext context)
        {
            super.startDragging(context);

            this.editMode = 0;

            UIModelUVEditor editor = UIModelUVEditor.this;

            /* middle-mouse / Ctrl+drag pans (base handles it); nothing to edit without a cube */
            if (this.mouse != 0 || editor.cube == null || editor.model == null)
            {
                return;
            }

            /* box mode: any press starts a whole-net offset drag */
            if (editor.isBoxUV())
            {
                this.editMode = 3;
                this.dragStart.set(editor.cube.boxUVOffset);

                return;
            }

            /* per-face: the selected face's end corner resizes, else pick/move a face */
            ModelUV selected = editor.face();

            if (selected != null)
            {
                int hx = this.toX(selected.ex() - this.w / 2.0);
                int hy = this.toY(selected.ey() - this.h / 2.0);

                if (Math.abs(context.mouseX - hx) <= HANDLE_SIZE && Math.abs(context.mouseY - hy) <= HANDLE_SIZE)
                {
                    this.editMode = 2;
                    this.dragStart.set(selected.size);

                    return;
                }
            }

            ModelUV[] faces = editor.faces();

            for (int i = faces.length - 1; i >= 0; i--)
            {
                ModelUV face = faces[i];

                if (face == null)
                {
                    continue;
                }

                int x1 = this.toX(Math.min(face.sx(), face.ex()) - this.w / 2.0);
                int y1 = this.toY(Math.min(face.sy(), face.ey()) - this.h / 2.0);
                int x2 = this.toX(Math.max(face.sx(), face.ex()) - this.w / 2.0);
                int y2 = this.toY(Math.max(face.sy(), face.ey()) - this.h / 2.0);

                if (context.mouseX >= x1 && context.mouseX <= x2 && context.mouseY >= y1 && context.mouseY <= y2)
                {
                    editor.pickFace(i);
                    this.editMode = 1;
                    this.dragStart.set(face.origin);

                    return;
                }
            }
        }

        @Override
        protected void dragging(UIContext context)
        {
            super.dragging(context);

            UIModelUVEditor editor = UIModelUVEditor.this;

            if (!this.dragging || this.mouse != 0 || this.editMode == 0 || editor.cube == null)
            {
                return;
            }

            int dx = Math.round((context.mouseX - this.lastX) / (float) this.scaleX.getZoom());
            int dy = Math.round((context.mouseY - this.lastY) / (float) this.scaleY.getZoom());

            if (this.editMode == 3)
            {
                editor.cube.boxUVOffset.set(this.dragStart.x + dx, this.dragStart.y + dy);
                editor.applyBoxLayout();

                return;
            }

            ModelUV face = editor.face();

            if (face == null)
            {
                return;
            }

            if (this.editMode == 1)
            {
                face.origin.set(this.dragStart.x + dx, this.dragStart.y + dy);
            }
            else
            {
                face.size.set(this.dragStart.x + dx, this.dragStart.y + dy);
            }

            editor.uvChanged();
            editor.fillFields();
        }

        @Override
        public boolean subMouseScrolled(UIContext context)
        {
            /* zoom over the map, and consume the wheel so the sidebar scroll view doesn't also move */
            boolean inside = this.area.isInside(context.mouseX, context.mouseY);
            boolean result = super.subMouseScrolled(context);

            return inside || result;
        }

        @Override
        protected void renderCanvasFrame(UIContext context)
        {
            UIModelUVEditor editor = UIModelUVEditor.this;

            int tx = this.toX(-this.w / 2.0);
            int ty = this.toY(-this.h / 2.0);
            int tex = this.toX(this.w / 2.0);
            int tey = this.toY(this.h / 2.0);

            Link link = editor.panel.getData() == null ? null : editor.panel.getData().getModelInstance().getTexture();
            Texture texture = link == null ? null : context.render.getTextures().getTexture(link);

            if (texture != null)
            {
                context.batcher.fullTexturedBox(texture, tx, ty, tex - tx, tey - ty);
            }

            context.batcher.outline(tx, ty, tex, tey, Colors.WHITE);

            if (editor.cube == null)
            {
                return;
            }

            ModelUV[] faces = editor.faces();
            boolean box = editor.isBoxUV();

            for (int i = 0; i < faces.length; i++)
            {
                ModelUV face = faces[i];

                if (face == null)
                {
                    continue;
                }

                /* in box mode the whole net moves together, so nothing is singled out */
                boolean isSelected = !box && i == editor.selected;
                int color = FACE_COLORS[i];
                int x1 = this.toX(Math.min(face.sx(), face.ex()) - this.w / 2.0);
                int y1 = this.toY(Math.min(face.sy(), face.ey()) - this.h / 2.0);
                int x2 = this.toX(Math.max(face.sx(), face.ex()) - this.w / 2.0);
                int y2 = this.toY(Math.max(face.sy(), face.ey()) - this.h / 2.0);

                context.batcher.box(x1, y1, x2, y2, Colors.A25 | color);
                context.batcher.outline(x1, y1, x2, y2, isSelected ? Colors.WHITE : Colors.A100 | color);
                context.batcher.textCard(FACE_NAMES[i], x1 + 2, y1 + 2);

                if (isSelected)
                {
                    int hx = this.toX(face.ex() - this.w / 2.0);
                    int hy = this.toY(face.ey() - this.h / 2.0);

                    context.batcher.box(hx - 3, hy - 3, hx + 3, hy + 3, Colors.WHITE);
                }
            }
        }
    }
}
