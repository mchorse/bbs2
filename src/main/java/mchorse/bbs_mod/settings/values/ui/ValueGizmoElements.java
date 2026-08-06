package mchorse.bbs_mod.settings.values.ui;

import mchorse.bbs_mod.settings.values.numeric.ValueInt;
public class ValueGizmoElements extends ValueInt
{
    public static final int TRANSLATE = 0b1;
    public static final int ROTATE = 0b10;
    public static final int SCALE = 0b100;
    public static final int SPHERE = 0b1000;
    public static final int CIRCLE = 0b10000;

    public static final int ALL = TRANSLATE | ROTATE | SCALE | SPHERE | CIRCLE;

    public ValueGizmoElements(String id)
    {
        super(id, ALL, 0, ALL);
    }

    public boolean has(int flag)
    {
        return (this.get() & flag) != 0;
    }
}
