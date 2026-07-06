package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.cubic.data.animation.MolangVector;
import mchorse.bbs_mod.data.types.DoubleType;
import mchorse.bbs_mod.data.types.StringType;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

/**
 * Value editor for a cubic animation vector keyframe (translate, scale or
 * rotate). Each of the three axes gets a trackpad for the common constant
 * case and a text field for full Molang expressions, mirroring the scalar
 * {@link UIMolangKeyframeFactory}. Both go through the Molang data factory so
 * parsing uses the same parser the animation runtime evaluates with.
 */
public class UIMolangVectorKeyframeFactory extends UIKeyframeFactory<MolangVector>
{
    private final UITrackpad[] constants = new UITrackpad[3];
    private final UITextbox[] expressions = new UITextbox[3];

    /** The current expression per axis; the trackpads and text fields edit it. */
    private final MolangExpression[] current = new MolangExpression[3];

    public UIMolangVectorKeyframeFactory(Keyframe<MolangVector> keyframe, UIKeyframes editor)
    {
        super(keyframe, editor);

        MolangVector value = keyframe.getValue();
        String group = this.getTransformGroup(editor.getGraph().getSheet(keyframe));
        int[] colors = {Colors.RED, Colors.GREEN, Colors.BLUE};
        IKey[] axes = {UIKeys.GENERAL_X, UIKeys.GENERAL_Y, UIKeys.GENERAL_Z};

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

            if (group.equals("rotate"))
            {
                constant.degrees();
            }

            MolangExpression component = value == null ? null : value.get(axis);

            if (component != null)
            {
                if (MolangExpression.isExpressionConstant(component))
                {
                    constant.setValue(component.get());
                }

                expression.setText(component.toString());
                this.current[axis] = component;
            }

            this.constants[i] = constant;
            this.expressions[i] = expression;

            this.scroll.add(UI.label(axes[i]), constant, expression);
        }
    }

    private void updateValue()
    {
        this.setValue(new MolangVector(this.current[0], this.current[1], this.current[2]));
    }

    @Override
    public void update()
    {
        super.update();

        MolangVector value = this.keyframe.getValue();

        for (int i = 0; i < 3; i++)
        {
            MolangExpression component = value.get(i);

            this.current[i] = component;

            if (MolangExpression.isExpressionConstant(component))
            {
                this.constants[i].setValue(component.get());
            }

            this.expressions[i].setText(component.toString());
        }
    }

    /**
     * The transform this keyframe belongs to (translate/scale/rotate),
     * derived from the sheet id ({@code <bone>/<transform>}), or empty.
     */
    private String getTransformGroup(UIKeyframeSheet sheet)
    {
        if (sheet == null || sheet.id == null)
        {
            return "";
        }

        int index = sheet.id.lastIndexOf("/");
        String group = index == -1 ? sheet.id : sheet.id.substring(index + 1);

        return group.equals("translate") || group.equals("scale") || group.equals("rotate") ? group : "";
    }
}
