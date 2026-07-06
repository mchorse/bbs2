package mchorse.bbs_mod.ui.framework.elements.input.gizmo.data;

import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.elements.input.gizmo.UIGizmoTransformEditor;

/**
 * Fine-drag (Shift) precision: a virtual cursor that lags the real one, advancing at
 * {@link #FACTOR} speed while Shift is held, so every ray gesture slows uniformly without
 * per-mode code. The lag is the accumulated offset between the two. A single instance lives
 * on {@link UIGizmoTransformEditor}; ray gestures read {@link #x}/{@link #y} so they all slow
 * together. Extracted out of the gizmo so the precision state stays self-contained.
 */
public class FineCursor
{
    /** Cursor-speed multiplier for a ray gesture while Shift is held (precision drag). */
    public static final float FACTOR = 0.1F;

    private float offsetX;
    private float offsetY;
    private int lastX;
    private int lastY;
    private boolean hasLast;

    /**
     * Maintain the virtual cursor for the current frame. While Shift is held it advances at
     * {@link #FACTOR} of the real cursor — the rest of the motion piles into the lag offset;
     * released, it tracks the cursor 1:1 again with no jump.
     */
    public void update(int mouseX, int mouseY)
    {
        if (!this.hasLast)
        {
            this.reset(mouseX, mouseY);

            return;
        }

        if (Window.isShiftPressed())
        {
            float keep = 1F - FACTOR;

            this.offsetX += (mouseX - this.lastX) * keep;
            this.offsetY += (mouseY - this.lastY) * keep;
        }

        this.lastX = mouseX;
        this.lastY = mouseY;
    }

    /** Re-anchor at the given cursor so the resumed drag inherits no stale lag. */
    public void reset(int mouseX, int mouseY)
    {
        this.offsetX = 0F;
        this.offsetY = 0F;
        this.lastX = mouseX;
        this.lastY = mouseY;
        this.hasLast = true;
    }

    /** Drop the anchor so the next {@link #update} re-initialises from the live cursor. */
    public void invalidate()
    {
        this.hasLast = false;
    }

    public int x(int mouseX)
    {
        return Math.round(mouseX - this.offsetX);
    }

    public int y(int mouseY)
    {
        return Math.round(mouseY - this.offsetY);
    }
}
