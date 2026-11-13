package mchorse.bbs_mod.ui.utils;

import java.util.function.DoubleToIntFunction;

public class TimelineSnap
{
    public static final int THRESHOLD = 10;

    private final DoubleToIntFunction toGraphX;
    private final int mouseX;
    private double tick;
    private int distance = THRESHOLD + 1;

    public TimelineSnap(DoubleToIntFunction toGraphX, int mouseX, double tick)
    {
        this.toGraphX = toGraphX;
        this.mouseX = mouseX;
        this.tick = tick;
    }

    public void add(double tick)
    {
        int distance = Math.abs(this.toGraphX.applyAsInt(tick) - this.mouseX);

        if (distance < this.distance)
        {
            this.distance = distance;
            this.tick = tick;
        }
    }

    public double get()
    {
        return this.tick;
    }
}
