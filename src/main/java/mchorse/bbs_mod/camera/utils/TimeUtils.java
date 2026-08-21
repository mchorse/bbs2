package mchorse.bbs_mod.camera.utils;

public class TimeUtils
{
    public static int toTick(float seconds)
    {
        return (int) (seconds * 20);
    }

    public static float toSeconds(float tick)
    {
        return tick / 20F;
    }

    public static String formatTime(double ticks)
    {
        return String.valueOf((int) ticks);
    }
}
