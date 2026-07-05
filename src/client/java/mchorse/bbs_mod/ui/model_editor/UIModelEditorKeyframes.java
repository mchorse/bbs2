package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.ui.film.UIClips;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

import java.util.function.Consumer;

/**
 * The model editor's dope sheet: a plain keyframes editor plus the
 * animation playhead — drawn as the film-style cursor and scrubbed by
 * clicking/dragging the ruler strip at the top.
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
        boolean insideRuler = this.graphArea.isInside(context) && context.mouseY <= this.area.y + RULER_HEIGHT;

        if (context.mouseButton == 0 && insideRuler && this.animationEditor.getSelectedAnimation() != null)
        {
            this.scrubbing = true;
            this.scrub(context);

            return true;
        }

        return super.subMouseClicked(context);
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