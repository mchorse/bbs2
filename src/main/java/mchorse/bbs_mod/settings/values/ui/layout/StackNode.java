package mchorse.bbs_mod.settings.values.ui.layout;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;

import java.util.List;

public class StackNode extends EditorLayoutNode {
    private final List<String> panelIds;
    private final String activePanelId;

    public StackNode(List<String> panelIds, String activePanelId) {
        this.panelIds = normalizePanelIds(panelIds);

        String active = activePanelId;

        if (active == null || active.isEmpty() || !this.panelIds.contains(active)) {
            active = this.panelIds.isEmpty() ? "" : this.panelIds.get(0);
        }

        this.activePanelId = active;
    }

    public List<String> getPanelIds() {
        return this.panelIds;
    }

    public String getActivePanelId() {
        return this.activePanelId;
    }

    public boolean containsPanel(String panelId) {
        return this.panelIds.contains(panelId);
    }

    public mchorse.bbs_mod.settings.values.ui.layout.StackNode copyWithActivePanel(String panelId) {
        return new mchorse.bbs_mod.settings.values.ui.layout.StackNode(this.panelIds, panelId);
    }

    @Override
    public BaseType toData() {
        MapType map = new MapType();
        ListType ids = new ListType();

        for (String id : this.panelIds) {
            ids.addString(id);
        }

        map.putString("type", TYPE_STACK);
        map.put("ids", ids);
        map.putString("active", this.activePanelId);

        return map;
    }
}
