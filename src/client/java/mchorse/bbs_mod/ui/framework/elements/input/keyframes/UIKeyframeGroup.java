package mchorse.bbs_mod.ui.framework.elements.input.keyframes;

import mchorse.bbs_mod.l10n.keys.IKey;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class UIKeyframeGroup extends UIKeyframeElement
{
    /**
     * Remembers, keyed by group id, whether a group was last left collapsed, so a rebuilt
     * group can restore the user's choice. Session-only (in-memory), mirrors
     * {@link mchorse.bbs_mod.ui.framework.elements.UISection}'s remembering.
     */
    private static final Map<String, Boolean> STATES = new HashMap<>();

    public List<UIKeyframeElement> children = new ArrayList<>();
    public boolean collapsed = true;

    private String id;

    public UIKeyframeGroup(IKey title)
    {
        super(title, 0);
    }

    public UIKeyframeGroup(IKey title, int color)
    {
        super(title, color);
    }

    /**
     * Remember this group's collapsed state across rebuilds, keyed by {@code id}: seed the
     * current state from what was stored last (falling back to the present default), and
     * persist every later toggle under that id.
     */
    public UIKeyframeGroup rememberAs(String id)
    {
        this.id = id;
        this.collapsed = STATES.getOrDefault(id, this.collapsed);

        return this;
    }

    public void toggle()
    {
        this.setCollapsed(!this.collapsed);
    }

    public void setCollapsed(boolean collapsed)
    {
        this.collapsed = collapsed;

        if (this.id != null)
        {
            STATES.put(this.id, collapsed);
        }
    }

    public void add(UIKeyframeElement element)
    {
        this.children.add(element);
    }
}
