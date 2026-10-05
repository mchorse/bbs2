package mchorse.bbs_mod.ui.utils.keys;

import mchorse.bbs_mod.graphics.window.Input;

public enum KeyAction
{
    PRESSED, RELEASED, REPEAT;

    public static KeyAction get(int action)
    {
        if (action == Input.PRESS)
        {
            return PRESSED;
        }
        else if (action == Input.REPEAT)
        {
            return REPEAT;
        }

        return RELEASED;
    }
}