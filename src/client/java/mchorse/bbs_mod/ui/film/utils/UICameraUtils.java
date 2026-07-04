package mchorse.bbs_mod.ui.film.utils;

import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Point;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

public class UICameraUtils
{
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
