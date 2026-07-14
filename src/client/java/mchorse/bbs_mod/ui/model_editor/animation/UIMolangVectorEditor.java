package mchorse.bbs_mod.ui.model_editor.animation;

import mchorse.bbs_mod.cubic.data.animation.MolangVector;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.Consumer;

/**
 * Inline three-axis MoLang vector editor for the model animation editor's
 * sidebar: one {@link UIMolangTrackpad} per axis (x/y/z, colored R/G/B). It
 * shows the value of the keyframe currently selected in the dope sheet and, on
 * edit, pushes the whole vector back to the host so it can write it. Call
 * {@link #setDegrees(boolean)} to match the selected channel (rotation uses
 * angle scrub steps).
 */
public class UIMolangVectorEditor extends UIElement
{
    private final UIMolangTrackpad[] axes = new UIMolangTrackpad[3];

    private final Consumer<MolangVector> callback;

    public UIMolangVectorEditor(boolean degrees, Consumer<MolangVector> callback)
    {
        this.callback = callback;

        int[] colors = {Colors.RED, Colors.GREEN, Colors.BLUE};

        for (int i = 0; i < 3; i++)
        {
            UIMolangTrackpad axis = new UIMolangTrackpad(degrees, (expression) -> this.updateValue());

            axis.textbox.setColor(colors[i]);

            this.axes[i] = axis;
            this.add(axis);
        }

        this.column(UIConstants.MARGIN).vertical().stretch();
    }

    private void updateValue()
    {
        this.callback.accept(new MolangVector(this.axes[0].getExpression(), this.axes[1].getExpression(), this.axes[2].getExpression()));
    }

    /**
     * Drop focus from any axis field without committing its pending edit. Used
     * when the editor is re-pointed at a different keyframe (or none), so a
     * half-typed value can't freeze the display or leak onto the wrong keyframe.
     */
    public void blur(UIContext context)
    {
        for (UIMolangTrackpad axis : this.axes)
        {
            axis.blur(context);
        }
    }

    /** Match the scrub steps to the kind of channel (rotation = angle steps). */
    public void setDegrees(boolean degrees)
    {
        for (UIMolangTrackpad axis : this.axes)
        {
            axis.setDegrees(degrees);
        }
    }

    /**
     * Show the given vector's value (the selected keyframe's). Skips a field the
     * user is actively editing so re-sampling doesn't fight the edit.
     */
    public void display(MolangVector value)
    {
        for (int i = 0; i < 3; i++)
        {
            if (!this.axes[i].isDragging() && !this.axes[i].textbox.isFocused())
            {
                this.axes[i].setExpression(value.get(i));
            }
        }
    }

    @Override
    public void setEnabled(boolean enabled)
    {
        super.setEnabled(enabled);

        for (UIMolangTrackpad axis : this.axes)
        {
            axis.setEnabled(enabled);
        }
    }
}
