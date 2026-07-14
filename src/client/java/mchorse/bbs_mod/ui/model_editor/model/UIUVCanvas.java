package mchorse.bbs_mod.ui.model_editor.model;

import mchorse.bbs_mod.cubic.data.model.ModelUV;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.UICanvasEditor;
import mchorse.bbs_mod.utils.colors.Colors;
import org.joml.Vector2f;

/**
 * The pan/zoom UV map. Panning (middle-mouse or Ctrl+drag) and zooming (wheel)
 * come from {@link UICanvasEditor}; a plain drag edits — a face's move/resize in
 * per-face mode, or the whole net's offset in box mode.
 */
class UIUVCanvas extends UICanvasEditor
{
    private static final String[] FACE_NAMES = {"front", "back", "right", "left", "top", "bottom"};
    private static final int[] FACE_COLORS = {0xFF5555, 0xFFAA00, 0x55FF55, 0x00AAAA, 0x5555FF, 0xFF55FF};

    private static final int HANDLE_SIZE = 8;

    private final UIModelUVEditor uiModelUVEditor;
    /**
     * 0 = none, 1 = move face, 2 = resize face, 3 = move the box net offset.
     */
    private int editMode;
    private final Vector2f dragStart = new Vector2f();

    public UIUVCanvas(UIModelUVEditor uiModelUVEditor)
    {
        this.uiModelUVEditor = uiModelUVEditor;
    }

    @Override
    protected void startDragging(UIContext context)
    {
        super.startDragging(context);

        this.editMode = 0;

        UIModelUVEditor editor = uiModelUVEditor;

        /* middle-mouse / Ctrl+drag pans (base handles it); nothing to edit without a cube */
        if (this.mouse != 0 || editor.getCube() == null || editor.getModel() == null)
        {
            return;
        }

        /* box mode: any press starts a whole-net offset drag */
        if (editor.isBoxUV())
        {
            this.editMode = 3;
            this.dragStart.set(editor.getCube().boxUVOffset);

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

        UIModelUVEditor editor = uiModelUVEditor;

        if (!this.dragging || this.mouse != 0 || this.editMode == 0 || editor.getCube() == null)
        {
            return;
        }

        int dx = Math.round((context.mouseX - this.lastX) / (float) this.scaleX.getZoom());
        int dy = Math.round((context.mouseY - this.lastY) / (float) this.scaleY.getZoom());

        if (this.editMode == 3)
        {
            editor.getCube().boxUVOffset.set(this.dragStart.x + dx, this.dragStart.y + dy);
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
        UIModelUVEditor editor = uiModelUVEditor;

        int tx = this.toX(-this.w / 2.0);
        int ty = this.toY(-this.h / 2.0);
        int tex = this.toX(this.w / 2.0);
        int tey = this.toY(this.h / 2.0);

        Link link = editor.getPanel().getData() == null ? null : editor.getPanel().getData().getModelInstance().getTexture();
        Texture texture = link == null ? null : context.render.getTextures().getTexture(link);

        if (texture != null)
        {
            context.batcher.fullTexturedBox(texture, tx, ty, tex - tx, tey - ty);
        }

        context.batcher.outline(tx, ty, tex, tey, Colors.WHITE);

        if (editor.getCube() == null)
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
            boolean isSelected = !box && i == editor.getSelected();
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
