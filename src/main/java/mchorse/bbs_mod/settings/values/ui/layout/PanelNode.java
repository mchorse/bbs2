package mchorse.bbs_mod.settings.values.ui.layout;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;

public class PanelNode extends EditorLayoutNode
{
    private final String panelId;

    public PanelNode(String panelId)
    {
        this.panelId = panelId;
    }

    public String getPanelId()
    {
        return this.panelId;
    }

    @Override
    public BaseType toData()
    {
        MapType map = new MapType();
        map.putString("type", TYPE_PANEL);
        map.putString("id", this.panelId);
        return map;
    }
}
