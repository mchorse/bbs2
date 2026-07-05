package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.data.types.DoubleType;
import mchorse.bbs_mod.data.types.StringType;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

/**
 * Value editor for Molang expression keyframes (cubic animation channels):
 * a trackpad for the common constant case, and a text field for full
 * expressions. Both go through the Molang data factory, so parsing uses the
 * same parser the animation runtime evaluates with.
 */
public class UIMolangKeyframeFactory extends UIKeyframeFactory<MolangExpression>
{
    private UITrackpad constant;
    private UITextbox expression;

    public UIMolangKeyframeFactory(Keyframe<MolangExpression> keyframe, UIKeyframes editor)
    {
        super(keyframe, editor);

        this.constant = new UITrackpad((v) ->
        {
            MolangExpression value = KeyframeFactories.MOLANG.fromData(new DoubleType(v));

            this.expression.setText(value.toString());
            this.setValue(value);
        });
        this.expression = new UITextbox(10000, (text) ->
        {
            MolangExpression value = KeyframeFactories.MOLANG.fromData(new StringType(text));

            if (MolangExpression.isExpressionConstant(value))
            {
                this.constant.setValue(value.get());
            }

            this.setValue(value);
        });

        MolangExpression value = keyframe.getValue();

        if (value != null)
        {
            if (MolangExpression.isExpressionConstant(value))
            {
                this.constant.setValue(value.get());
            }

            this.expression.setText(value.toString());
        }

        this.scroll.add(UI.label(UIKeys.KEYFRAMES_MOLANG_CONSTANT), this.constant);
        this.scroll.add(UI.label(UIKeys.KEYFRAMES_MOLANG_EXPRESSION), this.expression);
    }
}