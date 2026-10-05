package mchorse.bbs_mod.graphics.window;

import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.BufferUtils;
import org.lwjgl.LWJGLException;
import org.lwjgl.input.Cursor;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.image.BufferedImage;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.Map;

public class Window
{
    private static final Map<Integer, Cursor> STANDARD_CURSORS = new HashMap<>();

    private static int verticalScroll;
    private static long lastScroll;
    private static int currentCursorShape = -1;

    public static void setVerticalScroll(int scroll)
    {
        verticalScroll = scroll;
        lastScroll = System.currentTimeMillis();
    }

    public static int getVerticalScroll()
    {
        return lastScroll + 5 < System.currentTimeMillis() ? 0 : verticalScroll;
    }

    public static boolean isMouseButtonPressed(int mouse)
    {
        return Mouse.isCreated() && mouse >= 0 && mouse < Mouse.getButtonCount() && Mouse.isButtonDown(mouse);
    }

    public static boolean isCtrlPressed()
    {
        return GuiScreen.isCtrlKeyDown();
    }

    public static boolean isShiftPressed()
    {
        return GuiScreen.isShiftKeyDown();
    }

    public static boolean isAltPressed()
    {
        return GuiScreen.isAltKeyDown();
    }

    public static boolean isKeyPressed(int key)
    {
        return Input.isKeyPressed(key);
    }

    public static String getClipboard()
    {
        return GuiScreen.getClipboardString();
    }

    public static MapType getClipboardMap()
    {
        return DataToString.mapFromString(getClipboard());
    }

    /**
     * Get a data map from clipboard with verification key.
     */
    public static MapType getClipboardMap(String verificationKey)
    {
        MapType data = DataToString.mapFromString(getClipboard());

        return data != null && data.getBool(verificationKey) ? data : null;
    }

    public static ListType getClipboardList()
    {
        return DataToString.listFromString(getClipboard());
    }


    public static void setClipboard(String string)
    {
        GuiScreen.setClipboardString(string);
    }

    public static void setClipboard(BaseType data)
    {
        if (data != null)
        {
            setClipboard(DataToString.toString(data, true));
        }
    }

    /**
     * Save given data to clipboard with a verification key that could be
     * used in {@link #getClipboardMap(String)} to decode data.
     */
    public static void setClipboard(MapType data, String verificationKey)
    {
        if (data != null)
        {
            data.putBool(verificationKey, true);
        }

        setClipboard(data);
    }


    public static void moveCursor(int x, int y)
    {
        Mouse.setCursorPosition(x, Display.getHeight() - y - 1);
    }

    public static void setStandardCursor(int shape)
    {
        if (!Mouse.isCreated() || Mouse.isGrabbed())
        {
            currentCursorShape = -1;

            return;
        }

        if (currentCursorShape == shape)
        {
            return;
        }

        try
        {
            Cursor cursor = null;

            if (shape != Input.ARROW_CURSOR)
            {
                cursor = STANDARD_CURSORS.get(shape);

                if (cursor == null)
                {
                    cursor = createCursor(shape);
                    STANDARD_CURSORS.put(shape, cursor);
                }
            }

            Mouse.setNativeCursor(cursor);
            currentCursorShape = shape;
        }
        catch (LWJGLException e)
        {
            currentCursorShape = shape;
        }
    }

    private static Cursor createCursor(int shape) throws LWJGLException
    {
        int size = Math.max(Cursor.getMinCursorSize(), Math.min(32, Cursor.getMaxCursorSize()));
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        int center = size / 2;
        int edge = Math.max(3, size / 4);

        for (int pass = 0; pass < 2; pass++)
        {
            graphics.setColor(pass == 0 ? Color.BLACK : Color.WHITE);
            graphics.setStroke(new BasicStroke(pass == 0 ? 3F : 1F));

            if (shape == Input.IBEAM_CURSOR)
            {
                graphics.drawLine(center, edge, center, size - edge);
                graphics.drawLine(center - 3, edge, center + 3, edge);
                graphics.drawLine(center - 3, size - edge, center + 3, size - edge);
            }
            else if (shape == Input.HAND_CURSOR)
            {
                Polygon hand = new Polygon(new int[] {center, center, center + 3, center + 3, center + 7, center + 7, center + 3, center - 3, center - 6, center - 3}, new int[] {center, edge, edge, center - 2, center, size - edge - 2, size - edge + 1, size - edge + 1, center + 2, center}, 10);

                if (pass == 1) graphics.fillPolygon(hand);
                else graphics.drawPolygon(hand);
            }
            else
            {
                if (shape != Input.VRESIZE_CURSOR)
                {
                    graphics.drawLine(edge, center, size - edge, center);
                    graphics.drawLine(edge, center, edge + 3, center - 3);
                    graphics.drawLine(edge, center, edge + 3, center + 3);
                    graphics.drawLine(size - edge, center, size - edge - 3, center - 3);
                    graphics.drawLine(size - edge, center, size - edge - 3, center + 3);
                }

                if (shape != Input.HRESIZE_CURSOR)
                {
                    graphics.drawLine(center, edge, center, size - edge);
                    graphics.drawLine(center, edge, center - 3, edge + 3);
                    graphics.drawLine(center, edge, center + 3, edge + 3);
                    graphics.drawLine(center, size - edge, center - 3, size - edge - 3);
                    graphics.drawLine(center, size - edge, center + 3, size - edge - 3);
                }
            }
        }

        graphics.dispose();

        IntBuffer buffer = BufferUtils.createIntBuffer(size * size);

        for (int y = size - 1; y >= 0; y--)
        {
            for (int x = 0; x < size; x++)
            {
                buffer.put(image.getRGB(x, y));
            }
        }

        buffer.flip();

        return new Cursor(size, size, center, shape == Input.HAND_CURSOR ? size - edge - 1 : center, 1, buffer, null);
    }

    public static void resetCursor()
    {
        setStandardCursor(Input.ARROW_CURSOR);
    }

    public static void close()
    {
        for (Cursor cursor : STANDARD_CURSORS.values())
        {
            cursor.destroy();
        }

        STANDARD_CURSORS.clear();
        currentCursorShape = -1;
    }
}
