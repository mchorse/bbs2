package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.film.UIClips;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

import java.util.function.Consumer;

/**
 * The model editor's dope sheet: a plain keyframes editor plus the
 * animation playhead — drawn as the film-style cursor and scrubbed by
 * clicking/dragging the ruler strip at the top or any empty timeline space
 * (see {@link #canScrub}).
 */
public class UIModelEditorKeyframes extends UIKeyframes
{
    /** Height of the scrub strip at the top of the graph area. */
    private static final int RULER_HEIGHT = 18;

    private final UIModelAnimationEditor animationEditor;

    private boolean scrubbing;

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

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton == 0 && this.animationEditor.getSelectedAnimation() != null && this.canScrub(context))
        {
            this.scrubbing = true;
            this.scrub(context);

            return true;
        }

        return super.subMouseClicked(context);
    }

    /**
     * Whether a left click here should scrub the playhead. That's the ruler
     * strip at the top, plus any empty timeline space — a click with no
     * keyframe under the cursor and no selection/edit modifier held, which
     * the base editor would otherwise ignore. Keyframe dragging, marquee
     * selection (shift) and the ctrl/alt column ops keep precedence.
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

        return super.subMouseReleased(context);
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