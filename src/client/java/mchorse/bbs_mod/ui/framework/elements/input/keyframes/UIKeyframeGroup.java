package mchorse.bbs_mod.ui.framework.elements.input.keyframes;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.ui.ValueSections;

import java.util.ArrayList;
import java.util.List;

public class UIKeyframeGroup extends UIKeyframeElement
{
    public List<UIKeyframeElement> children = new ArrayList<>();
    public boolean collapsed = true;

    private String id;

    public UIKeyframeGroup(IKey title, int color)
    {
        super(title, color);
    }

    /**
     * Remember this group's collapsed state across rebuilds and restarts, keyed by {@code id}: seed
     * the current state from what was stored last (falling back to the present default), and persist
     * every later toggle under that id. Shares the global {@link BBSSettings#sectionStates} store
     * with {@link mchorse.bbs_mod.ui.framework.elements.UISection}.
     */
    public UIKeyframeGroup rememberAs(String id)
    {
        this.id = id;

        ValueSections states = BBSSettings.sectionStates;
        this.collapsed = states == null ? this.collapsed : states.get(id, this.collapsed);

        return this;
    }

    public void toggle()
    {
        this.setCollapsed(!this.collapsed);
    }

    public void setCollapsed(boolean collapsed)
    {
        this.collapsed = collapsed;

        if (this.id != null && BBSSettings.sectionStates != null)
        {
            BBSSettings.sectionStates.set(this.id, collapsed);
        }
    }

    public void add(UIKeyframeElement element)
    {
        this.children.add(element);
    }
}
