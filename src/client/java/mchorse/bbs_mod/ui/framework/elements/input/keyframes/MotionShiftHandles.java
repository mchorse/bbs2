package mchorse.bbs_mod.ui.framework.elements.input.keyframes;

import mchorse.bbs_mod.film.replays.KeyframeLoop;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.IUIKeyframeGraph;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.renderers.TimelineRulerRenderer;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import org.joml.Matrix4f;
import mchorse.bbs_mod.graphics.window.BBSInput;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.util.ArrayList;
import java.util.List;

/**
 * Midpoint handles of {@link Keyframe#getMotionShift()}. A handle sits where the
 * transition reaches half of its value change, and dragging it shifts the motion
 * earlier or later without changing the keyframes.
 */
public class MotionShiftHandles
{
    private final UIKeyframes keyframes;
    private final List<DragTarget> dragging = new ArrayList<>();
    private int startX;
    private float startMouseTick;
    private boolean moved;

    public MotionShiftHandles(UIKeyframes keyframes)
    {
        this.keyframes = keyframes;
    }

    public boolean hasSelected()
    {
        for (UIKeyframeSheet sheet : this.keyframes.getGraph().getSheets())
        {
            for (Keyframe keyframe : sheet.selection.getSelected())
            {
                if (keyframe.hasMotionShift()) return true;
            }
        }

        return false;
    }

    public boolean canToggleSelected()
    {
        if (this.hasSelected()) return true;

        for (UIKeyframeSheet sheet : this.keyframes.getGraph().getSheets())
        {
            for (Keyframe keyframe : sheet.selection.getSelected())
            {
                if (canShift(sheet.channel, keyframe)) return true;
            }
        }

        return false;
    }

    private static boolean canShift(KeyframeChannel channel, Keyframe keyframe)
    {
        return keyframe.supportsMotionShift() && channel.getKeyframes().indexOf(keyframe) + 1 < channel.getKeyframes().size();
    }

    public void toggleSelected()
    {
        if (!this.canToggleSelected()) return;

        boolean enable = !this.hasSelected();

        this.keyframes.cacheKeyframes();

        for (UIKeyframeSheet sheet : this.keyframes.getGraph().getSheets())
        {
            for (Keyframe keyframe : sheet.selection.getSelected())
            {
                if (!enable || canShift(sheet.channel, keyframe))
                {
                    keyframe.setMotionShift(0F, false);
                    keyframe.setMotionShiftEnabled(enable, false);
                }
            }
        }

        this.finishEdit();
    }

    public boolean isDragging()
    {
        return !this.dragging.isEmpty();
    }

    public boolean mouseClicked(UIContext context)
    {
        if (context.mouseButton != 0 || context.hasContextMenu()) return false;

        Handle handle = this.find(context);

        if (handle == null) return false;

        if (Window.isCtrlPressed())
        {
            this.keyframes.cacheKeyframes();
            handle.owner.setMotionShift(0F, false);
            handle.owner.setMotionShiftEnabled(false, false);
            this.finishEdit();

            return true;
        }

        IUIKeyframeGraph graph = this.keyframes.getGraph();

        if (!handle.sheet.selection.has(handle.owner))
        {
            graph.clearSelection();
            handle.sheet.selection.add(handle.owner);
            graph.pickKeyframe(handle.owner);
        }

        this.keyframes.cacheKeyframes();
        this.dragging.clear();
        this.dragging.add(new DragTarget(handle.owner, handle.span));

        for (Handle other : this.handles())
        {
            if (other.owner != handle.owner && other.sheet.selection.has(other.owner)) this.dragging.add(new DragTarget(other.owner, other.span));
        }

        this.startX = context.mouseX;
        this.startMouseTick = (float) this.keyframes.fromGraphX(context.mouseX);
        this.moved = false;

        return true;
    }

    public void drag(UIContext context)
    {
        if (!this.isDragging()) return;
        if (!this.moved && Math.abs(context.mouseX - this.startX) <= 2) return;

        this.moved = true;
        float delta = (float) this.keyframes.fromGraphX(context.mouseX) - this.startMouseTick;
        DragTarget anchor = this.dragging.get(0);

        if (!Window.isShiftPressed()) delta = Math.round(anchor.tick + delta) - anchor.tick;

        for (DragTarget target : this.dragging)
        {
            target.owner.setMotionShift(target.shift + delta / target.span, false);
        }

        this.keyframes.triggerChange();
    }

    public boolean mouseReleased()
    {
        if (!this.isDragging()) return false;

        this.dragging.clear();
        if (this.moved) this.finishEdit();

        return true;
    }

    public void cancel()
    {
        for (DragTarget target : this.dragging)
        {
            target.owner.setMotionShift(target.shift, false);
        }

        this.dragging.clear();
        this.keyframes.triggerChange();
    }

    private void finishEdit()
    {
        this.keyframes.submitKeyframes();
        this.keyframes.getGraph().pickSelected();
        this.keyframes.triggerChange();
    }

    private List<Handle> handles()
    {
        IUIKeyframeGraph graph = this.keyframes.getGraph();
        List<Handle> handles = new ArrayList<>();
        Area area = this.keyframes.graphArea;

        for (UIKeyframeSheet sheet : graph.getSheets())
        {
            List<Keyframe> frames = sheet.channel.getKeyframes();

            for (int i = 0; i + 1 < frames.size(); i++)
            {
                Keyframe owner = frames.get(i);

                /* Repeated loop passes play the source keyframe's shift, so only the source gets a handle */
                if (!owner.hasMotionShift() || !owner.supportsMotionShift() || KeyframeLoop.isGhostTick(sheet.channel, owner.getTick())) continue;

                Keyframe next = frames.get(i + 1);
                float span = owner.getDuration() > 0F ? owner.getDuration() : next.getTick() - owner.getTick();
                float tick = owner.getTick() + span * (0.5F + owner.getMotionShift());

                if (span <= 0F || tick >= next.getTick()) continue;

                int y = graph == this.keyframes.getDopeSheet()
                    ? graph.getKeyframeY(owner)
                    : graph.getKeyframeY(new Keyframe<>("", owner.getFactory(), tick, sheet.channel.interpolate(tick)));
                int x = this.keyframes.toGraphX(tick);

                if (y < TimelineRulerRenderer.getRulerBottom(area) || y >= area.ey() || graph.getSheet(y) != sheet) continue;

                handles.add(new Handle(sheet, owner, x, y, span));
            }
        }

        return handles;
    }

    private Handle find(UIContext context)
    {
        return this.find(context, this.handles());
    }

    private Handle find(UIContext context, List<Handle> handles)
    {
        if (!this.keyframes.graphArea.isInside(context)) return null;

        for (Handle handle : handles)
        {
            if (Math.abs(handle.x - context.mouseX) <= 4 && Math.abs(handle.y - context.mouseY) <= 5) return handle;
        }

        return null;
    }

    private boolean isDragging(Keyframe owner)
    {
        for (DragTarget target : this.dragging)
        {
            if (target.owner == owner) return true;
        }

        return false;
    }

    public void render(UIContext context)
    {
        Area area = this.keyframes.graphArea;
        int rulerBottom = TimelineRulerRenderer.getRulerBottom(area);
        List<Handle> handles = this.handles();
        Handle hovered = context.hasContextMenu() ? null : this.find(context, handles);
        Matrix4f matrix = context.batcher.getMatrix();

        context.batcher.clippedColorBatch(area.x, rulerBottom, area.w, area.ey() - rulerBottom, context, PrimitiveTopology.QUADS, builder ->
        {
            for (Handle handle : handles)
            {
                float opacity = this.isDragging(handle.owner) ? 1F : hovered == handle ? 0.75F : 0.5F;
                int color = Colors.setA(Colors.WHITE, opacity);

                context.batcher.fillRect(builder, matrix, handle.x - 2, handle.y - 4, 5, 1, color, color, color, color);
                context.batcher.fillRect(builder, matrix, handle.x, handle.y - 3, 1, 6, color, color, color, color);
                context.batcher.fillRect(builder, matrix, handle.x - 2, handle.y + 3, 5, 1, color, color, color, color);
            }
        });

        if (hovered != null || this.isDragging()) context.requestCursor(BBSInput.HRESIZE_CURSOR);

        if (this.isDragging() && this.moved)
        {
            DragTarget anchor = this.dragging.get(0);

            context.batcher.textCard(UIKeys.GENERAL_PERCENTAGE.format(UITrackpad.format(anchor.owner.getMotionShift() * 100D)).get(), context.mouseX + 12, context.mouseY + 12, Colors.WHITE, Colors.A75);
        }
    }

    private static class Handle
    {
        private final UIKeyframeSheet sheet;
        private final Keyframe owner;
        private final int x;
        private final int y;
        private final float span;

        private Handle(UIKeyframeSheet sheet, Keyframe owner, int x, int y, float span)
        {
            this.sheet = sheet;
            this.owner = owner;
            this.x = x;
            this.y = y;
            this.span = span;
        }
    }

    private static class DragTarget
    {
        private final Keyframe owner;
        private final float span;
        private final float shift;
        private final float tick;

        private DragTarget(Keyframe owner, float span)
        {
            this.owner = owner;
            this.span = span;
            this.shift = owner.getMotionShift();
            this.tick = owner.getTick() + (0.5F + this.shift) * span;
        }
    }
}
