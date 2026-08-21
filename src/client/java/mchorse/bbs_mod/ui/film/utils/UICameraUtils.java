package mchorse.bbs_mod.ui.film.utils;

import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggleIcons;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;
import java.util.function.Consumer;

public class UICameraUtils
{
    /**
     * The camera clip's per-component "active" mask: an icon row toggling which of the
     * position (X/Y/Z), angle (yaw/pitch/roll) and FOV channels the clip overrides
     * absolutely. Bit {@code i} maps to the {@code i}-th icon, matching the stored mask.
     * Axis/angle cells carry distinct colors; FOV has none, so it uses the primary color.
     */
    public static UIToggleIcons createActiveMask(Consumer<UIToggleIcons> callback)
    {
        UIToggleIcons icons = new UIToggleIcons(callback);

        icons.add(Icons.X, UIKeys.GENERAL_X, 1 << 0, Colors.RED);
        icons.add(Icons.Y, UIKeys.GENERAL_Y, 1 << 1, Colors.GREEN);
        icons.add(Icons.Z, UIKeys.GENERAL_Z, 1 << 2, Colors.BLUE);
        icons.add(Icons.HORIZONTAL, UIKeys.CAMERA_PANELS_YAW, 1 << 3, Colors.YELLOW);
        icons.add(Icons.VERTICAL, UIKeys.CAMERA_PANELS_PITCH, 1 << 4, Colors.CYAN);
        icons.add(Icons.REFRESH, UIKeys.CAMERA_PANELS_ROLL, 1 << 5, Colors.MAGENTA);
        icons.add(Icons.FRUSTUM, UIKeys.CAMERA_PANELS_FOV, 1 << 6);

        return icons;
    }

    /* Point/angle clipboard helpers (shared with the viewport's copy position) */

    public static void copyPoint(Map<String, Double> map, Point point)
    {
        map.put("X", point.x);
        map.put("Y", point.y);
        map.put("Z", point.z);
    }

    public static Point createPoint(Map<String, Double> map)
    {
        if (map.containsKey("x") && map.containsKey("y") && map.containsKey("z"))
        {
            Point newPoint = new Point(0, 0, 0);

            if (map.containsKey("x")) newPoint.x = map.get("x");
            if (map.containsKey("y")) newPoint.y = map.get("y");
            if (map.containsKey("z")) newPoint.z = map.get("z");

            return newPoint;
        }

        return null;
    }

    public static void copyAngle(Map<String, Double> map, Angle angle)
    {
        map.put("Yaw", (double) angle.yaw);
        map.put("Pitch", (double) angle.pitch);
        map.put("Roll", (double) angle.roll);
        map.put("FOV", (double) angle.fov);
    }

    public static Angle createAngle(Map<String, Double> map)
    {
        if (map.containsKey("yaw") && map.containsKey("pitch"))
        {
            Angle newAngle = new Angle(0, 0);

            if (map.containsKey("yaw")) newAngle.yaw = map.get("yaw").floatValue();
            if (map.containsKey("pitch")) newAngle.pitch = map.get("pitch").floatValue();
            if (map.containsKey("roll")) newAngle.roll = map.get("roll").floatValue();
            if (map.containsKey("fov")) newAngle.fov = map.get("fov").floatValue();

            return newAngle;
        }

        return null;
    }

    public static String mapToString(Map<String, Double> data)
    {
        StringJoiner joiner = new StringJoiner("\n");

        for (String key : data.keySet())
        {
            joiner.add(key + ": " + data.get(key));
        }

        return joiner.toString();
    }

    public static Map<String, Double> stringToMap(String string)
    {
        Map<String, Double> map = new LinkedHashMap<>();

        for (String line : string.split("\n"))
        {
            String[] splits = line.split(":");

            if (splits.length == 2)
            {
                try
                {
                    map.put(splits[0].trim().toLowerCase(), Double.parseDouble(splits[1].trim()));
                }
                catch (Exception e)
                {}
            }
        }

        return map;
    }
}
