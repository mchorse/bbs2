package mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.replays.KeyframeLoop;
import mchorse.bbs_mod.film.replays.KeyframeSection;
import mchorse.bbs_mod.graphics.line.LineBuilder;
import mchorse.bbs_mod.graphics.line.SolidColorLineRenderer;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.shapes.IKeyframeShapeRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Scale;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.renderers.TimelineRulerRenderer;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.VertexFormat;
import org.joml.Matrix4f;

import java.util.Collections;
import java.util.List;

public class UIKeyframeGraph implements IUIKeyframeGraph
{
    protected UIKeyframes keyframes;

    protected UIKeyframeSheet sheet;

    protected final Scale yAxis;

    public UIKeyframeGraph(UIKeyframes keyframes, UIKeyframeSheet sheet)
    {
        this.keyframes = keyframes;
        this.sheet = sheet;

        this.yAxis = new Scale(this.keyframes.area, ScrollDirection.VERTICAL).inverse();
    }

    /* Graphing */

    public int toGraphY(double value)
    {
        return (int) this.yAxis.to(value);
    }

    public double fromGraphY(int mouseY)
    {
        return this.yAxis.from(mouseY);
    }

    /**
     * Vertical (value axis) number a keyframe value plots at. Subclasses that
     * edit one component of a compound value override this pair to view the
     * channel through that component.
     */
    protected double valueY(Object value)
    {
        return this.sheet.channel.getFactory().getY(value);
    }

    protected Object valueFromY(double y)
    {
        return this.sheet.channel.getFactory().yToValue(y);
    }

    /**
     * Which per-axis bezier handle set this graph reads and writes (-1 = the
     * keyframes' plain single handles).
     */
    protected int handleAxis()
    {
        return -1;
    }

    protected double valueScale()
    {
        return 1D;
    }

    protected int leftHandleX(Keyframe keyframe, int axis)
    {
        return this.keyframes.toGraphX(keyframe.getTick() - keyframe.getLx(axis));
    }

    protected int leftHandleY(Keyframe keyframe, int axis)
    {
        return this.toGraphY(this.valueY(keyframe.getValue()) + keyframe.getLy(axis) * this.valueScale());
    }

    protected int rightHandleX(Keyframe keyframe, int axis)
    {
        return this.keyframes.toGraphX(keyframe.getTick() + keyframe.getRx(axis));
    }

    protected int rightHandleY(Keyframe keyframe, int axis)
    {
        return this.toGraphY(this.valueY(keyframe.getValue()) + keyframe.getRy(axis) * this.valueScale());
    }

    /**
     * Color of the curve line. Component graphs tint it by the edited
     * component instead of the track color.
     */
    protected int graphColor()
    {
        return this.sheet.color;
    }

    /**
     * Whether given mouse coordinates are near the given point?
     */
    protected boolean isNear(double x, double y, int mouseX, int mouseY)
    {
        return Math.pow(mouseX - x, 2) + Math.pow(mouseY - y, 2) < 25D;
    }

    public void resetViewY(UIKeyframeSheet current)
    {
        this.yAxis.set(0, 2);

        KeyframeChannel channel = current.channel;
        List<Keyframe> keyframes = channel.getKeyframes();
        int c = keyframes.size();

        double minY = Double.POSITIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;

        if (c > 1)
        {
            for (int i = 0; i < c; i++)
            {
                double value = this.valueY(keyframes.get(i).getValue());

                minY = Math.min(minY, value);
                maxY = Math.max(maxY, value);
            }

            double[] range = this.loopedYRange();

            if (range != null)
            {
                minY = Math.min(minY, range[0]);
                maxY = Math.max(maxY, range[1]);
            }
        }
        else
        {
            minY = -10;
            maxY = 10;

            if (c == 1)
            {
                minY = maxY = this.valueY(channel.get(0).getValue());
            }
        }

        if (Math.abs(maxY - minY) < 0.01F)
        {
            /* Centerize */
            this.yAxis.setShift(minY);
            this.yAxis.anchor(0.5F);
        }
        else
        {
            /* Spread apart vertically */
            this.yAxis.viewOffset(minY, maxY, this.keyframes.area.h, 30);
        }
    }

    @Override
    public void resetView()
    {
        this.keyframes.resetViewX();
        this.resetViewY(this.sheet);
    }

    /**
     * Adopt another graph's vertical view, for a rebuilt editor taking over from
     * the one it replaces. Copies the axis' fields directly: a min/max restore
     * ({@link #restoreState}) needs the area's height to derive the zoom, and a
     * just-built editor has not been laid out yet.
     */
    public void copyView(UIKeyframeGraph graph)
    {
        this.yAxis.copy(graph.yAxis);
    }

    @Override
    public UIKeyframeSheet getLastSheet()
    {
        return this.sheet;
    }

    @Override
    public List<UIKeyframeSheet> getSheets()
    {
        return Collections.singletonList(this.sheet);
    }

    @Override
    public void selectByX(int mouseX)
    {
        List keyframes = this.sheet.channel.getKeyframes();

        for (int i = 0; i < keyframes.size(); i++)
        {
            Keyframe keyframe = (Keyframe) keyframes.get(i);
            int x = this.keyframes.toGraphX(keyframe.getTick());
            int y = this.toGraphY(this.valueY(keyframe.getValue()));

            if (this.isNear(x, y, mouseX, 0))
            {
                this.sheet.selection.add(i);
            }
        }

        this.pickSelected();
    }

    @Override
    public void selectInArea(Area area)
    {
        List keyframes = this.sheet.channel.getKeyframes();

        for (int i = 0; i < keyframes.size(); i++)
        {
            Keyframe keyframe = (Keyframe) keyframes.get(i);
            int x = this.keyframes.toGraphX(keyframe.getTick());
            int y = this.toGraphY(this.valueY(keyframe.getValue()));

            if (area.isInside(x, y))
            {
                this.sheet.selection.add(i);
            }
        }

        this.pickSelected();
    }

    @Override
    public UIKeyframeSheet getSheet(int mouseY)
    {
        return this.sheet;
    }

    @Override
    public Keyframe addKeyframe(int mouseX, int mouseY)
    {
        float tick = (float) this.keyframes.fromGraphX(mouseX);
        UIKeyframeSheet sheet = this.sheet;

        if (!Window.isShiftPressed())
        {
            tick = Math.round(tick);
        }

        if (sheet == null)
        {
            return null;
        }

        /* Only scalar factories can derive a value from the graph Y position;
         * anything else gets seeded properly (interpolated/property/empty) */
        Object value = KeyframeFactories.isNumeric(sheet.channel.getFactory())
            ? sheet.channel.getFactory().yToValue(this.fromGraphY(mouseY))
            : null;

        return this.addKeyframe(sheet, tick, value);
    }

    @Override
    public Pair<Keyframe, KeyframeType> findKeyframe(int mouseX, int mouseY)
    {
        List keyframes = this.sheet.channel.getKeyframes();
        int axis = this.handleAxis();

        for (int i = 0; i < keyframes.size(); i++)
        {
            Keyframe keyframe = (Keyframe) keyframes.get(i);
            Keyframe prev = i > 0 ? (Keyframe) keyframes.get(i - 1) : null;
            int x = this.keyframes.toGraphX(keyframe.getTick());
            int y = this.toGraphY(this.valueY(keyframe.getValue()));

            if (this.isNear(x, y, mouseX, mouseY))
            {
                return new Pair<>(keyframe, KeyframeType.REGULAR);
            }

            if (prev != null && prev.getInterpolation().getInterp() == Interpolations.BEZIER && this.isNear(this.leftHandleX(keyframe, axis), this.leftHandleY(keyframe, axis), mouseX, mouseY))
            {
                return new Pair<>(keyframe, KeyframeType.LEFT_HANDLE);
            }

            if (keyframe.getInterpolation().getInterp() == Interpolations.BEZIER && this.isNear(this.rightHandleX(keyframe, axis), this.rightHandleY(keyframe, axis), mouseX, mouseY))
            {
                return new Pair<>(keyframe, KeyframeType.RIGHT_HANDLE);
            }
        }

        return null;
    }

    @Override
    public int getKeyframeY(Keyframe keyframe)
    {
        return this.toGraphY(this.valueY(keyframe.getValue()));
    }

    @Override
    public void pickKeyframe(Keyframe keyframe)
    {
        this.keyframes.pickKeyframe(keyframe);
    }

    @Override
    public void selectKeyframe(Keyframe keyframe)
    {
        this.clearSelection();

        UIKeyframeSheet sheet = this.getSheet(keyframe);

        if (sheet != null)
        {
            sheet.selection.add(keyframe);
            this.pickKeyframe(keyframe);

            double x = keyframe.getTick();
            int y = this.toGraphY(this.valueY(keyframe.getValue()));

            this.keyframes.getXAxis().shiftIntoMiddle(x);
            this.yAxis.shiftIntoMiddle(y);
        }
    }

    @Override
    public void resize()
    {}

    /** Left edge of the right-side exit strip. */
    private int getExitStripX()
    {
        return this.keyframes.graphArea.ex() - KeyframeEditStrip.WIDTH;
    }

    /**
     * Whether the mouse is on the exit strip: the counterpart of the dope sheet's
     * edit strip, running the full height of the curve editor, where a click goes
     * back to the dope sheet (the context menu's "Exit track", also Escape). A
     * single-sheet editor has nothing to go back to, so it has no strip.
     */
    private boolean isExitStripHovered(UIContext context)
    {
        return !this.keyframes.isSingle()
            && this.keyframes.graphArea.isInside(context)
            && KeyframeEditStrip.isHovered(this, context, this.getExitStripX());
    }

    @Override
    public boolean mouseClicked(UIContext context)
    {
        if (context.mouseButton == 0 && this.isExitStripHovered(context))
        {
            this.keyframes.editSheet(null);
            UIUtils.playClick();

            return true;
        }

        return false;
    }

    @Override
    public void mouseReleased(UIContext context)
    {}

    @Override
    public void mouseScrolled(UIContext context)
    {
        if (context.mouseWheelHorizontal != 0)
        {
            double offsetX = (25F * BBSSettings.scrollingSensitivityHorizontal.get() * context.mouseWheelHorizontal) / this.keyframes.getXAxis().getZoom();

            this.keyframes.getXAxis().setShift(this.keyframes.getXAxis().getShift() - offsetX);
        }
        else if (Window.isAltPressed() && context.mouseWheel != 0D && this.getSelected() != null)
        {
            float delta = (float) (context.mouseWheel * 1F);
            this.moveSelectedBy(delta, true);
        }
        else
        {
            boolean x = Window.isShiftPressed();
            boolean y = Window.isCtrlPressed();
            boolean none = !x && !y;

            /* Scaling X */
            if (x && !y || none)
            {
                if (context.mouseWheel != 0D)
                {
                    this.keyframes.getXAxis().zoomAnchor(Scale.getAnchorX(context, this.keyframes.area), Math.copySign(this.keyframes.getXAxis().getZoomFactor(), context.mouseWheel));
                }
            }

            /* Scaling Y */
            if (y && !x || none)
            {
                if (context.mouseWheel != 0D)
                {
                    this.yAxis.zoomAnchor(Scale.getAnchorY(context, this.keyframes.area), Math.copySign(this.yAxis.getZoomFactor(), context.mouseWheel));
                }
            }
        }
    }

    @Override
    public void handleMouse(UIContext context, int lastX, int lastY)
    {
        if (this.keyframes.isNavigating())
        {
            int mouseX = context.mouseX;
            int mouseY = context.mouseY;
            double offsetX = (mouseX - lastX) / this.keyframes.getXAxis().getZoom();
            double offsetY = -(mouseY - lastY) / this.yAxis.getZoom();

            this.keyframes.getXAxis().setShift(this.keyframes.getXAxis().getShift() - offsetX);
            this.yAxis.setShift(this.yAxis.getShift() - offsetY);
        }
    }

    @Override
    public void dragKeyframes(UIContext context, Pair<Keyframe, KeyframeType> type, int originalX, int originalY, float originalT, Object originalV)
    {
        if (type == null)
        {
            return;
        }

        Keyframe keyframe = type.a;
        int axis = this.handleAxis();
        boolean lockX = Window.isCtrlPressed();
        boolean lockY = Window.isAltPressed();

        if (type.b == KeyframeType.REGULAR)
        {
            float offsetX = (float) this.keyframes.fromGraphX(originalX) - originalT;
            double offsetY = this.fromGraphY(originalY) - this.valueY(originalV);

            float fx = lockX ? originalT : (float) this.keyframes.fromGraphX(context.mouseX) - offsetX;
            Object fy = lockY
                ? this.valueFromY(this.valueY(originalV))
                : this.valueFromY(this.fromGraphY(context.mouseY) - offsetY);

            if (!lockX && !Window.isShiftPressed())
            {
                fx = Math.round(this.keyframes.fromGraphX(context.mouseX) - offsetX);
            }

            this.setTick(fx, false);
            this.setValue(fy, false);
        }
        else if (type.b == KeyframeType.LEFT_HANDLE)
        {
            float lx = lockX
                ? keyframe.getLx(axis)
                : -(float) ((this.keyframes.fromGraphX(context.mouseX)) - keyframe.getTick());
            /* The drag is measured in plotted units; handles are stored in value units */
            float ly = lockY
                ? keyframe.getLy(axis)
                : (float) ((this.fromGraphY(context.mouseY) - this.valueY(originalV)) / this.valueScale());

            keyframe.setLx(axis, lx);
            keyframe.setLy(axis, ly);

            if (!Window.isShiftPressed())
            {
                keyframe.setRx(axis, lx);
                keyframe.setRy(axis, -ly);
            }
        }
        else if (type.b == KeyframeType.RIGHT_HANDLE)
        {
            float rx = lockX
                ? keyframe.getRx(axis)
                : (float) ((this.keyframes.fromGraphX(context.mouseX)) - keyframe.getTick());
            float ry = lockY
                ? keyframe.getRy(axis)
                : (float) ((this.fromGraphY(context.mouseY) - this.valueY(originalV)) / this.valueScale());

            keyframe.setRx(axis, rx);
            keyframe.setRy(axis, ry);

            if (!Window.isShiftPressed())
            {
                keyframe.setLx(axis, rx);
                keyframe.setLy(axis, -ry);
            }
        }

        this.keyframes.triggerChange();
    }

    @Override
    public void render(UIContext context)
    {
        this.renderGrid(context);
        this.renderGraph(context);

        /* The ruler band caps the view: it goes on after the curve and the value
         * axis, both of which draw right up into it, so it always stays legible */
        this.renderRuler(context);
    }

    /**
     * Render grid that allows easier to see where are specific ticks
     */
    protected void renderGrid(UIContext context)
    {
        this.renderTimeGrid(context);
        this.renderValueGrid(context);
        this.renderPreviewHints(context);
    }

    private void renderTimeGrid(UIContext context)
    {
        Area area = this.keyframes.graphArea;

        TimelineRulerRenderer.renderGrid(
            context,
            area,
            TimelineRulerRenderer.getRulerBottom(area),
            this.getStartTick(),
            this.keyframes.getDuration(),
            this.keyframes::toGraphX,
            TimeUtils::formatTime
        );
    }

    /** The same ruler band, tick markers, labels and decorations the dope sheet draws. */
    private void renderRuler(UIContext context)
    {
        TimelineRulerRenderer.render(
            context,
            this.keyframes.graphArea,
            this.getStartTick(),
            this.keyframes.getDuration(),
            this.keyframes::toGraphX,
            TimeUtils::formatTime,
            this.keyframes::renderRuler
        );
    }

    /** Leftmost tick currently in view, clamped to the timeline's start. */
    private int getStartTick()
    {
        return Math.max((int) this.keyframes.fromGraphX(this.keyframes.graphArea.x), 0);
    }

    /** The value axis: horizontal lines at round values, each labeled with its number. */
    private void renderValueGrid(UIContext context)
    {
        Area area = this.keyframes.graphArea;
        int ty = (int) this.fromGraphY(area.ey());
        int by = (int) this.fromGraphY(area.y - 12);

        int min = Math.min(ty, by) - 1;
        int max = Math.max(ty, by) + 1;
        int mult = this.yAxis.getMult();

        min -= min % mult + mult;
        max -= max % mult - mult;

        for (int j = 0, c = (max - min) / mult; j < c; j++)
        {
            int y = this.toGraphY(min + j * mult);

            if (y > area.ey())
            {
                continue;
            }

            context.batcher.box(area.x, y, area.ex(), y + 1, Colors.setA(Colors.WHITE, 0.25F));
            context.batcher.text(String.valueOf(min + j * mult), area.x + 4, y + 4);
        }
    }

    /** Render where the keyframe will be duplicated or added */
    private void renderPreviewHints(UIContext context)
    {
        Area area = this.keyframes.graphArea;
        if (!area.isInside(context) || this.keyframes.isDraggingKeyframes() || context.mouseY < TimelineRulerRenderer.getRulerBottom(area))
        {
            return;
        }

        float currentTick = (float) this.keyframes.fromGraphX(context.mouseX);

        if (this.keyframes.isStacking())
        {
            UIKeyframeSheet current = this.sheet;
            List<Keyframe> selected = current.selection.getSelected();
            float mMin = Integer.MAX_VALUE;
            float mMax = Integer.MIN_VALUE;

            for (Keyframe keyframe : selected)
            {
                mMin = Math.min(keyframe.getTick(), mMin);
                mMax = Math.max(keyframe.getTick(), mMax);
            }

            float length = mMax - mMin + this.keyframes.getStackOffset();
            int times = (int) Math.max(1, Math.ceil((currentTick - mMax) / length));
            float x = 0;

            for (int i = 0; i < times; i++)
            {
                for (Keyframe keyframe : selected)
                {
                    int y = this.toGraphY(this.valueY(keyframe.getValue()));
                    float tick = mMax + this.keyframes.getStackOffset() + (keyframe.getTick() - mMin) + x;

                    this.renderPreviewKeyframe(context, current, tick, y, Colors.YELLOW);
                }

                x += length;
            }
        }
        else if (Window.isCtrlPressed())
        {
            UIKeyframeSheet sheet = this.getSheet(context.mouseY);

            if (sheet != null)
            {
                float tick = currentTick;

                if (!Window.isShiftPressed())
                {
                    tick = Math.round(tick);
                }

                this.renderPreviewKeyframe(context, sheet, tick, context.mouseY, Colors.WHITE);
            }
        }
        else if (Window.isAltPressed())
        {
            UIKeyframeSheet current = this.sheet;
            List<Keyframe> selected = current.selection.getSelected();

            for (int i = 0; i < selected.size(); i++)
            {
                Keyframe first = selected.get(0);
                Keyframe keyframe = selected.get(i);
                int y = this.toGraphY(this.valueY(keyframe.getValue()));

                this.renderPreviewKeyframe(context, current, currentTick + (keyframe.getTick() - first.getTick()), y, Colors.YELLOW);
            }
        }
    }

    private void renderPreviewKeyframe(UIContext context, UIKeyframeSheet sheet, double tick, int y, int color)
    {
        int x = this.keyframes.toGraphX(tick);
        float a = (float) Math.sin(context.getTickTransition() / 2D) * 0.1F + 0.5F;

        context.batcher.box(x - 4, y - 4, x + 4, y + 4, Colors.setA(color, a));
    }

    /**
     * Render the graph
     */
    @SuppressWarnings({"rawtypes", "IntegerDivisionInFloatingPointContext"})
    protected void renderGraph(UIContext context)
    {
        Matrix4f matrix = context.batcher.getMatrix();

        UIKeyframeSheet sheet = this.sheet;
        List keyframes = sheet.channel.getKeyframes();
        KeyframeSegment segment = new KeyframeSegment();
        int axis = this.handleAxis();
        Area area = this.keyframes.graphArea;
        float minTick = (float) this.keyframes.fromGraphX(area.x - IUIKeyframeGraph.CULL_PAD);
        float maxTick = (float) this.keyframes.fromGraphX(area.ex() + IUIKeyframeGraph.CULL_PAD);
        int first = IUIKeyframeGraph.firstVisibleKeyframe(keyframes, minTick);
        int last = IUIKeyframeGraph.lastVisibleKeyframe(keyframes, maxTick);

        /* Render graph */
        LineBuilder lineBuilder = new LineBuilder(0.7F);

        for (int i = first; i <= last; i++)
        {
            Keyframe frame = (Keyframe) keyframes.get(i);
            Keyframe prev = i > 0 ? (Keyframe) keyframes.get(i - 1) : null;
            int x = this.keyframes.toGraphX(frame.getTick());
            int y = this.toGraphY(this.valueY(frame.getValue()));

            if (i == 0 && x > this.keyframes.area.x)
            {
                lineBuilder.add(this.keyframes.area.x, y);
            }

            if (prev != null)
            {
                IInterp interp = prev.getInterpolation().getInterp();
                int px = this.keyframes.toGraphX(prev.getTick());
                int py = this.toGraphY(this.valueY(prev.getValue()));

                if (interp == Interpolations.CONST)
                {
                    lineBuilder.add(x, py);
                    lineBuilder.push();
                }
                else if (interp != Interpolations.LINEAR)
                {
                    /* The segment's keyframes are constant across the sampled steps; only the tick moves */
                    Keyframe preA = i > 1 ? (Keyframe) keyframes.get(i - 2) : null;
                    Keyframe postB = i + 1 < keyframes.size() ? (Keyframe) keyframes.get(i + 1) : null;

                    segment.set(preA, prev, frame, postB);

                    float steps = 50F;

                    for (int j = 1; j <= steps; j++)
                    {
                        float a = j / steps;

                        segment.setup(prev.getTick() + a * (frame.getTick() - prev.getTick()));

                        float interpolate = this.toGraphY(this.valueY(segment.createInterpolated()));

                        lineBuilder.add(Lerps.lerp(px, x, a), interpolate);
                    }
                }
            }

            lineBuilder.add(x, y);

            if (i == keyframes.size() - 1 && x < this.keyframes.area.ex())
            {
                boolean repeated = KeyframeLoop.sectionsForChannel(sheet.channel).stream()
                    .anyMatch(section -> section.getRepeats() > 1 && section.getOutputEnd() > frame.getTick());

                if (!repeated)
                {
                    lineBuilder.add(this.keyframes.area.ex(), y);
                }
            }

            boolean add = false;

            if (frame.getInterpolation().getInterp() == Interpolations.BEZIER)
            {
                lineBuilder.push();
                lineBuilder.add(x, y);
                lineBuilder.add(this.rightHandleX(frame, axis), this.rightHandleY(frame, axis));

                add = true;
            }

            if (prev != null && prev.getInterpolation().getInterp() == Interpolations.BEZIER)
            {
                lineBuilder.push();
                lineBuilder.add(x, y);
                lineBuilder.add(this.leftHandleX(frame, axis), this.leftHandleY(frame, axis));

                add = true;
            }

            if (add)
            {
                lineBuilder.push();
                lineBuilder.add(x, y);
            }
        }

        lineBuilder.render(context.batcher, SolidColorLineRenderer.get(Colors.COLOR.set(Colors.setA(this.graphColor(), 1F))));
        this.renderSectionCurves(context);

        /* Render track bars (horizontal lines) */
        BufferBuilder builder = context.batcher.beginColorBatch(VertexFormat.DrawMode.QUADS);
        this.renderGraphPointShapes(context, builder, matrix, keyframes);

        context.batcher.flushColorBatch(builder);
    }

    protected void renderGraphPointShapes(UIContext context, BufferBuilder builder, Matrix4f matrix, List keyframes)
    {
        Area area = this.keyframes.graphArea;
        float minTick = (float) this.keyframes.fromGraphX(area.x - IUIKeyframeGraph.CULL_PAD);
        float maxTick = (float) this.keyframes.fromGraphX(area.ex() + IUIKeyframeGraph.CULL_PAD);
        int first = IUIKeyframeGraph.firstVisibleKeyframe(keyframes, minTick);
        int last = IUIKeyframeGraph.lastVisibleKeyframe(keyframes, maxTick);
        int yMin = area.y - IUIKeyframeGraph.CULL_PAD;
        int yMax = area.ey() + IUIKeyframeGraph.CULL_PAD;

        /* Draw keyframe handles (outer) */
        int forcedIndex = 0;
        int axis = this.handleAxis();

        for (int i = first; i <= last; i++)
        {
            Keyframe frame = (Keyframe) keyframes.get(i);
            Keyframe prev = i > 0 ? (Keyframe) keyframes.get(i - 1) : null;
            float tick = frame.getTick();
            int x1 = this.keyframes.toGraphX(tick);
            int x2 = this.keyframes.toGraphX(tick + frame.getDuration());
            int y = this.toGraphY(this.valueY(frame.getValue()));

            if (y < yMin || y > yMax)
            {
                continue;
            }

            /* Render custom duration markers */
            if (x1 != x2)
            {
                int y1 = y - 8 + (forcedIndex % 2 == 1 ? -4 : 0);
                int color = sheet.selection.has(i) ? Colors.WHITE :  Colors.setA(Colors.mulRGB(sheet.color, 0.9F), 0.75F);

                context.batcher.fillRect(builder, matrix, x1, y1 - 2, 1, 5, color, color, color, color);
                context.batcher.fillRect(builder, matrix, x2, y1 - 2, 1, 5, color, color, color, color);
                context.batcher.fillRect(builder, matrix, x1 + 1, y1, x2 - x1, 1, color, color, color, color);

                forcedIndex += 1;
            }

            boolean isPointHover = this.isNear(this.keyframes.toGraphX(frame.getTick()), y, context.mouseX, context.mouseY);
            boolean toRemove = Window.isCtrlPressed() && !Window.isAltPressed() && isPointHover;

            if (this.keyframes.isSelecting())
            {
                isPointHover = isPointHover || this.keyframes.getGrabbingArea(context).isInside(x1, y);
            }

            int kc = frame.getColor() != null ? frame.getColor().getRGBColor() | Colors.A100 : sheet.color;
            int c = (sheet.selection.has(i) || isPointHover ? Colors.WHITE : kc) | Colors.A100;

            if (toRemove)
            {
                c = Colors.RED | Colors.A100;
            }

            int offset = toRemove ? 4 : 3;

            UIKeyframeDopeSheet.renderShape(frame, context, builder, matrix, x1, y, offset, c);

            if (frame.getInterpolation().getInterp() == Interpolations.BEZIER)
            {
                UIKeyframeDopeSheet.renderShape(frame, context, builder, matrix, this.rightHandleX(frame, axis), this.rightHandleY(frame, axis), 3, c);
            }

            if (prev != null && prev.getInterpolation().getInterp() == Interpolations.BEZIER)
            {
                UIKeyframeDopeSheet.renderShape(frame, context, builder, matrix, this.leftHandleX(frame, axis), this.leftHandleY(frame, axis), 3, c);
            }
        }

        /* Render keyframe handles (inner) */
        for (int j = first; j <= last; j++)
        {
            Keyframe frame = (Keyframe) keyframes.get(j);
            Keyframe prev = j > 0 ? (Keyframe) keyframes.get(j - 1) : null;
            int y = this.toGraphY(this.valueY(frame.getValue()));

            if (y < yMin || y > yMax)
            {
                continue;
            }

            int c = sheet.selection.has(j) ? Colors.ACTIVE : 0;
            int mx = this.keyframes.toGraphX(frame.getTick());
            int mc = c | Colors.A100;
            IKeyframeShapeRenderer shapeResult = UIKeyframeDopeSheet.renderShape(frame, context, builder, matrix, mx, y, 2, mc);

            shapeResult.renderKeyframeBackground(context, builder, matrix, mx, y, 2, mc);

            if (frame.getInterpolation().getInterp() == Interpolations.BEZIER)
            {
                int rx = this.rightHandleX(frame, axis);
                int ry = this.rightHandleY(frame, axis);

                shapeResult = UIKeyframeDopeSheet.renderShape(frame, context, builder, matrix, rx, ry, 2, c | Colors.A100);
                shapeResult.renderKeyframeBackground(context, builder, matrix, rx, ry, 2, c | Colors.A100);
            }

            if (prev != null && prev.getInterpolation().getInterp() == Interpolations.BEZIER)
            {
                int lx = this.leftHandleX(frame, axis);
                int ly = this.leftHandleY(frame, axis);

                shapeResult = UIKeyframeDopeSheet.renderShape(frame, context, builder, matrix, lx, ly, 2, c | Colors.A100);
                shapeResult.renderKeyframeBackground(context, builder, matrix, lx, ly, 2, c | Colors.A100);
            }
        }

        this.renderSectionGhosts(context, builder, matrix, keyframes);
    }

    private Object loopedValue(Object value, Keyframe first, Keyframe last, int loopIndex)
    {
        if (loopIndex <= 0 || first == null || last == null || first == last)
        {
            return value;
        }

        return KeyframeLoop.offset(value, first.getValue(), last.getValue(), loopIndex);
    }

    protected double[] loopedYRange()
    {
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;

        for (KeyframeSection section : KeyframeLoop.sectionsForChannel(this.sheet.channel))
        {
            double[] range = this.loopedYRange(section);

            if (range != null)
            {
                min = Math.min(min, range[0]);
                max = Math.max(max, range[1]);
            }
        }

        return min == Double.POSITIVE_INFINITY ? null : new double[]{min, max};
    }

    private double[] loopedYRange(KeyframeSection section)
    {
        if (section.getRepeats() <= 1)
        {
            return null;
        }

        Keyframe first = KeyframeLoop.firstInSource(this.sheet.channel, section);
        Keyframe last = KeyframeLoop.lastInSource(this.sheet.channel, section);

        if (first == null || last == null || first == last)
        {
            return null;
        }

        float start = section.getStart();
        float duration = section.getDuration();
        int repeats = section.getRepeats();
        double minY = Double.POSITIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;

        List keyframes = this.sheet.channel.getKeyframes();

        for (int i = 1; i < repeats; i++)
        {
            for (int j = 0; j < keyframes.size(); j++)
            {
                Keyframe keyframe = (Keyframe) keyframes.get(j);

                if (keyframe.getTick() < start || keyframe.getTick() > start + duration)
                {
                    continue;
                }

                double y = this.valueY(this.loopedValue(keyframe.getValue(), first, last, i));

                minY = Math.min(minY, y);
                maxY = Math.max(maxY, y);
            }
        }

        return minY == Double.POSITIVE_INFINITY ? null : new double[]{minY, maxY};
    }

    private void renderSectionCurves(UIContext context)
    {
        for (KeyframeSection section : KeyframeLoop.sectionsForChannel(this.sheet.channel))
        {
            this.renderSectionCurves(context, section);
        }
    }

    private void renderSectionCurves(UIContext context, KeyframeSection section)
    {
        if (section.getRepeats() <= 1)
        {
            return;
        }

        List keyframes = this.sheet.channel.getKeyframes();
        Keyframe first = KeyframeLoop.firstInSource(this.sheet.channel, section);
        Keyframe last = KeyframeLoop.lastInSource(this.sheet.channel, section);
        float start = section.getStart();
        float duration = section.getDuration();
        int repeats = section.getRepeats();
        LineBuilder ghostLine = new LineBuilder(0.7F);
        KeyframeSegment segment = new KeyframeSegment();

        for (int loop = 1; loop < repeats; loop++)
        {
            Keyframe prev = null;
            int prevIndex = -1;

            for (int i = 0; i < keyframes.size(); i++)
            {
                Keyframe frame = (Keyframe) keyframes.get(i);
                float tick = frame.getTick();

                if (tick < start || tick > start + duration)
                {
                    continue;
                }

                Object value = this.loopedValue(frame.getValue(), first, last, loop);
                int x = this.keyframes.toGraphX(tick + loop * duration);
                int y = this.toGraphY(this.valueY(value));

                if (prev != null)
                {
                    IInterp interp = prev.getInterpolation().getInterp();
                    Object prevValue = this.loopedValue(prev.getValue(), first, last, loop);
                    int px = this.keyframes.toGraphX(prev.getTick() + loop * duration);
                    int py = this.toGraphY(this.valueY(prevValue));

                    if (interp == Interpolations.CONST)
                    {
                        ghostLine.add(x, py);
                        ghostLine.push();
                    }
                    else if (interp != Interpolations.LINEAR)
                    {
                        Keyframe preA = prevIndex > 0 ? (Keyframe) keyframes.get(prevIndex - 1) : null;
                        Keyframe postB = i + 1 < keyframes.size() ? (Keyframe) keyframes.get(i + 1) : null;

                        segment.set(preA, prev, frame, postB);

                        float steps = 50F;

                        for (int j = 1; j <= steps; j++)
                        {
                            float a = j / steps;

                            segment.setup(prev.getTick() + a * (frame.getTick() - prev.getTick()));

                            Object sampled = this.loopedValue(segment.createInterpolated(), first, last, loop);
                            float iy = this.toGraphY(this.valueY(sampled));

                            ghostLine.add(Lerps.lerp(px, x, a), iy);
                        }
                    }
                }

                ghostLine.add(x, y);
                prev = frame;
                prevIndex = i;
            }

            ghostLine.push();
        }

        float tailEnd = (float) this.keyframes.fromGraphX(this.keyframes.area.ex());

        for (KeyframeSection next : KeyframeLoop.sectionsForChannel(this.sheet.channel))
        {
            if (next.getStart() >= section.getOutputEnd())
            {
                tailEnd = Math.min(tailEnd, next.getStart());
            }
        }

        Keyframe next = KeyframeLoop.firstAtOrAfter(this.sheet.channel, section.getOutputEnd());

        if (next != null)
        {
            tailEnd = Math.min(tailEnd, next.getTick());
        }

        int tailStartX = Math.max(this.keyframes.graphArea.x, this.keyframes.toGraphX(section.getOutputEnd()));
        int tailEndX = this.keyframes.toGraphX(tailEnd);

        for (int x = tailStartX; x <= tailEndX; x++)
        {
            Object value = this.sheet.channel.interpolate((float) this.keyframes.fromGraphX(x));

            ghostLine.add(x, this.toGraphY(this.valueY(value)));
        }

        ghostLine.render(context.batcher, SolidColorLineRenderer.get(Colors.COLOR.set(Colors.setA(this.graphColor(), 0.35F))));
    }

    private void renderSectionGhosts(UIContext context, BufferBuilder builder, Matrix4f matrix, List keyframes)
    {
        for (KeyframeSection section : KeyframeLoop.sectionsForChannel(this.sheet.channel))
        {
            this.renderSectionGhosts(context, builder, matrix, keyframes, section);
        }
    }

    private void renderSectionGhosts(UIContext context, BufferBuilder builder, Matrix4f matrix, List keyframes, KeyframeSection section)
    {
        if (section.getRepeats() <= 1)
        {
            return;
        }

        float start = section.getStart();
        float duration = section.getDuration();
        int repeats = section.getRepeats();
        Keyframe first = KeyframeLoop.firstInSource(this.sheet.channel, section);
        Keyframe last = KeyframeLoop.lastInSource(this.sheet.channel, section);
        int ghost = Colors.setA(this.graphColor(), 0.35F);
        Area area = this.keyframes.graphArea;
        int yMin = area.y - IUIKeyframeGraph.CULL_PAD;
        int yMax = area.ey() + IUIKeyframeGraph.CULL_PAD;

        for (int i = 1; i < repeats; i++)
        {
            for (int j = 0; j < keyframes.size(); j++)
            {
                Keyframe frame = (Keyframe) keyframes.get(j);
                float tick = frame.getTick();

                if (tick < start || tick > start + duration)
                {
                    continue;
                }

                Object value = this.loopedValue(frame.getValue(), first, last, i);
                int x = this.keyframes.toGraphX(tick + i * duration);
                int y = this.toGraphY(this.valueY(value));

                if (y < yMin || y > yMax)
                {
                    continue;
                }

                UIKeyframeDopeSheet.renderShape(frame, context, builder, matrix, x, y, 3, ghost);
            }
        }
    }

    @Override
    public void renderTopmostKeyframes(UIContext context)
    {
        Area area = this.keyframes.graphArea;
        Matrix4f matrix = context.batcher.getMatrix();
        List keyframes = this.sheet.channel.getKeyframes();
        int rulerBottom = TimelineRulerRenderer.getRulerBottom(area);

        context.batcher.clippedColorBatch(area.x, rulerBottom, area.w, area.ey() - rulerBottom, context, VertexFormat.DrawMode.QUADS, builder ->
            this.renderGraphPointShapes(context, builder, matrix, keyframes));
    }

    @Override
    public void postRender(UIContext context)
    {
        if (this.isExitStripHovered(context))
        {
            Area area = this.keyframes.graphArea;

            KeyframeEditStrip.render(context, this.getExitStripX(), area.y, area.h, Icons.CLOSE);
        }
    }

    @Override
    public void saveState(MapType extra)
    {
        extra.putDouble("y_min", this.yAxis.getMinValue());
        extra.putDouble("y_max", this.yAxis.getMaxValue());
    }

    @Override
    public void restoreState(MapType extra)
    {
        this.yAxis.view(extra.getDouble("y_min"), extra.getDouble("y_max"));
    }
}
