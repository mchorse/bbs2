package mchorse.bbs_mod.ui.model_editor.model;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelUV;
import mchorse.bbs_mod.cubic.editor.ModelEditorData;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.utils.UICanvasEditor;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import org.joml.Vector2f;

import java.util.function.BiConsumer;

/**
 * The UV editor in Model mode's right sidebar. A pan/zoom texture map (a
 * {@link UICanvasEditor}, like the crop editor) draws the model's texture with the
 * six per-face UV rects on top — pick/move/resize a face, or slide the whole box
 * net — plus a single <b>UV</b> field section (U/V, Width/Height, Rotation) and a
 * header bar whose row of icons toggles the box net and its mirror.
 *
 * <p>The six per-face UVs are the canonical, always-rendered representation. The
 * box UV toggle does not switch to a different data mode — while on, the editor lays
 * the faces out as a box net (from the U/V offset and mirror) and keeps them in sync
 * as the cube resizes, writing into those same per-face UVs. The U/V fields then
 * drive the net's offset instead of a face origin, and Width/Height/Rotation go
 * read-only. Off, the faces stay put and edit face by face.</p>
 */
public class UIModelUVEditor extends UIElement
{
    private static final int CANVAS_HEIGHT = 220;

    /** Header bar height, and the title's left inset (matching UISection's title padding). */
    private static final int HEADER_BAR_HEIGHT = 20;
    private static final int TITLE_INSET = 4;

    private final UIModelEditorPanel panel;
    private Model model;
    private ModelCube cube;
    private int selected;

    private final UIUVCanvas canvas;

    private final UITrackpad u;
    private final UITrackpad v;
    private final UITrackpad width;
    private final UITrackpad height;
    private final UITrackpad rotation;

    private final UIIcon boxIcon;
    private final UIIcon mirrorIcon;
    private final UIElement header;

    public UIModelUVEditor(UIModelEditorPanel panel)
    {
        super();

        this.panel = panel;

        this.canvas = new UIUVCanvas(this);
        this.canvas.h(CANVAS_HEIGHT);
        /* the base's corner controls panel is unused here — the fields live in the UV section below */
        this.canvas.editor.setVisible(false);

        this.u = this.uvTrackpad(true);
        this.v = this.uvTrackpad(false);
        this.width = this.faceTrackpad((face, value) -> face.size.x = value);
        this.height = this.faceTrackpad((face, value) -> face.size.y = value);
        this.rotation = new UITrackpad(this::rotateFace);
        this.rotation.increment(90D);

        /* Header bar (a25) at the top: the title on the left, aligned like a UISection
         * header, and the box UV toggle (Icons.SQUARE) and its mirror (Icons.EXCHANGE)
         * as a row of 20x20 icons on the right, each highlighted while on. */
        this.boxIcon = new UIIcon(Icons.SQUARE, (b) -> this.toggleBoxUV());
        this.boxIcon.highlight(() -> this.isBoxUV() ? Direction.BOTTOM : null);
        this.boxIcon.wh(20, 20).tooltip(UIKeys.MODEL_EDITOR_UV_LAYOUT, Direction.BOTTOM);

        this.mirrorIcon = new UIIcon(Icons.EXCHANGE, (b) -> this.toggleMirror());
        this.mirrorIcon.highlight(() -> this.isBoxUV() && this.cube.boxUVMirror ? Direction.BOTTOM : null);
        this.mirrorIcon.wh(20, 20).tooltip(UIKeys.MODEL_EDITOR_UV_MIRROR, Direction.BOTTOM);

        this.header = new UIElement();
        this.header.h(HEADER_BAR_HEIGHT);

        UILabel title = UI.label(UIKeys.MODEL_EDITOR_UV_TITLE);
        title.labelAnchor(0F, 0.5F);
        title.relative(this.header).x(TITLE_INSET).y(0F).w(1F, -TITLE_INSET).h(1F);

        UIElement icons = new UIElement();
        icons.relative(this.header).x(1F).y(0.5F).anchor(1F, 0.5F).row(0).resize();
        icons.add(this.boxIcon, this.mirrorIcon);

        this.header.add(new UIRenderable(this::renderHeaderBar), title, icons);

        /* UV section: the selected face's U/V (or the box net's U/V offset while box
         * UV is on), Width/Height, Rotation (each row labelled on top) */
        UISection uvSection = new UISection(UIKeys.MODEL_EDITOR_UV_UV);
        uvSection.rememberAs("model_editor_uv_faces");
        uvSection.fields.add(UI.row(UI.label(UIKeys.MODEL_EDITOR_UV_U), UI.label(UIKeys.MODEL_EDITOR_UV_V)));
        uvSection.fields.add(UI.row(this.u, this.v));
        uvSection.fields.add(UI.row(UI.label(UIKeys.MODEL_EDITOR_UV_WIDTH), UI.label(UIKeys.MODEL_EDITOR_UV_HEIGHT)));
        uvSection.fields.add(UI.row(this.width, this.height));
        uvSection.fields.add(UI.label(UIKeys.MODEL_EDITOR_UV_ROTATION));
        uvSection.fields.add(this.rotation);

        this.column(UIConstants.MARGIN).vertical().stretch();
        this.add(this.header, this.canvas, uvSection);
    }

    public UIModelEditorPanel getPanel()
    {
        return this.panel;
    }

    public ModelCube getCube()
    {
        return this.cube;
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

    public Model getModel()
    {
        return this.model;
    }

    public int getSelected()
    {
        return this.selected;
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

        this.cube.boxUV = !this.cube.boxUV;

        if (this.cube.boxUV)
        {
            /* first time on: seed the offset from where the faces already sit; a set offset is kept */
            if (this.cube.boxUVOffset.x == 0F && this.cube.boxUVOffset.y == 0F)
            {
                this.cube.boxUVOffset.set(this.detectBoxOffset(this.cube));
            }

            this.cube.setupBoxUV(this.cube.boxUVOffset, this.cube.boxUVMirror);
        }

        this.fillFields();
        this.updateEnabled();
        this.uvChanged();
    }

    /** Re-lay the box net from the cube's stored offset/mirror and mirror the result into the fields. */
    public void applyBoxLayout()
    {
        if (this.cube == null || !this.cube.boxUV)
        {
            return;
        }

        this.cube.setupBoxUV(this.cube.boxUVOffset, this.cube.boxUVMirror);

        this.fillFields();
        this.uvChanged();
    }

    /** Flip the box net's mirror (box mode only) and re-lay it. */
    private void toggleMirror()
    {
        if (this.cube == null || !this.cube.boxUV)
        {
            return;
        }

        this.cube.boxUVMirror = !this.cube.boxUVMirror;
        this.applyBoxLayout();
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

    /**
     * A U/V field: in per-face mode it edits the selected face's origin; while box
     * UV is on it drives the whole net's U/V offset instead.
     */
    private UITrackpad uvTrackpad(boolean horizontal)
    {
        UITrackpad trackpad = new UITrackpad((value) ->
        {
            if (this.cube == null)
            {
                return;
            }

            if (this.isBoxUV())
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

                return;
            }

            ModelUV face = this.face();

            if (face != null)
            {
                if (horizontal)
                {
                    face.origin.x = value.floatValue();
                }
                else
                {
                    face.origin.y = value.floatValue();
                }

                this.uvChanged();
            }
        });

        trackpad.limit(-4096D, 4096D, true);

        return trackpad;
    }

    public boolean isBoxUV()
    {
        return this.cube != null && this.cube.boxUV;
    }

    private ModelUV[] facesOf(ModelCube cube)
    {
        return new ModelUV[] {cube.front, cube.back, cube.right, cube.left, cube.top, cube.bottom};
    }

    public ModelUV[] faces()
    {
        return this.cube == null ? new ModelUV[6] : this.facesOf(this.cube);
    }

    public ModelUV face()
    {
        ModelUV[] faces = this.faces();

        return this.selected >= 0 && this.selected < faces.length ? faces[this.selected] : null;
    }

    public void pickFace(int index)
    {
        this.selected = index;

        this.fillFields();
    }

    /** Refill the fields from the current face/cube (U/V follow the active mode). */
    public void fillFields()
    {
        ModelUV face = this.face();

        if (face != null)
        {
            this.width.setValue(face.size.x);
            this.height.setValue(face.size.y);
            this.rotation.setValue(face.rotation);
        }

        /* U/V show the box net's offset in box mode, otherwise the selected face's origin */
        if (this.isBoxUV())
        {
            this.u.setValue(this.cube.boxUVOffset.x);
            this.v.setValue(this.cube.boxUVOffset.y);
        }
        else if (face != null)
        {
            this.u.setValue(face.origin.x);
            this.v.setValue(face.origin.y);
        }
    }

    /** U/V edit in both modes (face origin, or the net offset); the rest are per-face only. */
    private void updateEnabled()
    {
        boolean hasCube = this.cube != null;
        boolean box = this.isBoxUV();
        boolean perFace = hasCube && !box;

        this.u.setEnabled(hasCube);
        this.v.setEnabled(hasCube);
        this.width.setEnabled(perFace);
        this.height.setEnabled(perFace);
        this.rotation.setEnabled(perFace);

        this.boxIcon.setEnabled(hasCube);
        this.mirrorIcon.setEnabled(box);
    }

    public void uvChanged()
    {
        if (this.model != null && this.cube != null)
        {
            this.cube.generateQuads(this.model.textureWidth, this.model.textureHeight);
            this.panel.geometryChanged();
        }
    }

    private void renderHeaderBar(UIContext context)
    {
        this.header.area.render(context.batcher, BBSColors.a50());
    }
}
