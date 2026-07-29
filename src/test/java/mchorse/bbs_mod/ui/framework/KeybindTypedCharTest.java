package mchorse.bbs_mod.ui.framework;

import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A keybind's own letter comes back through the character callback (Minecraft reads characters
 * from GLFW's char-mods callback, which still reports Alt combos), so it must not be typed into
 * a text field the keybind just opened. The mark survives the key's auto-repeat and lifts once
 * that key goes up or another one comes down.
 */
public class KeybindTypedCharTest
{
    private static UIContext context()
    {
        return new UIContext(null);
    }

    @Test
    public void plainTypingIsNotMarked()
    {
        UIContext context = context();

        context.setKeyEvent(GLFW.GLFW_KEY_A, 0, GLFW.GLFW_PRESS);

        assertFalse(context.isKeybindTyped(), "a key press nothing bound to types normally");
    }

    @Test
    public void consumedKeyIsMarked()
    {
        UIContext context = context();

        context.setKeyEvent(GLFW.GLFW_KEY_A, 0, GLFW.GLFW_PRESS);
        context.markKeybindTyped();

        assertTrue(context.isKeybindTyped(), "the character of the combo that just ran is dropped");
    }

    @Test
    public void autoRepeatKeepsTheMark()
    {
        UIContext context = context();

        context.setKeyEvent(GLFW.GLFW_KEY_A, 0, GLFW.GLFW_PRESS);
        context.markKeybindTyped();
        context.setKeyEvent(GLFW.GLFW_KEY_A, 0, GLFW.GLFW_REPEAT);

        assertTrue(context.isKeybindTyped(), "holding the key repeats the character, not the typing");
    }

    @Test
    public void releaseLiftsTheMark()
    {
        UIContext context = context();

        context.setKeyEvent(GLFW.GLFW_KEY_A, 0, GLFW.GLFW_PRESS);
        context.markKeybindTyped();
        context.setKeyEvent(GLFW.GLFW_KEY_A, 0, GLFW.GLFW_RELEASE);

        assertFalse(context.isKeybindTyped(), "letting the key go makes it typeable again");
    }

    @Test
    public void anotherKeyLiftsTheMark()
    {
        UIContext context = context();

        context.setKeyEvent(GLFW.GLFW_KEY_A, 0, GLFW.GLFW_PRESS);
        context.markKeybindTyped();
        context.setKeyEvent(GLFW.GLFW_KEY_B, 0, GLFW.GLFW_PRESS);

        assertFalse(context.isKeybindTyped(), "the next key typed into the focused field lands");
    }
}
