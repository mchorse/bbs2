package mchorse.bbs_mod.ui.utils.keys;

import mchorse.bbs_mod.graphics.window.BBSInput;

public enum KeyAction
{
    PRESSED, RELEASED, REPEAT;

    public static KeyAction get(int action)
    {
        if (action == BBSInput.PRESS)
        {
            return PRESSED;
        }
        else if (action == BBSInput.REPEAT)
        {
            return REPEAT;
        }

        return RELEASED;
    }
}