package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.cubic.data.animation.MolangVector;
import mchorse.bbs_mod.data.types.DoubleType;
import mchorse.bbs_mod.data.types.StringType;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import java.util.function.Consumer;

/**
 * Inline three-axis MoLang vector editor for the model animation editor's
 * sidebar. Each axis gets a trackpad for the common constant case and a text
 * field for full MoLang expressions, mirroring the old
 * {@code UIMolangVectorKeyframeFactory}. Both go through the MoLang data factory
 * so parsing uses the same parser the animation runtime evaluates with.
 *
 * Unlike the old value panel this doesn't own a keyframe: {@link #display} shows
 * the value sampled at the playhead, and editing a field fires the callback with
 * the whole vector so the host can key it at the playhead.
 */
public class UIMolangVectorEditor extends UIElement
{
    private final UITrackpad[] constants = new UITrackpad[3];
    private final UITextbox[] expressions = new UITextbox[3];

    /** The current expression per axis; edits build the vector from these. */
    private final MolangExpression[] current = new MolangExpression[3];

    private final Consumer<MolangVector> callback;

    public UIMolangVectorEditor(boolean degrees, Consumer<MolangVector> callback)
    {
        this.callback = callback;

        int[] colors = {Colors.RED, Colors.GREEN, Colors.BLUE};

        for (int i = 0; i < 3; i++)
        {
            final int axis = i;

            UITrackpad constant = new UITrackpad((v) ->
            {
                MolangExpression expression = KeyframeFactories.MOLANG.fromData(new DoubleType(v));

                this.expressions[axis].setText(expression.toString());
                this.current[axis] = expression;
                this.updateValue();
            });
            constant.textbox.setColor(colors[i]);

            if (degrees)
            {
                constant.degrees();
            }

            UITextbox expression = new UITextbox(10000, (text) ->
            {
                MolangExpression parsed = KeyframeFactories.MOLANG.fromData(new StringType(text));

                if (MolangExpression.isExpressionConstant(parsed))
                {
                    this.constants[axis].setValue(parsed.get());
                }

                this.current[axis] = parsed;
                this.updateValue();
            });

            this.constants[i] = constant;
            this.expressions[i] = expression;

            this.add(constant, expression);
        }

        this.column(UIConstants.MARGIN).vertical().stretch();
    }

    private void updateValue()
    {
        this.callback.accept(new MolangVector(this.current[0], this.current[1], this.current[2]));
    }

    /**
     * Show the given vector's value (from the keyframe at the playhead, or a
     * constant vector sampled between keyframes). Doesn't fire the callback.
     */
    public void display(MolangVector value)
    {
        for (int i = 0; i < 3; i++)
        {
            MolangExpression component = value.get(i);

            this.current[i] = component;

            /* Don't yank a field the user is actively editing (an edit re-samples
             * the pose, which would otherwise reset the very field being typed in). */
            if (!this.constants[i].isDragging() && !this.constants[i].textbox.isFocused() && MolangExpression.isExpressionConstant(component))
            {
                this.constants[i].setValue(component.get());
            }

            if (!this.expressions[i].textbox.isFocused())
            {
                this.expressions[i].setText(component.toString());
            }
        }
    }

    @Override
    public void setEnabled(boolean enabled)
    {
        super.setEnabled(enabled);

        for (int i = 0; i < 3; i++)
        {
            this.constants[i].setEnabled(enabled);
            this.expressions[i].setEnabled(enabled);
        }
    }
}
