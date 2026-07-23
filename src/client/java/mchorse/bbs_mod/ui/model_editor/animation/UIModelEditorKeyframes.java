package mchorse.bbs_mod.ui.model_editor.animation;

import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.film.UIClips;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

import java.util.function.Consumer;

/**
 * The model editor's dope sheet: a plain keyframes editor plus the
 * animation playhead — drawn as the film-style cursor. The playhead is
 * scrubbed by clicking/dragging the ruler strip at the top, or by dragging
 * empty timeline space; a plain click on empty space leaves the selection
 * alone, exactly like the base editor (deselecting is Ctrl+D).
 */
public class UIModelEditorKeyframes extends UIKeyframes
{
    /** Height of the scrub strip at the top of the graph area. */
    private static final int RULER_HEIGHT = 18;

    /** How far the mouse must travel before an empty-body press becomes a scrub. */
    private static final int DRAG_THRESHOLD = 3;

    private final UIModelAnimationEditor animationEditor;

    private boolean scrubbing;
    private boolean pendingScrub;
    private int pressX;

    public UIModelEditorKeyframes(UIModelAnimationEditor animationEditor, Consumer<Keyframe> callback)
    {
        super(callback);

        this.animationEditor = animationEditor;
    }

    @Override
    public void triggerChange()
    {
        super.triggerChange();

        this.animationEditor.keyframesChanged();
    }

    /**
     * Where a click adds a keyframe. The base uses the tick under the mouse,
     * but clicking a track title (in the label column) should drop the keyframe
     * at the playhead — the timeline cursor — not at whatever the label column's
     * x maps to.
     */
    @Override
    public float getTick()
    {
        return this.animationEditor.getTick();
    }

    @Override
    public void pickKeyframe(Keyframe keyframe)
    {
        super.pickKeyframe(keyframe);

        /* every dope sheet selection funnels through here (the graph delegates
         * its own pickKeyframe to this) — mirror it into the sidebar's value
         * fields */
        this.animationEditor.keyframeSelected();
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        /* The timeline holds no focusable fields of its own, yet it consumes the
         * click before the sidebar scroll view is ever visited — so the sidebar's
         * own click-outside blur never runs and its fields (value editor, duration,
         * ...) stay focused. Blur here, up front, before any selection change, so a
         * focused field commits to what it currently represents instead of sticking. */
        if (context.isFocused())
        {
            context.unfocus();
        }

        if (context.mouseButton == 0 && this.animationEditor.getSelectedAnimation() != null && this.canScrub(context))
        {
            if (context.mouseY <= this.area.y + RULER_HEIGHT)
            {
                /* the ruler is a pure scrub strip: a click moves the playhead */
                this.scrubbing = true;
                this.scrub(context);
            }
            else
            {
                /* empty timeline body: the selection stays (deselecting is
                 * Ctrl+D, like the base editor) — the press only arms a scrub
                 * that starts once the mouse actually drags */
                this.pendingScrub = true;
                this.pressX = context.mouseX;
            }

            return true;
        }

        return super.subMouseClicked(context);
    }

    /**
     * Whether a left click here is the model editor's own gesture rather than
     * the base editor's. That's the ruler strip at the top, plus any empty
     * timeline space — a click with no keyframe under the cursor and no
     * selection/edit modifier held. Keyframe dragging, marquee selection
     * (shift) and the ctrl/alt column ops keep precedence.
     */
    private boolean canScrub(UIContext context)
    {
        if (!this.graphArea.isInside(context))
        {
            return false;
        }

        if (context.mouseY <= this.area.y + RULER_HEIGHT)
        {
            return true;
        }

        boolean modifier = Window.isCtrlPressed() || Window.isAltPressed() || Window.isShiftPressed();

        return !modifier && this.getGraph().findKeyframe(context.mouseX, context.mouseY) == null;
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        this.scrubbing = false;
        this.pendingScrub = false;

        return super.subMouseReleased(context);
    }

    @Override
    protected boolean canShowKeyframeTooltip(UIContext context)
    {
        /* No value previews while (or right before) the playhead is being scrubbed */
        return !this.scrubbing && !this.pendingScrub;
    }

    private void scrub(UIContext context)
    {
        this.animationEditor.setTick(Math.round(this.fromGraphX(context.mouseX)));
    }

    @Override
    protected void renderOverlay(UIContext context)
    {
        Animation animation = this.animationEditor.getSelectedAnimation();

        if (animation != null)
        {
            /* an armed empty-body press becomes a scrub only once it drags, so
             * a plain click just deselects */
            if (this.pendingScrub && Math.abs(context.mouseX - this.pressX) > DRAG_THRESHOLD)
            {
                this.scrubbing = true;
                this.pendingScrub = false;
            }

            if (this.scrubbing)
            {
                this.scrub(context);
            }

            int tick = (int) this.animationEditor.getTick();
            int cx = this.toGraphX(tick);
            String label = tick + "/" + this.getDuration();

            context.batcher.clip(this.graphArea, context);
            UIClips.renderCursor(context, label, this.area, cx - 1);
            context.batcher.unclip(context);
        }

        super.renderOverlay(context);
    }
}