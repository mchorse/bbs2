package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.camera.clips.IPlaceableClip;
import mchorse.bbs_mod.camera.clips.misc.OverlayBox;
import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.settings.values.core.ValuePlacement;
import mchorse.bbs_mod.ui.film.clips.widgets.UIPlacement;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.graphics.MatrixStack;
import mchorse.bbs_mod.graphics.RotationAxis;
import org.joml.Vector2f;
import mchorse.bbs_mod.graphics.window.Input;

public class UIPlacementGizmo
{
    private static final int HANDLE_SIZE = 3;
    private static final int ROTATION_OFFSET = 7;
    private static final float MIN_SCALE_DISTANCE = 4F;

    private static final int MODE_NONE = 0;
    private static final int MODE_MOVE = 1;
    private static final int MODE_SCALE = 2;
    private static final int MODE_SCALE_X = 3;
    private static final int MODE_SCALE_Y = 4;
    private static final int MODE_ROTATE = 5;

    private final UIFilmPanel panel;
    private final OverlayBox startBox = new OverlayBox();
    private final Vector2f local = new Vector2f();
    private final Vector2f[] points = {new Vector2f(), new Vector2f(), new Vector2f(), new Vector2f(), new Vector2f(), new Vector2f(), new Vector2f(), new Vector2f()};

    private int mode = MODE_NONE;
    private float startUnitX;
    private float startUnitY;
    private float startLocalX;
    private float startLocalY;
    private double previousAngle;
    private double rotationDelta;
    private Placement startPlacement;
    private ValuePlacement editedValue;
    private int startCursor;

    public UIPlacementGizmo(UIFilmPanel panel)
    {
        this.panel = panel;
    }

    public boolean isDragging()
    {
        return this.mode != MODE_NONE;
    }

    private ValuePlacement getPlacement()
    {
        if (
            this.panel.isReplayMode() || this.panel.isFlying() || this.panel.isRunning() ||
            this.panel.getController().isControlling() || this.panel.getController().isRecording() ||
            !UIBaseMenu.renderAxes || (!this.isDragging() && UIBaseMenu.isHideGizmoHeld())
        ) {
            return null;
        }

        Clip clip = this.panel.cameraEditor.getClip();

        if (clip == null || !clip.enabled.get())
        {
            return null;
        }

        int cursor = this.panel.getCursor();

        if (cursor < clip.tick.get() || cursor >= clip.tick.get() + clip.duration.get())
        {
            return null;
        }

        return clip instanceof IPlaceableClip placeable ? placeable.getPlacement() : null;
    }

    private OverlayBox getBox()
    {
        Clip clip = this.panel.cameraEditor.getClip();
        OverlayBox box = clip instanceof IPlaceableClip placeable ? placeable.getOverlayBox() : null;

        return box == null || box.unitWidth <= 0F ? null : box;
    }

    private float toUnitX(float x, Area viewport, float unitWidth)
    {
        return (x - viewport.x) / viewport.w * unitWidth;
    }

    private float toUnitY(float y, Area viewport)
    {
        return (y - viewport.y) / viewport.h * Placement.HEIGHT;
    }

    private float toScreenX(float unitX, Area viewport, float unitWidth)
    {
        return viewport.x + unitX / unitWidth * viewport.w;
    }

    private float toScreenY(float unitY, Area viewport)
    {
        return viewport.y + unitY / Placement.HEIGHT * viewport.h;
    }

    private void updatePoints(OverlayBox box, Area viewport)
    {
        this.updatePoint(0, box, viewport, 0F, 0F);
        this.updatePoint(1, box, viewport, box.w / 2F, 0F);
        this.updatePoint(2, box, viewport, box.w, 0F);
        this.updatePoint(3, box, viewport, box.w, box.h / 2F);
        this.updatePoint(4, box, viewport, box.w, box.h);
        this.updatePoint(5, box, viewport, box.w / 2F, box.h);
        this.updatePoint(6, box, viewport, 0F, box.h);
        this.updatePoint(7, box, viewport, 0F, box.h / 2F);
    }

    private void updatePoint(int index, OverlayBox box, Area viewport, float x, float y)
    {
        Vector2f point = box.toWorld(x, y, this.points[index]);

        point.set(this.toScreenX(point.x, viewport, box.unitWidth), this.toScreenY(point.y, viewport));
    }

    private int getMode(float mouseX, float mouseY, OverlayBox box, Area viewport)
    {
        int handle = HANDLE_SIZE + 2;

        for (int i = 0; i < this.points.length; i += 2)
        {
            if (this.isNear(mouseX, mouseY, this.points[i], handle))
            {
                return this.isScaleHandleDisabled(box, i) ? MODE_MOVE : MODE_SCALE;
            }
        }

        for (int i = 1; i < this.points.length; i += 2)
        {
            if (this.isNear(mouseX, mouseY, this.points[i], handle))
            {
                if (this.isScaleHandleDisabled(box, i))
                {
                    return MODE_MOVE;
                }

                return i == 3 || i == 7 ? MODE_SCALE_X : MODE_SCALE_Y;
            }
        }

        box.toLocal(this.toUnitX(mouseX, viewport, box.unitWidth), this.toUnitY(mouseY, viewport), this.local);

        if (this.local.x >= 0F && this.local.x <= box.w && this.local.y >= 0F && this.local.y <= box.h)
        {
            return MODE_MOVE;
        }

        for (int i = 0; i < this.points.length; i += 2)
        {
            if (this.isNear(mouseX, mouseY, this.points[i], ROTATION_OFFSET + 3))
            {
                return MODE_ROTATE;
            }
        }

        return MODE_NONE;
    }

    private boolean isScaleHandleDisabled(OverlayBox box, int index)
    {
        if (index == 1 || index == 5)
        {
            float y = box.y + (index == 5 ? box.h : 0F);

            return Math.abs(y - box.pivotY) < 0.001F;
        }

        if (index == 3 || index == 7)
        {
            float x = box.x + (index == 3 ? box.w : 0F);

            return Math.abs(x - box.pivotX) < 0.001F;
        }

        float x = box.x + (index == 2 || index == 4 ? box.w : 0F);
        float y = box.y + (index == 4 || index == 6 ? box.h : 0F);

        return Math.abs(x - box.pivotX) < 0.001F && Math.abs(y - box.pivotY) < 0.001F;
    }

    private boolean isNear(float mouseX, float mouseY, Vector2f point, int distance)
    {
        return Math.abs(mouseX - point.x) <= distance && Math.abs(mouseY - point.y) <= distance;
    }

    public boolean mouseClicked(UIContext context, Area viewport)
    {
        if (context.mouseButton != 0 || viewport.w <= 0 || viewport.h <= 0)
        {
            return false;
        }

        ValuePlacement value = this.getPlacement();
        OverlayBox box = value == null ? null : this.getBox();

        if (box == null)
        {
            return false;
        }

        this.updatePoints(box, viewport);

        int mode = this.getMode(context.mouseX, context.mouseY, box, viewport);

        if (mode == MODE_NONE || (Window.isAltPressed() && mode != MODE_MOVE))
        {
            return false;
        }

        this.panel.cameraEditor.markLastUndoNoMerging();
        this.mode = mode;
        this.startUnitX = this.toUnitX(context.mouseX, viewport, box.unitWidth);
        this.startUnitY = this.toUnitY(context.mouseY, viewport);
        this.startBox.set(box);
        this.startBox.toLocal(this.startUnitX, this.startUnitY, this.local);
        this.startLocalX = this.local.x - (box.pivotX - box.x);
        this.startLocalY = this.local.y - (box.pivotY - box.y);
        this.previousAngle = Math.atan2(this.startUnitY - box.pivotY, this.startUnitX - box.pivotX);
        this.rotationDelta = 0D;
        this.startPlacement = UIPlacement.read(this.panel.cameraEditor, value);
        this.editedValue = value;
        this.startCursor = this.panel.getCursor();

        return true;
    }

    public boolean mouseReleased(UIContext context)
    {
        if (this.mode == MODE_NONE || context.mouseButton != 0)
        {
            return false;
        }

        this.stop();

        return true;
    }

    private void stop()
    {
        this.mode = MODE_NONE;
        this.startPlacement = null;
        this.editedValue = null;
        this.panel.cameraEditor.markLastUndoNoMerging();
    }

    private void updateDrag(UIContext context, Area viewport)
    {
        ValuePlacement value = this.getPlacement();

        if (value != this.editedValue || value == null || this.panel.getCursor() != this.startCursor)
        {
            this.stop();

            return;
        }

        float unitX = this.toUnitX(context.mouseX, viewport, this.startBox.unitWidth);
        float unitY = this.toUnitY(context.mouseY, viewport);
        boolean chained = UIPlacement.isChained() || value.uniformScale.get();
        Placement edited = this.dragPlacement(unitX, unitY, chained);
        Placement current = UIPlacement.read(this.panel.cameraEditor, value);

        if (Window.isCtrlPressed())
        {
            this.snapPlacement(edited, chained);
        }

        if (this.mode == MODE_MOVE)
        {
            if (Window.isShiftPressed())
            {
                edited.offsetX = this.startPlacement.offsetX;
            }

            if (Window.isAltPressed())
            {
                edited.offsetY = this.startPlacement.offsetY;
            }
        }

        if (!current.equals(edited))
        {
            UIPlacement.commit(this.panel.cameraEditor, value, current, edited);
        }
    }

    private Placement dragPlacement(float unitX, float unitY, boolean chained)
    {
        Placement edited = this.startPlacement.copy();

        if (this.mode == MODE_MOVE)
        {
            edited.offsetX += unitX - this.startUnitX;
            edited.offsetY += unitY - this.startUnitY;

            return edited;
        }

        if (this.mode == MODE_ROTATE)
        {
            float dx = unitX - this.startBox.pivotX;
            float dy = unitY - this.startBox.pivotY;

            if (Math.hypot(dx, dy) >= MIN_SCALE_DISTANCE)
            {
                double angle = Math.atan2(dy, dx);
                double delta = angle - this.previousAngle;

                this.rotationDelta += Math.atan2(Math.sin(delta), Math.cos(delta));
                this.previousAngle = angle;
            }

            edited.rotation += (float) Math.toDegrees(this.rotationDelta);

            return edited;
        }

        this.startBox.toLocal(unitX, unitY, this.local);

        float x = this.local.x - (this.startBox.pivotX - this.startBox.x);
        float y = this.local.y - (this.startBox.pivotY - this.startBox.y);
        float startX = Math.abs(this.startLocalX);
        float startY = Math.abs(this.startLocalY);

        if (this.mode == MODE_SCALE && chained)
        {
            float startDistance = (float) Math.hypot(startX, startY);

            if (startDistance >= MIN_SCALE_DISTANCE)
            {
                float ratio = (float) Math.hypot(x, y) / startDistance;

                edited.scaleX *= ratio;
                edited.scaleY *= ratio;
            }
        }
        else if (this.mode == MODE_SCALE)
        {
            if (startX >= MIN_SCALE_DISTANCE)
            {
                edited.scaleX *= Math.abs(x) / startX;
            }

            if (startY >= MIN_SCALE_DISTANCE)
            {
                edited.scaleY *= Math.abs(y) / startY;
            }
        }
        else if (this.mode == MODE_SCALE_X && startX >= MIN_SCALE_DISTANCE)
        {
            float ratio = Math.abs(x) / startX;

            edited.scaleX *= ratio;

            if (chained)
            {
                edited.scaleY *= ratio;
            }
        }
        else if (this.mode == MODE_SCALE_Y && startY >= MIN_SCALE_DISTANCE)
        {
            float ratio = Math.abs(y) / startY;

            edited.scaleY *= ratio;

            if (chained)
            {
                edited.scaleX *= ratio;
            }
        }

        return edited;
    }

    private void snapPlacement(Placement placement, boolean chained)
    {
        if (this.mode == MODE_MOVE)
        {
            placement.offsetX = Math.round(placement.offsetX);
            placement.offsetY = Math.round(placement.offsetY);
        }
        else if (this.mode == MODE_ROTATE)
        {
            placement.rotation = Math.round(placement.rotation);
        }
        else if (this.mode == MODE_SCALE || this.mode == MODE_SCALE_X || this.mode == MODE_SCALE_Y)
        {
            if (this.mode != MODE_SCALE_Y || chained)
            {
                placement.scaleX = Math.round(placement.scaleX);
            }

            if (this.mode != MODE_SCALE_X || chained)
            {
                placement.scaleY = Math.round(placement.scaleY);
            }
        }
    }

    public void render(UIContext context, Area viewport)
    {
        ValuePlacement value = this.getPlacement();

        if (value == null || viewport.w <= 0 || viewport.h <= 0)
        {
            if (this.isDragging())
            {
                this.stop();
            }

            return;
        }

        if (this.isDragging())
        {
            if (Window.isMouseButtonPressed(0))
            {
                this.updateDrag(context, viewport);
            }
            else
            {
                this.stop();
            }
        }

        OverlayBox box = this.getBox();

        if (box == null)
        {
            return;
        }

        this.updatePoints(box, viewport);

        int hover = viewport.isInside(context) && !Window.isAltPressed() ? this.getMode(context.mouseX, context.mouseY, box, viewport) : MODE_NONE;
        int color = this.isDragging() ? Colors.WHITE : Colors.A75 | (Colors.WHITE & Colors.RGB);

        if (this.mode == MODE_ROTATE || hover == MODE_ROTATE)
        {
            context.requestCursor(Input.HAND_CURSOR);
        }

        context.batcher.clip(viewport.x, viewport.y, viewport.w, viewport.h, context.menu.width, context.menu.height);

        for (int i = 0; i < this.points.length; i += 2)
        {
            Vector2f a = this.points[i];
            Vector2f b = this.points[(i + 2) % this.points.length];

            this.renderLine(context, a.x, a.y, b.x, b.y, color);
            this.renderRotationHandle(context, i, hover == MODE_ROTATE || this.mode == MODE_ROTATE);
        }

        for (int i = 0; i < this.points.length; i++)
        {
            if (!this.isScaleHandleDisabled(box, i))
            {
                Vector2f point = this.points[i];

                this.renderHandle(context, point.x, point.y);
            }
        }

        float ax = this.toScreenX(box.pivotX, viewport, box.unitWidth);
        float ay = this.toScreenY(box.pivotY, viewport);

        context.batcher.box(ax - 1, ay - 1, ax + 1, ay + 1, Colors.WHITE);
        context.batcher.unclip(context);
    }

    private void renderRotationHandle(UIContext context, int index, boolean active)
    {
        Vector2f corner = this.points[index];
        float xx = this.points[2].x - this.points[0].x;
        float xy = this.points[2].y - this.points[0].y;
        float yx = this.points[6].x - this.points[0].x;
        float yy = this.points[6].y - this.points[0].y;
        float width = (float) Math.hypot(xx, xy);
        float height = (float) Math.hypot(yx, yy);

        if (width < 1F || height < 1F)
        {
            return;
        }

        float signX = index == 0 || index == 6 ? -1F : 1F;
        float signY = index == 0 || index == 2 ? -1F : 1F;
        float ux = xx / width * signX;
        float uy = xy / width * signX;
        float vx = yx / height * signY;
        float vy = yy / height * signY;
        float bendX = corner.x + (ux + vx) * ROTATION_OFFSET;
        float bendY = corner.y + (uy + vy) * ROTATION_OFFSET;
        float length = ROTATION_OFFSET - HANDLE_SIZE;
        int color = active ? Colors.WHITE : Colors.A50 | (Colors.WHITE & Colors.RGB);

        this.renderLine(context, bendX - ux * length, bendY - uy * length, bendX, bendY, color);
        this.renderLine(context, bendX, bendY, bendX - vx * length, bendY - vy * length, color);
    }

    private void renderLine(UIContext context, float x1, float y1, float x2, float y2, int color)
    {
        float dx = x2 - x1;
        float dy = y2 - y1;
        MatrixStack stack = context.batcher.getContext().getMatrices();

        stack.push();
        stack.translate(x1, y1, 0F);
        stack.multiply(RotationAxis.POSITIVE_Z.rotation((float) Math.atan2(dy, dx)));
        context.batcher.box(0F, -0.5F, (float) Math.hypot(dx, dy), 0.5F, color);
        stack.pop();
    }

    private void renderHandle(UIContext context, float x, float y)
    {
        int s = HANDLE_SIZE;

        context.batcher.box(x - s, y - s, x + s, y + s, Colors.WHITE);
        context.batcher.outline(x - s, y - s, x + s, y + s, Colors.A100);
    }
}
