package mchorse.bbs_mod.graphics.window;

import java.util.Arrays;
import org.lwjgl.sdl.SDLKeyboard;

/**
 * Stable BBS shortcut codes. These values are stored in settings and films.
 * Convert SDL scancodes and buttons only at the Minecraft input boundary.
 */
public final class BBSInput
{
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
    public static final int PRESS = 1;
    public static final int RELEASE = 0;
    public static final int REPEAT = 2;
    public static final int MOUSE_BUTTON_LEFT = 0;
    public static final int MOUSE_BUTTON_RIGHT = 1;
    public static final int MOUSE_BUTTON_MIDDLE = 2;
    public static final int MOUSE_BUTTON_4 = 3;
    public static final int MOUSE_BUTTON_5 = 4;
    public static final int MOUSE_BUTTON_LAST = 7;
    public static final int ARROW_CURSOR = 221185;
    public static final int IBEAM_CURSOR = 221186;
    public static final int CROSSHAIR_CURSOR = 221187;
    public static final int HAND_CURSOR = 221188;
    public static final int HRESIZE_CURSOR = 221189;
    public static final int VRESIZE_CURSOR = 221190;
    private static final int[] NATIVE_KEYS = createNativeKeys();
    private static final int[] LEGACY_KEYS = createLegacyKeys();

    private static int[] createNativeKeys()
    {
        int[] keys = new int[KEY_LAST + 1];

        keys[KEY_SPACE] = 44;
        keys[KEY_APOSTROPHE] = 52;
        keys[KEY_COMMA] = 54;
        keys[KEY_MINUS] = 45;
        keys[KEY_PERIOD] = 55;
        keys[KEY_SLASH] = 56;
        keys[KEY_0] = 39;
        keys[KEY_1] = 30;
        keys[KEY_2] = 31;
        keys[KEY_3] = 32;
        keys[KEY_4] = 33;
        keys[KEY_5] = 34;
        keys[KEY_6] = 35;
        keys[KEY_7] = 36;
        keys[KEY_8] = 37;
        keys[KEY_9] = 38;
        keys[KEY_SEMICOLON] = 51;
        keys[KEY_EQUAL] = 46;
        keys[KEY_A] = 4;
        keys[KEY_B] = 5;
        keys[KEY_C] = 6;
        keys[KEY_D] = 7;
        keys[KEY_E] = 8;
        keys[KEY_F] = 9;
        keys[KEY_G] = 10;
        keys[KEY_H] = 11;
        keys[KEY_I] = 12;
        keys[KEY_J] = 13;
        keys[KEY_K] = 14;
        keys[KEY_L] = 15;
        keys[KEY_M] = 16;
        keys[KEY_N] = 17;
        keys[KEY_O] = 18;
        keys[KEY_P] = 19;
        keys[KEY_Q] = 20;
        keys[KEY_R] = 21;
        keys[KEY_S] = 22;
        keys[KEY_T] = 23;
        keys[KEY_U] = 24;
        keys[KEY_V] = 25;
        keys[KEY_W] = 26;
        keys[KEY_X] = 27;
        keys[KEY_Y] = 28;
        keys[KEY_Z] = 29;
        keys[KEY_LEFT_BRACKET] = 47;
        keys[KEY_BACKSLASH] = 49;
        keys[KEY_RIGHT_BRACKET] = 48;
        keys[KEY_GRAVE_ACCENT] = 53;
        keys[KEY_WORLD_1] = 100;
        keys[KEY_WORLD_2] = 50;
        keys[KEY_ESCAPE] = 41;
        keys[KEY_ENTER] = 40;
        keys[KEY_TAB] = 43;
        keys[KEY_BACKSPACE] = 42;
        keys[KEY_INSERT] = 73;
        keys[KEY_DELETE] = 76;
        keys[KEY_RIGHT] = 79;
        keys[KEY_LEFT] = 80;
        keys[KEY_DOWN] = 81;
        keys[KEY_UP] = 82;
        keys[KEY_PAGE_UP] = 75;
        keys[KEY_PAGE_DOWN] = 78;
        keys[KEY_HOME] = 74;
        keys[KEY_END] = 77;
        keys[KEY_CAPS_LOCK] = 57;
        keys[KEY_SCROLL_LOCK] = 71;
        keys[KEY_NUM_LOCK] = 83;
        keys[KEY_PRINT_SCREEN] = 70;
        keys[KEY_PAUSE] = 72;
        keys[KEY_F1] = 58;
        keys[KEY_F2] = 59;
        keys[KEY_F3] = 60;
        keys[KEY_F4] = 61;
        keys[KEY_F5] = 62;
        keys[KEY_F6] = 63;
        keys[KEY_F7] = 64;
        keys[KEY_F8] = 65;
        keys[KEY_F9] = 66;
        keys[KEY_F10] = 67;
        keys[KEY_F11] = 68;
        keys[KEY_F12] = 69;
        keys[KEY_F13] = 104;
        keys[KEY_F14] = 105;
        keys[KEY_F15] = 106;
        keys[KEY_F16] = 107;
        keys[KEY_F17] = 108;
        keys[KEY_F18] = 109;
        keys[KEY_F19] = 110;
        keys[KEY_F20] = 111;
        keys[KEY_F21] = 112;
        keys[KEY_F22] = 113;
        keys[KEY_F23] = 114;
        keys[KEY_F24] = 115;
        keys[KEY_KP_0] = 98;
        keys[KEY_KP_1] = 89;
        keys[KEY_KP_2] = 90;
        keys[KEY_KP_3] = 91;
        keys[KEY_KP_4] = 92;
        keys[KEY_KP_5] = 93;
        keys[KEY_KP_6] = 94;
        keys[KEY_KP_7] = 95;
        keys[KEY_KP_8] = 96;
        keys[KEY_KP_9] = 97;
        keys[KEY_KP_DECIMAL] = 99;
        keys[KEY_KP_DIVIDE] = 84;
        keys[KEY_KP_MULTIPLY] = 85;
        keys[KEY_KP_SUBTRACT] = 86;
        keys[KEY_KP_ADD] = 87;
        keys[KEY_KP_ENTER] = 88;
        keys[KEY_KP_EQUAL] = 103;
        keys[KEY_LEFT_SHIFT] = 225;
        keys[KEY_LEFT_CONTROL] = 224;
        keys[KEY_LEFT_ALT] = 226;
        keys[KEY_LEFT_SUPER] = 227;
        keys[KEY_RIGHT_SHIFT] = 229;
        keys[KEY_RIGHT_CONTROL] = 228;
        keys[KEY_RIGHT_ALT] = 230;
        keys[KEY_RIGHT_SUPER] = 231;
        keys[KEY_MENU] = 101;

        return keys;
    }

    private static int[] createLegacyKeys()
    {
        int[] keys = new int[512];

        Arrays.fill(keys, KEY_UNKNOWN);

        for (int key = 0; key < NATIVE_KEYS.length; key++)
        {
            if (NATIVE_KEYS[key] != 0)
            {
                keys[NATIVE_KEYS[key]] = key;
            }
        }

        return keys;
    }

    public static int toNativeKey(int key)
    {
        return key >= 0 && key < NATIVE_KEYS.length ? NATIVE_KEYS[key] : 0;
    }

    public static int fromNativeKey(int scancode)
    {
        return scancode >= 0 && scancode < LEGACY_KEYS.length ? LEGACY_KEYS[scancode] : KEY_UNKNOWN;
    }

    public static int toNativeMouseButton(int button)
    {
        return switch (button)
        {
            case MOUSE_BUTTON_LEFT -> 1;
            case MOUSE_BUTTON_RIGHT -> 3;
            case MOUSE_BUTTON_MIDDLE -> 2;
            default -> button >= 3 && button <= MOUSE_BUTTON_LAST ? button + 1 : 0;
        };
    }

    public static int fromNativeMouseButton(int button)
    {
        return switch (button)
        {
            case 1 -> MOUSE_BUTTON_LEFT;
            case 2 -> MOUSE_BUTTON_MIDDLE;
            case 3 -> MOUSE_BUTTON_RIGHT;
            default -> button >= 4 && button <= 8 ? button - 1 : -1;
        };
    }

    public static int fromNativeAction(int action)
    {
        return action == -1 ? REPEAT : action;
    }

    public static String getKeyName(int key)
    {
        int scancode = toNativeKey(key);

        return scancode == 0 ? null : SDLKeyboard.SDL_GetKeyName(SDLKeyboard.SDL_GetKeyFromScancode(scancode, (short) 0, false));
    }

    private BBSInput()
    {}
}
