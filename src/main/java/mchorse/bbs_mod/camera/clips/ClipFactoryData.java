package mchorse.bbs_mod.camera.clips;

import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.colors.Colors;

public class ClipFactoryData
{
    public final Icon icon;
    public final int color;

    public ClipFactoryData(Icon icon, int color)
    {
        this.icon = icon;
        this.color = color & Colors.RGB;
    }
}
