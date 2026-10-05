package mchorse.bbs_mod.graphics.window;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;

import java.util.Arrays;

public class Input
{
    public static final int RELEASE = 0;
    public static final int PRESS = 1;
    public static final int REPEAT = 2;
    public static final int KEY_UNKNOWN = -1;
    public static final int KEY_SPACE = 32;
    public static final int KEY_APOSTROPHE = 39;
    public static final int KEY_COMMA = 44;
    public static final int KEY_MINUS = 45;
    public static final int KEY_PERIOD = 46;
    public static final int KEY_SLASH = 47;
    public static final int KEY_0 = 48;
    public static final int KEY_1 = 49;
    public static final int KEY_2 = 50;
    public static final int KEY_3 = 51;
    public static final int KEY_4 = 52;
    public static final int KEY_5 = 53;
    public static final int KEY_6 = 54;
    public static final int KEY_7 = 55;
    public static final int KEY_8 = 56;
    public static final int KEY_9 = 57;
    public static final int KEY_SEMICOLON = 59;
    public static final int KEY_EQUAL = 61;
    public static final int KEY_A = 65;
    public static final int KEY_B = 66;
    public static final int KEY_C = 67;
    public static final int KEY_D = 68;
    public static final int KEY_E = 69;
    public static final int KEY_F = 70;
    public static final int KEY_G = 71;
    public static final int KEY_H = 72;
    public static final int KEY_I = 73;
    public static final int KEY_J = 74;
    public static final int KEY_K = 75;
    public static final int KEY_L = 76;
    public static final int KEY_M = 77;
    public static final int KEY_N = 78;
    public static final int KEY_O = 79;
    public static final int KEY_P = 80;
    public static final int KEY_Q = 81;
    public static final int KEY_R = 82;
    public static final int KEY_S = 83;
    public static final int KEY_T = 84;
    public static final int KEY_U = 85;
    public static final int KEY_V = 86;
    public static final int KEY_W = 87;
    public static final int KEY_X = 88;
    public static final int KEY_Y = 89;
    public static final int KEY_Z = 90;
    public static final int KEY_LEFT_BRACKET = 91;
    public static final int KEY_BACKSLASH = 92;
    public static final int KEY_RIGHT_BRACKET = 93;
    public static final int KEY_GRAVE_ACCENT = 96;
    public static final int KEY_WORLD_1 = 161;
    public static final int KEY_WORLD_2 = 162;
    public static final int KEY_ESCAPE = 256;
    public static final int KEY_ENTER = 257;
    public static final int KEY_TAB = 258;
    public static final int KEY_BACKSPACE = 259;
    public static final int KEY_INSERT = 260;
    public static final int KEY_DELETE = 261;
    public static final int KEY_RIGHT = 262;
    public static final int KEY_LEFT = 263;
    public static final int KEY_DOWN = 264;
    public static final int KEY_UP = 265;
    public static final int KEY_PAGE_UP = 266;
    public static final int KEY_PAGE_DOWN = 267;
    public static final int KEY_HOME = 268;
    public static final int KEY_END = 269;
    public static final int KEY_CAPS_LOCK = 280;
    public static final int KEY_SCROLL_LOCK = 281;
    public static final int KEY_NUM_LOCK = 282;
    public static final int KEY_PRINT_SCREEN = 283;
    public static final int KEY_PAUSE = 284;
    public static final int KEY_F1 = 290;
    public static final int KEY_F2 = 291;
    public static final int KEY_F3 = 292;
    public static final int KEY_F4 = 293;
    public static final int KEY_F5 = 294;
    public static final int KEY_F6 = 295;
    public static final int KEY_F7 = 296;
    public static final int KEY_F8 = 297;
    public static final int KEY_F9 = 298;
    public static final int KEY_F10 = 299;
    public static final int KEY_F11 = 300;
    public static final int KEY_F12 = 301;
    public static final int KEY_F13 = 302;
    public static final int KEY_F14 = 303;
    public static final int KEY_F15 = 304;
    public static final int KEY_F16 = 305;
    public static final int KEY_F17 = 306;
    public static final int KEY_F18 = 307;
    public static final int KEY_F19 = 308;
    public static final int KEY_F20 = 309;
    public static final int KEY_F21 = 310;
    public static final int KEY_F22 = 311;
    public static final int KEY_F23 = 312;
    public static final int KEY_F24 = 313;
    public static final int KEY_F25 = 314;
    public static final int KEY_KP_0 = 320;
    public static final int KEY_KP_1 = 321;
    public static final int KEY_KP_2 = 322;
    public static final int KEY_KP_3 = 323;
    public static final int KEY_KP_4 = 324;
    public static final int KEY_KP_5 = 325;
    public static final int KEY_KP_6 = 326;
    public static final int KEY_KP_7 = 327;
    public static final int KEY_KP_8 = 328;
    public static final int KEY_KP_9 = 329;
    public static final int KEY_KP_DECIMAL = 330;
    public static final int KEY_KP_DIVIDE = 331;
    public static final int KEY_KP_MULTIPLY = 332;
    public static final int KEY_KP_SUBTRACT = 333;
    public static final int KEY_KP_ADD = 334;
    public static final int KEY_KP_ENTER = 335;
    public static final int KEY_KP_EQUAL = 336;
    public static final int KEY_LEFT_SHIFT = 340;
    public static final int KEY_LEFT_CONTROL = 341;
    public static final int KEY_LEFT_ALT = 342;
    public static final int KEY_LEFT_SUPER = 343;
    public static final int KEY_RIGHT_SHIFT = 344;
    public static final int KEY_RIGHT_CONTROL = 345;
    public static final int KEY_RIGHT_ALT = 346;
    public static final int KEY_RIGHT_SUPER = 347;
    public static final int KEY_MENU = 348;
    public static final int KEY_LAST = 348;
    public static final int MOD_SHIFT = 1;
    public static final int MOD_CONTROL = 2;
    public static final int MOD_ALT = 4;
    public static final int MOD_SUPER = 8;
    public static final int MOD_CAPS_LOCK = 16;
    public static final int MOD_NUM_LOCK = 32;
    public static final int MOUSE_BUTTON_1 = 0;
    public static final int MOUSE_BUTTON_2 = 1;
    public static final int MOUSE_BUTTON_3 = 2;
    public static final int MOUSE_BUTTON_4 = 3;
    public static final int MOUSE_BUTTON_5 = 4;
    public static final int MOUSE_BUTTON_6 = 5;
    public static final int MOUSE_BUTTON_7 = 6;
    public static final int MOUSE_BUTTON_8 = 7;
    public static final int MOUSE_BUTTON_LAST = 7;
    public static final int MOUSE_BUTTON_LEFT = 0;
    public static final int MOUSE_BUTTON_RIGHT = 1;
    public static final int MOUSE_BUTTON_MIDDLE = 2;
    public static final int ARROW_CURSOR = 221185;
    public static final int IBEAM_CURSOR = 221186;
    public static final int CROSSHAIR_CURSOR = 221187;
    public static final int HRESIZE_CURSOR = 221189;
    public static final int VRESIZE_CURSOR = 221190;
    public static final int HAND_CURSOR = 221188;

    private static final int[] NATIVE_KEYS = createNativeKeys();

    private static int[] createNativeKeys()
    {
        int[] keys = new int[KEY_LAST + 1];

        Arrays.fill(keys, Keyboard.KEY_NONE);

        for (char letter = 'A'; letter <= 'Z'; letter++)
        {
            keys[letter] = Keyboard.getKeyIndex(String.valueOf(letter));
        }

        for (char digit = '0'; digit <= '9'; digit++)
        {
            keys[digit] = Keyboard.getKeyIndex(String.valueOf(digit));
        }

        for (int i = 1; i <= 19; i++)
        {
            keys[KEY_F1 + i - 1] = Keyboard.getKeyIndex("F" + i);
        }

        for (int i = 0; i <= 9; i++)
        {
            keys[KEY_KP_0 + i] = Keyboard.getKeyIndex("NUMPAD" + i);
        }

        keys[KEY_SPACE] = Keyboard.KEY_SPACE;
        keys[KEY_APOSTROPHE] = Keyboard.KEY_APOSTROPHE;
        keys[KEY_COMMA] = Keyboard.KEY_COMMA;
        keys[KEY_MINUS] = Keyboard.KEY_MINUS;
        keys[KEY_PERIOD] = Keyboard.KEY_PERIOD;
        keys[KEY_SLASH] = Keyboard.KEY_SLASH;
        keys[KEY_SEMICOLON] = Keyboard.KEY_SEMICOLON;
        keys[KEY_EQUAL] = Keyboard.KEY_EQUALS;
        keys[KEY_LEFT_BRACKET] = Keyboard.KEY_LBRACKET;
        keys[KEY_BACKSLASH] = Keyboard.KEY_BACKSLASH;
        keys[KEY_RIGHT_BRACKET] = Keyboard.KEY_RBRACKET;
        keys[KEY_GRAVE_ACCENT] = Keyboard.KEY_GRAVE;
        keys[KEY_ESCAPE] = Keyboard.KEY_ESCAPE;
        keys[KEY_ENTER] = Keyboard.KEY_RETURN;
        keys[KEY_TAB] = Keyboard.KEY_TAB;
        keys[KEY_BACKSPACE] = Keyboard.KEY_BACK;
        keys[KEY_INSERT] = Keyboard.KEY_INSERT;
        keys[KEY_DELETE] = Keyboard.KEY_DELETE;
        keys[KEY_RIGHT] = Keyboard.KEY_RIGHT;
        keys[KEY_LEFT] = Keyboard.KEY_LEFT;
        keys[KEY_DOWN] = Keyboard.KEY_DOWN;
        keys[KEY_UP] = Keyboard.KEY_UP;
        keys[KEY_PAGE_UP] = Keyboard.KEY_PRIOR;
        keys[KEY_PAGE_DOWN] = Keyboard.KEY_NEXT;
        keys[KEY_HOME] = Keyboard.KEY_HOME;
        keys[KEY_END] = Keyboard.KEY_END;
        keys[KEY_CAPS_LOCK] = Keyboard.KEY_CAPITAL;
        keys[KEY_SCROLL_LOCK] = Keyboard.KEY_SCROLL;
        keys[KEY_NUM_LOCK] = Keyboard.KEY_NUMLOCK;
        keys[KEY_PRINT_SCREEN] = Keyboard.KEY_SYSRQ;
        keys[KEY_PAUSE] = Keyboard.KEY_PAUSE;
        keys[KEY_KP_DECIMAL] = Keyboard.KEY_DECIMAL;
        keys[KEY_KP_DIVIDE] = Keyboard.KEY_DIVIDE;
        keys[KEY_KP_MULTIPLY] = Keyboard.KEY_MULTIPLY;
        keys[KEY_KP_SUBTRACT] = Keyboard.KEY_SUBTRACT;
        keys[KEY_KP_ADD] = Keyboard.KEY_ADD;
        keys[KEY_KP_ENTER] = Keyboard.KEY_NUMPADENTER;
        keys[KEY_KP_EQUAL] = Keyboard.KEY_NUMPADEQUALS;
        keys[KEY_LEFT_SHIFT] = Keyboard.KEY_LSHIFT;
        keys[KEY_LEFT_CONTROL] = Keyboard.KEY_LCONTROL;
        keys[KEY_LEFT_ALT] = Keyboard.KEY_LMENU;
        keys[KEY_LEFT_SUPER] = Keyboard.KEY_LMETA;
        keys[KEY_RIGHT_SHIFT] = Keyboard.KEY_RSHIFT;
        keys[KEY_RIGHT_CONTROL] = Keyboard.KEY_RCONTROL;
        keys[KEY_RIGHT_ALT] = Keyboard.KEY_RMENU;
        keys[KEY_RIGHT_SUPER] = Keyboard.KEY_RMETA;
        keys[KEY_MENU] = Keyboard.KEY_APPS;

        return keys;
    }

    public static int toNativeKey(int key)
    {
        return key >= 0 && key < NATIVE_KEYS.length ? NATIVE_KEYS[key] : Keyboard.KEY_NONE;
    }

    public static int fromNativeKey(int key)
    {
        if (key != Keyboard.KEY_NONE)
        {
            for (int i = 0; i < NATIVE_KEYS.length; i++)
            {
                if (NATIVE_KEYS[i] == key)
                {
                    return i;
                }
            }
        }

        return KEY_UNKNOWN;
    }

    public static boolean isKeyPressed(int key)
    {
        int nativeKey = toNativeKey(key);

        return nativeKey != Keyboard.KEY_NONE && Keyboard.isCreated() && Keyboard.isKeyDown(nativeKey);
    }

    public static String getKeyName(int key)
    {
        int nativeKey = toNativeKey(key);

        return nativeKey == Keyboard.KEY_NONE ? null : Keyboard.getKeyName(nativeKey);
    }

    public static int getModifiers()
    {
        int modifiers = 0;

        if (isKeyPressed(KEY_LEFT_SHIFT) || isKeyPressed(KEY_RIGHT_SHIFT)) modifiers |= MOD_SHIFT;
        if (isKeyPressed(KEY_LEFT_CONTROL) || isKeyPressed(KEY_RIGHT_CONTROL)) modifiers |= MOD_CONTROL;
        if (isKeyPressed(KEY_LEFT_ALT) || isKeyPressed(KEY_RIGHT_ALT)) modifiers |= MOD_ALT;
        if (isKeyPressed(KEY_LEFT_SUPER) || isKeyPressed(KEY_RIGHT_SUPER)) modifiers |= MOD_SUPER;

        return modifiers;
    }

    public static void getCursorPos(double[] x, double[] y)
    {
        x[0] = Mouse.getX();
        y[0] = Display.getHeight() - Mouse.getY() - 1;
    }
}
