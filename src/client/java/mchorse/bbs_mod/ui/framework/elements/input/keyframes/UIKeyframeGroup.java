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

    public UIKeyframeGroup rememberAs(String id)
    {
        this.id = id;

        ValueSections states = BBSSettings.sectionStates;
        this.collapsed = states == null ? this.collapsed : states.get(id, this.collapsed);

        return this;
    }

    public String getId()
    {
        return this.id;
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

    public void deselectColumn(float tick)
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            List keyframes = sheet.channel.getKeyframes();

            for (int i = 0; i < keyframes.size(); i++)
            {
                if (((Keyframe) keyframes.get(i)).getTick() == tick)
                {
                    sheet.selection.remove(i);
                }
            }
        }
    }

    public void selectAll()
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.selection.all();
        }
    }

    public void selectAfter(float tick, int direction)
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.selection.after(tick, direction);
        }
    }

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
