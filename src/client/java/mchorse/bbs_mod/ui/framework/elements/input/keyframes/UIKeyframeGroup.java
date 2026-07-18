package mchorse.bbs_mod.ui.framework.elements.input.keyframes;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.ui.ValueSections;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

    /* Summary keyframe model: the group's header row carries one derived keyframe per
     * column — per distinct tick used by any keyframe in the group (see the dope sheet's
     * rendering and hit-testing). A summary keyframe stands for every keyframe of the
     * group at its tick; "the group" always means all sheets below this group, including
     * ones nested in child groups. */

    /**
     * Every keyframe sheet inside this group, including sheets of nested groups.
     */
    public List<UIKeyframeSheet> getSheets()
    {
        List<UIKeyframeSheet> sheets = new ArrayList<>();

        this.collectSheets(this, sheets);

        return sheets;
    }

    private void collectSheets(UIKeyframeGroup group, List<UIKeyframeSheet> sheets)
    {
        for (UIKeyframeElement element : group.children)
        {
            if (element instanceof UIKeyframeSheet sheet)
            {
                sheets.add(sheet);
            }
            else if (element instanceof UIKeyframeGroup child)
            {
                this.collectSheets(child, sheets);
            }
        }
    }

    /**
     * The group's summary columns: every distinct tick used by any keyframe in the group,
     * mapped to whether the column is fully selected (every keyframe at that tick is
     * selected). Empty when the group has no keyframes at all.
     */
    public Map<Float, Boolean> getSummaryColumns()
    {
        Map<Float, Boolean> columns = new LinkedHashMap<>();

        for (UIKeyframeSheet sheet : this.getSheets())
        {
            List keyframes = sheet.channel.getKeyframes();

            for (int i = 0; i < keyframes.size(); i++)
            {
                float tick = ((Keyframe) keyframes.get(i)).getTick();

                columns.merge(tick, sheet.selection.has(i), Boolean::logicalAnd);
            }
        }

        return columns;
    }

    /**
     * Select every keyframe in the group at the given tick (on top of whatever is
     * already selected).
     */
    public void selectColumn(float tick)
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            List keyframes = sheet.channel.getKeyframes();

            for (int i = 0; i < keyframes.size(); i++)
            {
                if (((Keyframe) keyframes.get(i)).getTick() == tick)
                {
                    sheet.selection.add(i);
                }
            }
        }
    }

    /**
     * Select every keyframe in the group (on top of whatever is already selected).
     */
    public void selectAll()
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.selection.all();
        }
    }

    /**
     * Select the keyframes on one side of the given tick on every sheet in the group,
     * replacing each sheet's previous selection (same contract as
     * {@link KeyframeSelection#after(float, int)}).
     */
    public void selectAfter(float tick, int direction)
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.selection.after(tick, direction);
        }
    }

    /**
     * Whether every keyframe in the group at the given tick is selected. A tick no
     * keyframe sits on reports {@code false} (there is no column to stand for).
     */
    public boolean isColumnSelected(float tick)
    {
        boolean any = false;

        for (UIKeyframeSheet sheet : this.getSheets())
        {
            List keyframes = sheet.channel.getKeyframes();

            for (int i = 0; i < keyframes.size(); i++)
            {
                if (((Keyframe) keyframes.get(i)).getTick() == tick)
                {
                    if (!sheet.selection.has(i))
                    {
                        return false;
                    }

                    any = true;
                }
            }
        }

        return any;
    }

    /**
     * Remove every keyframe in the group at the given tick. Each touched channel
     * notifies normally, so the removal is undoable and marks dirty exactly like
     * removing a plain selection. Touched sheets drop their selection (the indices
     * shift under it) — but only AFTER their removals, mirroring
     * {@link KeyframeSelection#removeSelected()}: the undo system snapshots the
     * editor's selection at the first channel notification, so clearing first would
     * make undo restore that sheet's keyframes unselected.
     */
    public void removeColumn(float tick)
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            List keyframes = sheet.channel.getKeyframes();
            boolean touched = false;

            for (int i = keyframes.size() - 1; i >= 0; i--)
            {
                if (((Keyframe) keyframes.get(i)).getTick() == tick)
                {
                    sheet.channel.remove(i);

                    touched = true;
                }
            }

            if (touched)
            {
                sheet.selection.clear();
            }
        }
    }
}
