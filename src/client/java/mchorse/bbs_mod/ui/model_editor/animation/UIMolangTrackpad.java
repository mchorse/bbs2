package mchorse.bbs_mod.ui.model_editor.animation;

import mchorse.bbs_mod.data.types.DoubleType;
import mchorse.bbs_mod.data.types.StringType;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A single MoLang field: a {@link UITrackpad} that holds a whole MoLang
 * expression instead of a bare number. Typing edits the expression freely;
 * dragging (or the +/- buttons, arrows, scroll) scrubs the <em>trailing constant
 * that is added to or subtracted from</em> the expression — modifying it when the
 * expression already ends in {@code ... + N} / {@code ... - N}, or appending one
 * otherwise. A pure constant is just scrubbed directly.
 */
public class UIMolangTrackpad extends UITrackpad
{
    /** A plain signed number: the whole value is the constant. */
    private static final Pattern PURE_NUMBER = Pattern.compile("^[+-]?[0-9]*\\.?[0-9]+$");
    /** {@code <base> + N} / {@code <base> - N}: base ends in a non-operator, then a trailing signed constant. */
    private static final Pattern TRAILING = Pattern.compile("^(.*[^\\s+\\-*/(^%,])\\s*([+\\-])\\s*([0-9]*\\.?[0-9]+)$");

    private MolangExpression expression;
    private final Consumer<MolangExpression> exprCallback;

    /** Guards the numeric callback while we drive the value internally (display sync, expression re-parse). */
    private boolean ignoreCallback;

    /** Guards the commit while {@link #blur} drops focus so a pending edit is discarded, not written. */
    private boolean discardOnUnfocus;

    public UIMolangTrackpad(boolean degrees, Consumer<MolangExpression> callback)
    {
        super();

        this.exprCallback = callback;
        this.callback = this::onConstantChanged;
        this.forcedLabel(this::label);

        this.setDegrees(degrees);
        this.setExpression(KeyframeFactories.MOLANG.fromData(new DoubleType(0)));
    }

    /**
     * Switch the scrub presets between angle steps (for rotation channels) and
     * the default linear steps, so one field can serve either kind of value.
     */
    public void setDegrees(boolean degrees)
    {
        if (degrees)
        {
            this.degrees();
        }
        else
        {
            this.increment(1D).values(0.25D, 0.05D, 1D);
        }
    }

    public MolangExpression getExpression()
    {
        return this.expression;
    }

    /** Show the given expression without firing the callback (playhead display sync). */
    public void setExpression(MolangExpression expression)
    {
        this.expression = expression;

        this.ignoreCallback = true;
        this.setValue(extractConstant(this.text()));
        this.ignoreCallback = false;
    }

    private String text()
    {
        return this.expression == null ? "0" : this.expression.toString();
    }

    private String label()
    {
        if (this.expression == null)
        {
            return "0";
        }

        /* Show a clean number for a plain constant, the full source otherwise */
        return MolangExpression.isExpressionConstant(this.expression) ? format(this.expression.get()) : this.expression.toString();
    }

    /** The scrubbed value changed: fold it back into the expression's trailing constant. */
    private void onConstantChanged(double value)
    {
        if (this.ignoreCallback)
        {
            return;
        }

        this.expression = this.parse(applyConstant(this.text(), value));

        if (this.exprCallback != null)
        {
            this.exprCallback.accept(this.expression);
        }
    }

    private MolangExpression parse(String text)
    {
        try
        {
            return KeyframeFactories.MOLANG.fromData(new StringType(text));
        }
        catch (Exception e)
        {
            return this.expression;
        }
    }

    @Override
    public void focus(UIContext context)
    {
        super.focus(context);

        /* Edit the whole expression source, not the numeric value the trackpad shows */
        this.textbox.setText(this.text());
        this.textbox.moveCursorToEnd();
    }

    @Override
    public void unfocus(UIContext context)
    {
        String text = this.textbox.getText();

        /* The trackpad's own unfocus collapses the text through its math evaluator; keep that
         * from touching our expression, then re-parse the source ourselves. */
        this.ignoreCallback = true;
        super.unfocus(context);
        this.ignoreCallback = false;

        /* blur() drops focus to re-point the field at a different keyframe: discard the
         * pending text (the field is about to be re-displayed) instead of committing it */
        if (this.discardOnUnfocus)
        {
            return;
        }

        this.expression = this.parse(text);
        this.setExpression(this.expression);

        if (this.exprCallback != null)
        {
            this.exprCallback.accept(this.expression);
        }
    }

    /**
     * Drop keyboard focus <em>without</em> committing the pending text. Used when the
     * field is re-pointed at a different keyframe (or none), so a half-typed value can't
     * leak onto it — the field re-syncs to the new keyframe on the next {@link #setExpression}.
     */
    public void blur(UIContext context)
    {
        if (this.textbox.isFocused())
        {
            this.discardOnUnfocus = true;
            context.unfocus();
            this.discardOnUnfocus = false;
        }
    }

    /* Trailing-constant parsing */

    private static double extractConstant(String text)
    {
        text = text.trim();

        if (PURE_NUMBER.matcher(text).matches())
        {
            try
            {
                return Double.parseDouble(text);
            }
            catch (Exception e)
            {
                return 0;
            }
        }

        Matcher m = TRAILING.matcher(text);

        if (m.matches())
        {
            double n = Double.parseDouble(m.group(3));

            return m.group(2).equals("-") ? -n : n;
        }

        return 0;
    }

    private static String applyConstant(String text, double constant)
    {
        text = text.trim();

        if (text.isEmpty() || PURE_NUMBER.matcher(text).matches())
        {
            return format(constant);
        }

        Matcher m = TRAILING.matcher(text);
        String base = m.matches() ? m.group(1) : text;

        if (constant == 0)
        {
            /* Scrubbed back to zero: drop the trailing term instead of writing "+ 0" */
            return base;
        }

        return base + (constant < 0 ? " - " : " + ") + format(Math.abs(constant));
    }
}
