package mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.replays.KeyframeLoop;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeGroup;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.interps.Interpolation;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

import java.util.List;

public interface IUIKeyframeGraph
{
    public static final int TOP_MARGIN = 25;

    /** Extra pixels around the graph so diamonds and duration ticks at the edge still draw. */
    public static final int CULL_PAD = 16;

    /**
     * First index with {@code tick >= t}, or {@code keyframes.size()} if every
     * keyframe is earlier. Keyframes are sorted by tick.
     */
    public static int indexAtOrAfter(List<?> keyframes, float tick)
    {
        int lo = 0;
        int hi = keyframes.size();

        while (lo < hi)
        {
            int mid = (lo + hi) >>> 1;

            if (((Keyframe) keyframes.get(mid)).getTick() < tick)
            {
                lo = mid + 1;
            }
            else
            {
                hi = mid;
            }
        }

        return lo;
    }

    /**
     * Inclusive start of the render range: one keyframe before the first whose
     * tick is in view, plus any earlier key whose duration bar still overlaps.
     */
    public static int firstVisibleKeyframe(List<?> keyframes, float minTick)
    {
        if (keyframes.isEmpty())
        {
            return 0;
        }

        int first = Math.max(0, indexAtOrAfter(keyframes, minTick) - 1);

        while (first > 0)
        {
            Keyframe prev = (Keyframe) keyframes.get(first - 1);

            if (prev.getTick() + prev.getDuration() < minTick)
            {
                break;
            }

            first -= 1;
        }

        return first;
    }

    /**
     * Inclusive end of the render range: the last in-view keyframe plus the next
     * one, so connecting curves and equal-value bars still reach the edge.
     */
    public static int lastVisibleKeyframe(List<?> keyframes, float maxTick)
    {
        if (keyframes.isEmpty())
        {
            return -1;
        }

        int after = indexAtOrAfter(keyframes, maxTick);

        if (after < keyframes.size() && ((Keyframe) keyframes.get(after)).getTick() <= maxTick)
        {
            after += 1;
        }

        return Math.min(keyframes.size() - 1, after);
    }

    public void resetView();

    /**
     * Advance the smooth zoom of the graph's own axes.
     */
    public default void updateZoom()
    {}

    /**
     * Stop the smooth zoom of the graph's own axes.
     */
    public default void stopZoom()
    {}

    public UIKeyframeSheet getLastSheet();

    public List<UIKeyframeSheet> getSheets();

    /* Selection */

    public default void clearSelection()
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.selection.clear();
        }

        this.pickKeyframe(null);
    }

    public default void selectAll()
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.selection.all();
        }

        this.pickSelected();
    }

    public default void selectAfter(float tick, int direction)
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.selection.after(tick, direction);
        }

        this.pickSelected();
    }

    public void selectByX(int mouseX);

    public void selectInArea(Area area);

    public default Keyframe getSelected()
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            Keyframe first = sheet.selection.getFirst();

            if (first != null)
            {
                return first;
            }
        }

        return null;
    }

    /* Keyframe management */

    public default UIKeyframeSheet getSheet(Keyframe keyframe)
    {
        if (keyframe == null)
        {
            return null;
        }

        KeyframeChannel channel = (KeyframeChannel) keyframe.getParent();

        for (UIKeyframeSheet sheet : this.getSheets())
        {
            if (sheet.channel == channel)
            {
                return sheet;
            }
        }

        return null;
    }

    public default UIKeyframeSheet getSheet(String id)
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            if (sheet.id.equals(id))
            {
                return sheet;
            }
        }

        return null;
    }

    public UIKeyframeSheet getSheet(int mouseY);

    /**
     * The keyframe group whose header row is under the mouse. Only views that lay out
     * group rows (the dope sheet) return one; summary keyframe interactions resolve
     * their group through this.
     */
    public default UIKeyframeGroup getGroup(int mouseY)
    {
        return null;
    }

    /**
     * Create a keyframe at the given mouse position, or null if there was no
     * track under the mouse to create it in.
     */
    public Keyframe addKeyframe(int mouseX, int mouseY);

    public default Keyframe addKeyframe(UIKeyframeSheet sheet, float tick, Object value)
    {
        if (KeyframeLoop.isGhostTick(sheet.channel, tick))
        {
            return null;
        }

        /* findSegment already returns a fully set-up segment */
        KeyframeSegment segment = sheet.channel.findSegment(tick);
        Keyframe extra = null;
        BaseValueBasic property = sheet.property;

        if (value == null)
        {
            if (segment != null)
            {
                Object sampled = sheet.channel.interpolate(tick);

                value = sampled == null ? segment.createInterpolated() : sheet.channel.getFactory().copy(sampled);
                extra = segment.a;
            }
            else if (sheet.seed != null)
            {
                value = sheet.seed.get();
            }
            else if (property != null)
            {
                value = sheet.channel.getFactory().copy(property.get());
            }
            else
            {
                value = sheet.channel.getFactory().createEmpty();
            }
        }

        int index = sheet.channel.insert(tick, value);
        Keyframe keyframe = sheet.channel.get(index);

        if (extra != null)
        {
            keyframe.copyOverExtra(extra);
        }

        this.clearSelection();
        this.pickKeyframe(keyframe);
        sheet.selection.add(index);

        return keyframe;
    }

    public default void removeKeyframe(Keyframe keyframe)
    {
        UIKeyframeSheet sheet = this.getSheet(keyframe);

        sheet.remove(keyframe);
        this.clearSelection();
        this.pickKeyframe(null);
    }

    public default void removeSelected()
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.selection.removeSelected();
        }

        this.pickKeyframe(null);
    }

    public Pair<Keyframe, KeyframeType> findKeyframe(int mouseX, int mouseY);

    /**
     * Vertical screen position of a keyframe's point in this view (the dope sheet
     * centers it on its sheet's row, the curve editor plots it at its value).
     */
    public int getKeyframeY(Keyframe keyframe);

    public default void pickSelected()
    {
        this.pickKeyframe(this.getSelected());
    }

    public default void onCallback(Keyframe keyframe)
    {}

    public void pickKeyframe(Keyframe keyframe);

    public void selectKeyframe(Keyframe keyframe);

    public default void setTick(float tick, boolean dirty)
    {
        Keyframe selected = this.getSelected();
        float diff = tick - selected.getTick();

        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.setTickBy(diff, dirty);
        }
    }

    /** Move all selected keyframes on all sheets by the given tick delta. */
    public default void moveSelectedBy(float diff, boolean dirty)
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.setTickBy(diff, dirty);
        }
    }

    public default void setDuration(float duration)
    {
        this.setDuration(duration, true);
    }

    public default void setDuration(float duration, boolean dirty)
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.setDuration(duration, dirty);
        }
    }

    public default void setInterpolation(Interpolation interpolation)
    {
        for (UIKeyframeSheet sheet : this.getSheets())
        {
            sheet.setInterpolation(interpolation);
        }
    }

    public default void setValue(Object value, boolean unmergeable)
    {
        this.setValue(this.getSelected(), value, unmergeable);
    }

    public default void setValue(Keyframe selected, Object value, boolean unmergeable)
    {
        IKeyframeFactory factory = selected.getFactory();
        Object keyframe = factory.copy(selected.getValue());

        for (UIKeyframeSheet sheet : this.getSheets())
        {
            if (sheet.channel.getFactory() == factory)
            {
                sheet.setValue(value, keyframe, unmergeable);
            }
        }
    }

    public void resize();

    /* Input handling */

    public boolean mouseClicked(UIContext context);

    public void mouseReleased(UIContext context);

    public void mouseScrolled(UIContext context);

    public void handleMouse(UIContext context, int lastX, int lastY);

    public void dragKeyframes(UIContext context, Pair<Keyframe, KeyframeType> type, int originalX, int originalY, float originalT, Object originalV);

    /* Rendering */

    public void render(UIContext context);

    public void postRender(UIContext context);

    public default void renderTopmostKeyframes(UIContext context)
    {}

    /* State recovery */

    public void saveState(MapType extra);

    public void restoreState(MapType extra);
}
