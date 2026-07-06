package mchorse.bbs_mod.ui.framework.elements.input.gizmo.data;

import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import org.lwjgl.glfw.GLFW;

/**
 * Blender-style numeric buffer for a live gizmo operation: the typed digits, a sign toggle and an
 * optional {@code /} divisor. It owns only the text state — the host ({@link UIPropTransform}) reads
 * {@link #getValue()} back and decides how to apply it. Extracted out of the gizmo so the parsing and
 * editing stay self-contained.
 */
public class GizmoNumericInput
{
    /** Outcome of feeding one key to the buffer, telling the host how to react. */
    public enum Result
    {
        /** Not a numeric key — the host should let it fall through (e.g. to the axis keybinds). */
        IGNORED,
        /** Consumed, but the buffer didn't change (a duplicate decimal point) — no re-apply needed. */
        UNCHANGED,
        /** Buffer changed — the host should re-apply the typed value to its transform. */
        EDITED,
        /** Backspace erased the whole buffer — the host should cancel numeric mode. */
        CLEARED
    }

    private final StringBuilder input = new StringBuilder();
    private final StringBuilder divisor = new StringBuilder();
    private boolean negative;
    private boolean dividing;
    private boolean active;

    /** Whether anything has been typed; while active the cursor drives nothing. */
    public boolean isActive()
    {
        return this.active;
    }

    /**
     * Feed one key into the buffer: digits and the decimal point extend it, {@code -} flips the sign,
     * {@code /} opens or closes a divisor, and backspace trims it (reporting {@link Result#CLEARED}
     * once everything is erased). The returned {@link Result} tells the host whether the key was
     * consumed and whether the typed value must be re-applied.
     */
    public Result handleKey(int key)
    {
        int digit = digit(key);

        if (digit >= 0)
        {
            this.buffer().append((char) ('0' + digit));
            this.active = true;

            return Result.EDITED;
        }

        if (key == GLFW.GLFW_KEY_PERIOD || key == GLFW.GLFW_KEY_KP_DECIMAL)
        {
            StringBuilder buffer = this.buffer();

            if (buffer.indexOf(".") < 0)
            {
                if (buffer.length() == 0)
                {
                    buffer.append('0');
                }

                buffer.append('.');
                this.active = true;

                return Result.EDITED;
            }

            return Result.UNCHANGED;
        }

        if (key == GLFW.GLFW_KEY_MINUS || key == GLFW.GLFW_KEY_KP_SUBTRACT)
        {
            this.negative = !this.negative;
            this.active = true;

            return Result.EDITED;
        }

        if (key == GLFW.GLFW_KEY_SLASH || key == GLFW.GLFW_KEY_KP_DIVIDE)
        {
            /* First '/' opens a divisor that subsequent typing feeds; a second
             * '/' drops it and returns to editing the dividend as usual. */
            if (this.dividing)
            {
                this.divisor.setLength(0);
                this.dividing = false;
            }
            else
            {
                this.dividing = true;
            }

            this.active = true;

            return Result.EDITED;
        }

        if (key == GLFW.GLFW_KEY_BACKSPACE)
        {
            if (!this.active)
            {
                return Result.IGNORED;
            }

            if (this.dividing)
            {
                /* Editing the divisor: trim it, and once it is empty drop the
                 * '/' so editing falls back to the dividend. */
                if (this.divisor.length() > 0)
                {
                    this.divisor.deleteCharAt(this.divisor.length() - 1);
                }
                else
                {
                    this.dividing = false;
                }

                return Result.EDITED;
            }

            if (this.input.length() > 0)
            {
                this.input.deleteCharAt(this.input.length() - 1);
            }
            else
            {
                this.negative = false;
            }

            if (this.input.length() == 0 && !this.negative)
            {
                return Result.CLEARED;
            }

            return Result.EDITED;
        }

        return Result.IGNORED;
    }

    /**
     * The typed value: the signed dividend, divided by the divisor when one is open. A zero or empty
     * divisor leaves the dividend untouched, so the value stays sensible until a non-zero one is typed.
     */
    public double getValue()
    {
        double value = parse(this.input);

        if (this.negative)
        {
            value = -value;
        }

        if (this.dividing)
        {
            double d = parse(this.divisor);

            if (d != 0D)
            {
                value /= d;
            }
        }

        return value;
    }

    /** The buffer echoed to the user: the signed dividend, plus {@code " / divisor"} while dividing. */
    public String getDisplay()
    {
        String display = (this.negative ? "-" : "") + (this.input.length() > 0 ? this.input.toString() : "0");

        if (this.dividing)
        {
            display += " / " + this.divisor;
        }

        return display;
    }

    public void clear()
    {
        this.input.setLength(0);
        this.divisor.setLength(0);
        this.negative = false;
        this.dividing = false;
        this.active = false;
    }

    /** The buffer keystrokes currently feed: the divisor while dividing, else the dividend. */
    private StringBuilder buffer()
    {
        return this.dividing ? this.divisor : this.input;
    }

    private static int digit(int key)
    {
        if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9)
        {
            return key - GLFW.GLFW_KEY_0;
        }

        if (key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_9)
        {
            return key - GLFW.GLFW_KEY_KP_0;
        }

        return -1;
    }

    private static double parse(CharSequence buffer)
    {
        if (buffer.length() == 0)
        {
            return 0D;
        }

        try
        {
            return Double.parseDouble(buffer.toString());
        }
        catch (NumberFormatException e)
        {
            return 0D;
        }
    }
}
