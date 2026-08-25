package mchorse.bbs_mod.settings.values.ui.layout;

import mchorse.bbs_mod.data.types.BaseType;

public abstract class EditorLayoutNode
{
    public static final String TYPE_SPLITTER = "splitter";
    public static final String TYPE_PANEL = "panel";
    public static final String TYPE_STACK = "stack";
    public static final String DIR_V = "v";
    public static final String DIR_H = "h";

    public abstract BaseType toData();
}
