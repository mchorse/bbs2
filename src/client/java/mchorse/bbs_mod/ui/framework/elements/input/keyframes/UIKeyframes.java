package mchorse.bbs_mod.ui.framework.elements.input.keyframes;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.replays.KeyframeLoop;
import mchorse.bbs_mod.film.replays.KeyframeSection;
import mchorse.bbs_mod.film.replays.KeyframeSections;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.math.Operation;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.context.UIColorContextMenu;
import mchorse.bbs_mod.ui.framework.elements.context.UIInterpolationContextMenu;
import mchorse.bbs_mod.ui.framework.elements.context.UISimpleBarContextMenu;
import mchorse.bbs_mod.ui.framework.elements.events.UITrackpadDragEndEvent;
import mchorse.bbs_mod.ui.framework.elements.events.UITrackpadDragStartEvent;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.editors.KeyframeValueEditors;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.IUIKeyframeGraph;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.KeyframeType;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.UIColorKeyframeGraph;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.UIKeyframeDopeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.UIKeyframeGraph;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.UITransformKeyframeGraph;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.preview.KeyframePreviewRenderers;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.shapes.IKeyframeShapeRenderer;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.shapes.KeyframeShapeRenderers;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.UIDraggable;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Scale;
import mchorse.bbs_mod.ui.utils.Scroll;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.TimelineSnap;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.presets.UICopyPasteController;
import mchorse.bbs_mod.ui.utils.presets.UIPresetContextMenu;
import mchorse.bbs_mod.ui.utils.renderers.TimelineRulerRenderer;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.Interpolation;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.keyframes.KeyframeShape;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFlippable;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.presets.PresetManager;
import org.lwjgl.glfw.GLFW;

import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

public class UIKeyframes extends UIElement
{
    /** Number format of the operation cursor cards: trims trailing zeros, dot decimal separator. */
    private static final DecimalFormat CARD_FORMAT = createCardFormat();

    /* Editing states */

    private boolean selecting;
    private boolean navigating;
    private boolean zoomNavigating;
    private int dragging = -1;
    private Pair<Keyframe, KeyframeType> draggingData;
    private boolean scaling;
    private float scalingAnchor;
    private float scaleFactor = 1F;
    private Map<Keyframe, Float> scaleTicks = new HashMap<>();
    private boolean single;

    private boolean stacking;
    private float stackOffset;

    private int lastX;
    private int lastY;
    private int originalX;
    private int originalY;
    private float originalT;
    private Object originalV;

    private Runnable changeCallback;

    /* Fields */

    public final Area graphArea = new Area();

    private final UIKeyframeDopeSheet dopeSheet = new UIKeyframeDopeSheet(this);
    private IUIKeyframeGraph currentGraph = this.dopeSheet;

    private final Scale xAxis = new Scale(this.graphArea, ScrollDirection.HORIZONTAL);

    private final Consumer<Keyframe> callback;
    private Consumer<Keyframe> clickCallback;
    private BooleanSupplier extraValueFlip;
    private Consumer<UIContext> backgroundRender;
    private Consumer<UIContext> rulerRender;
    private Supplier<Integer> duration;
    private Predicate<UIKeyframeSheet> highlighted;

    private SheetCache cache;

    private UICopyPasteController copyPasteController;
    private IMissingTrackPaste missingTrack;

    private UIDraggable labelResizer;
    private UIElement editorRow;
    private UIIcon interp;
    private UITrackpad tick;
    private UITrackpad forcedDuration;
    private UIIcon motionShift;
    private final MotionShiftHandles motionShiftHandles = new MotionShiftHandles(this);

    /* The keyframe hovered for the value preview tooltip, and its point's screen-space anchor */
    private Keyframe previewKeyframe;
    private final Area previewArea = new Area();
    private int labelsWidth = 120;
    private Replay replay;

    private static DecimalFormat createCardFormat()
    {
        DecimalFormat format = new DecimalFormat("#.##");

        format.setRoundingMode(RoundingMode.HALF_EVEN);
        format.setGroupingUsed(false);
        format.setDecimalFormatSymbols(new DecimalFormatSymbols(Locale.ENGLISH));

        return format;
    }

    public UIKeyframes(Consumer<Keyframe> callback)
    {
        this.callback = callback;

        this.labelResizer = new UIDraggable((context) ->
        {
            int w = context.mouseX - this.area.x;

            this.setLabelsWidth(w);
            this.resize();

            for (UIElement p = this.getParent(); p != null; p = p.getParent())
            {
                p.resize();
            }
        });
        this.labelResizer.hoverOnly().cursors(GLFW.GLFW_HRESIZE_CURSOR, GLFW.GLFW_HRESIZE_CURSOR);
        this.add(this.labelResizer);

        this.interp = new UIIcon(Icons.GRAPH, (b) -> this.openInterpolationMenu());
        this.interp.wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT);
        this.interp.tooltip(UIKeys.KEYFRAMES_CONTEXT_INTERPOLATION);

        this.tick = new UITrackpad((v) -> this.currentGraph.setTick(v.floatValue(), !this.tick.isDragging()));
        this.tick.w(50);
        this.tick.tooltip(UIKeys.KEYFRAMES_TICK);
        this.tick.getEvents().register(UITrackpadDragStartEvent.class, (e) -> this.cacheKeyframes());
        this.tick.getEvents().register(UITrackpadDragEndEvent.class, (e) -> this.submitKeyframes());

        this.forcedDuration = new UITrackpad((v) -> this.currentGraph.setDuration(v.floatValue(), !this.forcedDuration.isDragging()));
        this.forcedDuration.w(50);
        this.forcedDuration.limit(0, Float.MAX_VALUE).tooltip(UIKeys.KEYFRAMES_FORCED_DURATION);
        this.forcedDuration.getEvents().register(UITrackpadDragStartEvent.class, (e) -> this.cacheKeyframes());
        this.forcedDuration.getEvents().register(UITrackpadDragEndEvent.class, (e) -> this.submitKeyframes());

        this.motionShift = new UIIcon(Icons.DIAMOND, (b) -> this.motionShiftHandles.toggleSelected());
        this.motionShift.tooltip(UIKeys.KEYFRAMES_MOTION_SHIFT);
        this.motionShift.wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT);

        this.editorRow = UI.row(UIConstants.MARGIN, 2, UIConstants.CONTROL_HEIGHT, this.interp, this.tick, this.forcedDuration, this.motionShift);
        this.editorRow.row().resize();
        this.editorRow.relative(this).x(1F).y(0).anchorX(1F);
        this.editorRow.setVisible(false);
        this.add(this.editorRow);

        this.copyPasteController = new UICopyPasteController(PresetManager.KEYFRAMES, "_CopyKeyframes")
            .supplier(this::serializeKeyframes)
            .consumer((data, mouseX, mouseY) ->
            {
                double offset = Math.round(this.fromGraphX(mouseX));

                this.pasteKeyframes(parseKeyframes(data), (float) offset, mouseY);
            })
            .canCopy(() -> this.currentGraph.getSelected() != null);

        /* Context menu items */
        this.context((menu) ->
        {
            UIContext context = this.getContext();
            int mouseX = context.mouseX;
            int mouseY = context.mouseY;
            boolean hasSelected = this.currentGraph.getSelected() != null;
            UIIcon interpolation = new UIIcon(Icons.GRAPH, (b) -> this.openInterpolationMenu());
            UIIcon shape = new UIIcon(Icons.DIAMOND, (b) -> this.openShapeMenu());
            UIIcon color = new UIIcon(Icons.COLOR, (b) -> this.openColorMenu());

            interpolation.tooltip(UIKeys.KEYFRAMES_CONTEXT_INTERPOLATION);
            shape.tooltip(UIKeys.KEYFRAMES_CONTEXT_SHAPE);
            color.tooltip(UIKeys.KEYFRAMES_CONTEXT_COLOR);

            interpolation.setEnabled(hasSelected);
            shape.setEnabled(hasSelected);
            color.setEnabled(hasSelected);

            UISimpleBarContextMenu bar = new UISimpleBarContextMenu();

            UIPresetContextMenu.attach(bar, this.copyPasteController, mouseX, mouseY)
                .labels(UIKeys.KEYFRAMES_CONTEXT_COPY, UIKeys.KEYFRAMES_CONTEXT_PASTE);
            bar.icons(interpolation, shape, color);
            menu.custom(bar);

            if (!this.single)
            {
                if (this.isEditing())
                {
                    menu.action(Icons.CLOSE, UIKeys.KEYFRAMES_CONTEXT_EXIT_TRACK, () -> this.editSheet(null)).group(ContextGroup.VIEW.ordinal());
                }
                else
                {
                    UIKeyframeSheet sheet = this.dopeSheet.getSheet(this.getContext().mouseY);

                    if (sheet != null && canEditSheet(sheet))
                    {
                        menu.action(Icons.EDIT, UIKeys.KEYFRAMES_CONTEXT_EDIT_TRACK.format(sheet.id), () -> this.editSheet(sheet)).group(ContextGroup.VIEW.ordinal());
                    }
                }
            }

            menu.action(Icons.MAXIMIZE, UIKeys.KEYFRAMES_CONTEXT_MAXIMIZE, this::resetView).group(ContextGroup.VIEW.ordinal());

            menu.action(Icons.FULLSCREEN, UIKeys.KEYFRAMES_CONTEXT_SELECT_ALL, () -> this.currentGraph.selectAll()).group(ContextGroup.SELECT.ordinal());
            menu.action(Icons.ARROW_LEFT, UIKeys.KEYFRAMES_KEYS_SELECT_LEFT, () -> this.selectAfter(mouseX, mouseY, -1)).group(ContextGroup.SELECT.ordinal());
            menu.action(Icons.ARROW_RIGHT, UIKeys.KEYFRAMES_KEYS_SELECT_RIGHT, () -> this.selectAfter(mouseX, mouseY, 1)).group(ContextGroup.SELECT.ordinal());

            menu.action(Icons.SEARCH, UIKeys.KEYFRAMES_CONTEXT_ADJUST_VALUES, () -> this.adjustValues()).group(ContextGroup.VALUE.ordinal());
            menu.action(Icons.MINIMIZE, UIKeys.KEYFRAMES_CONTEXT_SIMPLIFY, this::simplifyKeyframes).group(ContextGroup.VALUE.ordinal());

            if (this.replay != null)
            {
                if (hasSelected)
                {
                    menu.action(Icons.REFRESH, UIKeys.KEYFRAMES_CONTEXT_SECTION_CREATE, this::createLoopSection).group(ContextGroup.LOOP.ordinal());
                }

                KeyframeSection section = this.getSectionUnderMouse(mouseX, mouseY);

                if (section != null && section.getParent() instanceof KeyframeSections host)
                {
                    menu.action(Icons.GEAR, UIKeys.KEYFRAMES_CONTEXT_SECTION_SETTINGS, () -> UIOverlay.addOverlay(this.getContext(), new UIKeyframeSectionOverlayPanel(host, section))).group(ContextGroup.LOOP.ordinal());
                    menu.action(Icons.SHIFT_FORWARD, UIKeys.KEYFRAMES_CONTEXT_SECTION_BAKE, () -> this.bakeSection(section)).group(ContextGroup.LOOP.ordinal());
                    menu.action(Icons.REMOVE, UIKeys.KEYFRAMES_CONTEXT_SECTION_REMOVE, Colors.RED, () -> BaseValue.edit(host, IValueListener.FLAG_UNMERGEABLE, list -> list.removeSection(section))).group(ContextGroup.LOOP.ordinal());
                }
            }

            if (hasSelected)
            {
                menu.action(Icons.EXCHANGE, UIKeys.KEYFRAMES_CONTEXT_FLIP, this::flipKeyframes).group(ContextGroup.TIME.ordinal());

                if (this.hasFlippableSelection())
                {
                    menu.action(Icons.CONVERT, UIKeys.FILM_FLIP_POSE_KEYFRAMES, this::flipValueKeyframes).group(ContextGroup.VALUE.ordinal());
                }

                menu.action(Icons.CONVERT, UIKeys.KEYFRAMES_CONTEXT_SPREAD, this::spreadKeyframes).group(ContextGroup.TIME.ordinal());
                menu.action(Icons.OUTLINE_SPHERE, UIKeys.KEYFRAMES_CONTEXT_ROUND, () ->
                {
                    for (UIKeyframeSheet sheet : this.getGraph().getSheets())
                    {
                        List<Keyframe> selected = sheet.selection.getSelected();

                        if (selected.isEmpty())
                        {
                            continue;
                        }

                        sheet.channel.preNotify();

                        for (Keyframe kf : selected)
                        {
                            kf.setTick(Math.round(kf.getTick()), false);
                        }

                        sheet.channel.postNotify();
                    }
                }).group(ContextGroup.TIME.ordinal());

                menu.action(Icons.REMOVE, UIKeys.KEYFRAMES_CONTEXT_REMOVE, Colors.RED, () -> this.currentGraph.removeSelected()).group(ContextGroup.REMOVE.ordinal());
            }
        });

        /* Keys */
        IKey category = UIKeys.KEYFRAMES_KEYS_CATEGORY;
        Supplier<Boolean> canModify = () -> !this.scaling;

        this.keys().register(Keys.KEYFRAMES_MAXIMIZE, this::resetView).inside().category(category);
        this.keys().register(Keys.KEYFRAMES_SELECT_ALL, () -> this.currentGraph.selectAll()).inside().category(category).active(canModify);
        this.keys().register(Keys.KEYFRAMES_DESELECT, () -> this.currentGraph.clearSelection()).inside().category(category).active(canModify);
        this.keys().register(Keys.KEYFRAMES_SELECT_TRACK, this::selectAllOnTrackUnderCursor).inside().category(category).active(canModify);
        this.keys().register(Keys.KEYFRAMES_SELECT_TRACK_LEFT, () -> this.selectTrackSideUnderCursor(-1)).inside().category(category).active(canModify);
        this.keys().register(Keys.KEYFRAMES_SELECT_TRACK_RIGHT, () -> this.selectTrackSideUnderCursor(1)).inside().category(category).active(canModify);
        this.keys().register(Keys.COPY, () ->
        {
            if (this.copyPasteController.copy()) UIUtils.playClick();
        }).inside().category(category);
        this.keys().register(Keys.CUT, this::cutKeyframes).inside().category(category).active(canModify);
        this.keys().register(Keys.PASTE, () ->
        {
            UIContext context = this.getContext();

            if (this.copyPasteController.paste(context.mouseX, context.mouseY)) UIUtils.playClick();
        }).inside().category(category).active(canModify);
        this.keys().register(Keys.PRESETS, () ->
        {
            UIContext context = this.getContext();

            if (this.copyPasteController.canPreviewPresets())
            {
                this.copyPasteController.openPresets(context, context.mouseX, context.mouseY);
                UIUtils.playClick();
            }
        }).category(category).active(canModify);
        this.keys().register(Keys.DELETE, () -> this.currentGraph.removeSelected()).inside().category(category).active(canModify);
        this.keys().register(Keys.KEYFRAMES_SELECT_LEFT, () ->
        {
            UIContext context = this.getContext();

            this.selectAfter(context.mouseX, context.mouseY, -1);
        }).category(category).active(canModify);
        this.keys().register(Keys.KEYFRAMES_SELECT_RIGHT, () ->
        {
            UIContext context = this.getContext();

            this.selectAfter(context.mouseX, context.mouseY, 1);
        }).category(category).active(canModify);
        this.keys().register(Keys.KEYFRAMES_SELECT_SAME, this::selectSame).inside().category(category).active(canModify);
        this.keys().register(Keys.KEYFRAMES_SCALE_TIME, this::scaleTime).inside().category(category);
        this.keys().register(Keys.KEYFRAMES_STACK_KEYFRAMES, () -> this.stackKeyframes(false)).inside().category(category);
        this.keys().register(Keys.KEYFRAMES_SELECT_PREV, () -> this.selectNextKeyframe(-1)).category(category);
        this.keys().register(Keys.KEYFRAMES_SELECT_NEXT, () -> this.selectNextKeyframe(1)).category(category);
        this.keys().register(Keys.KEYFRAMES_SPREAD, this::spreadKeyframes).category(category);
        this.keys().register(Keys.KEYFRAMES_FLIP, this::flipKeyframes).category(category).active(canModify);
        this.keys().register(Keys.KEYFRAMES_FLIP_POSE, this::flipValueKeyframes).category(category).active(canModify);
        this.keys().register(Keys.KEYFRAMES_SHIFT, this::shiftToCursor).inside().category(category).active(canModify);
        this.keys().register(Keys.KEYFRAMES_ADJUST_VALUES, this::adjustValues).category(category);
        this.keys().register(Keys.KEYFRAMES_INTERP, this::openInterpolationMenu).inside().category(category).active(canModify);
        this.keys().register(Keys.KEYFRAMES_MOTION_SHIFT, this.motionShiftHandles::toggleSelected).inside().category(category).active(canModify);
    }

    /**
     * Change the interpolation of the selected keyframes: seed the picker with the
     * last selected keyframe's interpolation and apply the choice to the whole
     * selection. The keyframe value panels host the same picker on their graph icon;
     * this makes it reachable straight from the timeline too.
     */
    private void openInterpolationMenu()
    {
        Keyframe keyframe = this.currentGraph.getSelected();

        if (keyframe == null)
        {
            return;
        }

        Interpolation interp = keyframe.getInterpolation();
        UIInterpolationContextMenu menu = new UIInterpolationContextMenu(interp);

        this.getContext().replaceContextMenu(menu.callback(() -> this.currentGraph.setInterpolation(interp)));
    }

    /**
     * Change the shape of the selected keyframes: an inline menu of every keyframe
     * shape, each applied to the whole selection. Purely cosmetic (color-coding the
     * dope sheet), like {@link #openColorMenu()}.
     */
    private void openShapeMenu()
    {
        Keyframe selected = this.currentGraph.getSelected();

        if (selected == null)
        {
            return;
        }

        KeyframeShape current = selected.getShape();

        this.getContext().replaceContextMenu((menu) ->
        {
            for (KeyframeShape shape : KeyframeShape.values())
            {
                IKeyframeShapeRenderer renderer = KeyframeShapeRenderers.SHAPES.get(shape);

                if (renderer != null)
                {
                    /* Highlight the shape the picked keyframe already uses */
                    menu.action(renderer.getIcon(), renderer.getLabel(), shape == current, () -> this.applyToSelected((keyframe) -> keyframe.setShape(shape)));
                }
            }
        });
    }

    /**
     * Change the color of the selected keyframes through an inline swatch grid (no
     * overlay panel); the reset swatch clears the override back to the track color.
     */
    private void openColorMenu()
    {
        Keyframe selected = this.currentGraph.getSelected();

        if (selected == null)
        {
            return;
        }

        /* Seed the free-form picker with the keyframe's current color (else white) */
        Color current = selected.getColor();
        int initial = current != null ? current.getRGBColor() : Colors.WHITE;

        this.getContext().replaceContextMenu(new UIColorContextMenu(UIColorContextMenu.PRESETS, initial,
            (color) -> this.applyToSelected((keyframe) -> keyframe.setColor(color == null ? null : color.copy()))));
    }

    /** Apply a mutation to every selected keyframe across all sheets, notifying each touched channel. */
    private void applyToSelected(Consumer<Keyframe> action)
    {
        for (UIKeyframeSheet sheet : this.getGraph().getSheets())
        {
            List<Keyframe> selected = sheet.selection.getSelected();

            if (selected.isEmpty())
            {
                continue;
            }

            sheet.channel.preNotify();

            for (Keyframe keyframe : selected)
            {
                action.accept(keyframe);
            }

            sheet.channel.postNotify();
        }
    }

    /**
     * Open the quick value editor of the double-clicked keyframe. Every edit goes to all
     * selected keyframes of the same type: numbers and shape keys shift by the edit's
     * difference, booleans invert, other values are replaced.
     */
    private void openValueEditor(Keyframe keyframe)
    {
        UIKeyframeSheet sheet = this.currentGraph.getSheet(keyframe);

        if (sheet == null || !KeyframeValueEditors.has(sheet.channel.getFactory()))
        {
            return;
        }

        KeyframeValueEditors.open(this.getContext(), sheet, keyframe.getValue(), (value) -> this.setSelectedValue(keyframe, value));
    }

    private void setSelectedValue(Keyframe keyframe, Object value)
    {
        List<UIKeyframeSheet> sheets = this.getValueSheets(keyframe.getFactory());

        for (UIKeyframeSheet sheet : sheets)
        {
            sheet.channel.preNotify();
        }

        this.currentGraph.setValue(keyframe, value, false);

        for (UIKeyframeSheet sheet : sheets)
        {
            sheet.channel.postNotify();
        }
    }

    private List<UIKeyframeSheet> getValueSheets(IKeyframeFactory factory)
    {
        List<UIKeyframeSheet> sheets = new ArrayList<>();

        for (UIKeyframeSheet sheet : this.currentGraph.getSheets())
        {
            if (sheet.channel.getFactory() == factory && !sheet.selection.getSelected().isEmpty())
            {
                sheets.add(sheet);
            }
        }

        return sheets;
    }

    public void setLabelsWidth(int labelsWidth)
    {
        this.labelsWidth = MathUtils.clamp(labelsWidth, 40, 400);
    }

    public int getLabelWidth()
    {
        return this.labelsWidth;
    }

    public UIKeyframes single()
    {
        this.single = true;

        return this;
    }

    /**
     * A single-sheet editor: it opens straight onto one track's curve, so there is
     * no dope sheet behind it to exit back to.
     */
    public boolean isSingle()
    {
        return this.single;
    }

    private void adjustValues()
    {
        this.getContext().replaceContextMenu((menu2) ->
        {
            menu2.autoKeys();
            menu2.action(Icons.ARROW_LEFT, UIKeys.KEYFRAMES_CONTEXT_ADJUST_VALUES_LEFT, () -> this.adjustValues(false));
            menu2.action(Icons.ARROW_RIGHT, UIKeys.KEYFRAMES_CONTEXT_ADJUST_VALUES_RIGHT, () -> this.adjustValues(true));
        });
    }

    private void adjustValues(boolean last)
    {
        for (UIKeyframeSheet sheet : this.getGraph().getSheets())
        {
            List<Keyframe> selected = sheet.selection.getSelected();
            IKeyframeFactory factory = sheet.channel.getFactory();

            if (selected.size() < 2 || !KeyframeFactories.isNumeric(factory))
            {
                continue;
            }

            sheet.channel.preNotify();

            int index = last ? selected.size() - 1 : 0;
            int previous = last ? selected.size() - 2 : 1;

            Keyframe kf = selected.get(index);
            Keyframe prevKf = selected.get(previous);

            double difference = factory.getY(kf.getValue()) - factory.getY(prevKf.getValue());

            selected.remove(index);

            for (Keyframe keyframe : selected)
            {
                keyframe.setValue(factory.yToValue(factory.getY(keyframe.getValue()) + difference));
            }

            sheet.channel.postNotify();
        }
    }

    public UIKeyframes changed(Runnable runnable)
    {
        this.changeCallback = runnable;

        return this;
    }

    public void triggerChange()
    {
        this.refreshEditorRow();

        if (this.changeCallback != null)
        {
            this.changeCallback.run();
        }
    }

    public UIKeyframeDopeSheet getDopeSheet()
    {
        return this.dopeSheet;
    }

    public UIKeyframes replay(Replay replay)
    {
        this.replay = replay;

        return this;
    }

    public Replay getReplay()
    {
        return this.replay;
    }

    public KeyframeSection getSectionUnderMouse(int mouseX, int mouseY)
    {
        UIKeyframeSheet sheet = this.currentGraph.getSheet(mouseY);

        if (sheet == null)
        {
            return null;
        }

        return KeyframeLoop.findSection(sheet.channel, (float) this.fromGraphX(mouseX));
    }

    private void bakeSection(KeyframeSection section)
    {
        UIToggle onlyLast = new UIToggle(UIKeys.KEYFRAMES_SECTION_ONLY_LAST, false, null);
        UIConfirmOverlayPanel panel = new UIConfirmOverlayPanel(UIKeys.KEYFRAMES_CONTEXT_SECTION_BAKE, UIKeys.KEYFRAMES_SECTION_BAKE_DESCRIPTION, (confirm) ->
        {
            if (confirm)
            {
                KeyframeLoop.bake(section, onlyLast.getValue());
            }
        });

        onlyLast.tooltip(UIKeys.KEYFRAMES_SECTION_ONLY_LAST_TOOLTIP);
        onlyLast.relative(panel.confirm).y(-1F, -5).w(1F);
        panel.confirm.w(1F, -10);
        panel.content.add(onlyLast);

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private void createLoopSection()
    {
        Map<KeyframeSections, Set<String>> hosts = new LinkedHashMap<>();
        Map<KeyframeSections, float[]> ranges = new HashMap<>();

        for (UIKeyframeSheet sheet : this.currentGraph.getSheets())
        {
            List<Keyframe> selected = sheet.selection.getSelected();

            if (selected.isEmpty())
            {
                continue;
            }

            KeyframeSections host = KeyframeLoop.sectionsOf(sheet.channel);

            if (host == null)
            {
                continue;
            }

            hosts.computeIfAbsent(host, (k) -> new HashSet<>()).add(sheet.id);

            float[] range = ranges.computeIfAbsent(host, (k) -> new float[]{Float.MAX_VALUE, -Float.MAX_VALUE});

            for (Keyframe keyframe : selected)
            {
                range[0] = Math.min(range[0], keyframe.getTick());
                range[1] = Math.max(range[1], keyframe.getTick());
            }
        }

        for (Map.Entry<KeyframeSections, Set<String>> entry : hosts.entrySet())
        {
            KeyframeSections host = entry.getKey();
            float[] range = ranges.get(host);

            if (range[1] <= range[0])
            {
                continue;
            }

            KeyframeSection section = new KeyframeSection("");

            section.start.set(range[0]);
            section.duration.set(range[1] - range[0]);
            section.channels.set(entry.getValue());
            section.repeats.set(Math.min(2, section.maxRepeats(host)));

            if (KeyframeLoop.overlaps(host, section))
            {
                continue;
            }

            BaseValue.edit(host, IValueListener.FLAG_UNMERGEABLE, (list) ->
            {
                list.add(section);
                list.sync();
            });
        }
    }

    private void selectAllOnTrackUnderCursor()
    {
        UIContext context = this.getContext();
        UIKeyframeSheet sheet = this.currentGraph.getSheet(context.mouseY);

        if (sheet != null)
        {
            this.currentGraph.clearSelection();
            sheet.selection.all();
            this.currentGraph.pickSelected();
        }
        else
        {
            /* On a group's header row the "track" is the whole group */
            UIKeyframeGroup group = this.currentGraph.getGroup(context.mouseY);

            if (group != null)
            {
                this.currentGraph.clearSelection();
                group.selectAll();
                this.currentGraph.pickSelected();
            }
        }
    }

    /**
     * Like {@link #selectAllOnTrackUnderCursor()} but only keyframes on one side of the cursor time
     * (same behavior as Ctrl+, / Ctrl+. but scoped to the track under the mouse).
     */
    private void selectTrackSideUnderCursor(int direction)
    {
        UIContext context = this.getContext();
        UIKeyframeSheet sheet = this.currentGraph.getSheet(context.mouseY);
        float tick = (float) this.fromGraphX(context.mouseX);

        if (sheet != null)
        {
            this.currentGraph.clearSelection();
            sheet.selection.after(tick, direction);
            this.currentGraph.pickSelected();
        }
        else
        {
            /* On a group's header row the "track" is the whole group */
            UIKeyframeGroup group = this.currentGraph.getGroup(context.mouseY);

            if (group != null)
            {
                this.currentGraph.clearSelection();
                group.selectAfter(tick, direction);
                this.currentGraph.pickSelected();
            }
        }
    }

    protected void selectNextKeyframe(int direction)
    {
        IUIKeyframeGraph graph = this.getGraph();
        Keyframe keyframe = graph.getSelected();

        if (keyframe == null)
        {
            UIContext context = this.getContext();
            UIKeyframeSheet sheet = this.getGraph().getSheet(context.mouseY);

            if (sheet != null)
            {
                float ticks = (float) this.fromGraphX(context.mouseX);
                /* findSegment already returns a fully set-up segment */
                KeyframeSegment segment = sheet.channel.findSegment(ticks);

                if (segment != null)
                {
                    keyframe = direction < 0 ? segment.a : segment.b;

                    graph.clearSelection();
                    graph.selectKeyframe(keyframe);

                    return;
                }
            }
        }

        if (keyframe != null)
        {
            KeyframeChannel channel = (KeyframeChannel) keyframe.getParent();
            int existingIndex = channel.getKeyframes().indexOf(keyframe);
            int index = MathUtils.cycler(existingIndex + direction, channel.getAll());
            Keyframe nextKeyframe = channel.get(index);

            graph.clearSelection();
            graph.selectKeyframe(nextKeyframe);
        }
    }

    private void selectAfter(int mouseX, int mouseY, int direction)
    {
        float tick = (float) this.fromGraphX(mouseX);

        if (!Window.isShiftPressed())
        {
            this.currentGraph.selectAfter(tick, direction);
        }
        else
        {
            UIKeyframeSheet sheet = this.currentGraph.getSheet(mouseY);

            if (sheet != null)
            {
                sheet.selection.after(tick, direction);
                this.currentGraph.pickSelected();
            }
            else
            {
                /* On a group's header row the shift variant scopes to the whole group */
                UIKeyframeGroup group = this.currentGraph.getGroup(mouseY);

                if (group != null)
                {
                    group.selectAfter(tick, direction);
                    this.currentGraph.pickSelected();
                }
            }
        }
    }

    private void selectSame()
    {
        UIContext context = this.getContext();
        Pair<Keyframe, KeyframeType> keyframe = this.currentGraph.findKeyframe(context.mouseX, context.mouseY);

        if (keyframe != null)
        {
            if (!Window.isShiftPressed())
            {
                this.currentGraph.clearSelection();
            }

            for (UIKeyframeSheet sheet : this.currentGraph.getSheets())
            {
                List<Keyframe> list = sheet.channel.getList();

                for (int i = 0; i < list.size(); i++)
                {
                    Keyframe kf = list.get(i);

                    if (kf.getFactory().compare(keyframe.a.getValue(), kf.getValue()))
                    {
                        sheet.selection.add(i);
                    }
                }
            }

            this.currentGraph.pickSelected();
        }
    }

    private void scaleTime()
    {
        if (this.scaling)
        {
            this.scaling = false;

            return;
        }

        UIContext context = this.getContext();

        this.scaling = true;
        this.scaleFactor = 1F;
        this.scaleTicks.clear();
        this.scalingAnchor = Integer.MAX_VALUE;
        this.originalX = context.mouseX;
        this.originalY = context.mouseY;

        for (UIKeyframeSheet sheet : this.currentGraph.getSheets())
        {
            for (Keyframe keyframe : sheet.selection.getSelected())
            {
                this.scaleTicks.put(keyframe, keyframe.getTick());
                this.scalingAnchor = Math.min(this.scalingAnchor, keyframe.getTick());
            }
        }
    }

    private void stackKeyframes(boolean cancel)
    {
        if (this.stacking)
        {
            this.stacking = false;

            if (!cancel)
            {
                UIContext context = this.getContext();
                List<UIKeyframeSheet> sheets = new ArrayList<>();
                float currentTick = (float) this.fromGraphX(context.mouseX);

                for (UIKeyframeSheet sheet : this.getGraph().getSheets())
                {
                    if (sheet.selection.hasAny())
                    {
                        sheets.add(sheet);
                    }
                }

                for (UIKeyframeSheet current : sheets)
                {
                    List<Keyframe> selected = current.selection.getSelected();
                    float mMin = Integer.MAX_VALUE;
                    float mMax = Integer.MIN_VALUE;

                    for (Keyframe keyframe : selected)
                    {
                        mMin = Math.min(keyframe.getTick(), mMin);
                        mMax = Math.max(keyframe.getTick(), mMax);
                    }

                    float length = mMax - mMin + this.getStackOffset();
                    int times = (int) Math.max(1, Math.ceil((currentTick - mMax) / length));
                    float x = 0;

                    current.selection.clear();

                    for (int i = 0; i < times; i++)
                    {
                        for (Keyframe keyframe : selected)
                        {
                            float tick = mMax + this.getStackOffset() + (keyframe.getTick() - mMin) + x;

                            if (KeyframeLoop.isGhostTick(current.channel, tick))
                            {
                                continue;
                            }

                            int index = current.channel.insert(tick, keyframe.getFactory().copy(keyframe.getValue()));
                            Keyframe kf = current.channel.get(index);
                            
                            kf.copy(keyframe);
                            kf.setTick(tick);
                            current.selection.add(index);
                        }

                        x += length;
                    }
                }
            }

            return;
        }

        this.stacking = true;
        this.stackOffset = 1;
    }

    public boolean isStacking()
    {
        return this.stacking;
    }

    public float getStackOffset()
    {
        return this.stackOffset;
    }

    /**
     * Flip (mirror in time) currently selected keyframes around a pivot that is shared
     * across every track. The pivot is the center of the selection's global tick range,
     * so the flip preserves the timing relationships between tracks instead of mirroring
     * each track around its own local center.
     */
    private void flipKeyframes()
    {
        /* Find the global tick range of the selection across all tracks */
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;

        for (UIKeyframeSheet sheet : this.getGraph().getSheets())
        {
            for (Keyframe keyframe : sheet.selection.getSelected())
            {
                min = Math.min(min, keyframe.getTick());
                max = Math.max(max, keyframe.getTick());
            }
        }

        if (min > max)
        {
            return;
        }

        float pivot = min + max;

        for (UIKeyframeSheet sheet : this.getGraph().getSheets())
        {
            if (!sheet.selection.hasAny())
            {
                continue;
            }

            sheet.channel.preNotify();

            for (Keyframe keyframe : sheet.selection.getSelected())
            {
                keyframe.setTick(pivot - keyframe.getTick(), false);
            }

            sheet.channel.postNotify();

            /* Re-sort the channel (the flip reverses the order) and re-sync the selection indices */
            sheet.sort();
        }

        this.getGraph().pickSelected();
    }

    /**
     * Invert the selected keyframes' values in place through {@link IKeyframeFlippable}.
     * Pose pairing is supplied by {@link #extraValueFlip} when the film replay editor
     * is hosting this view.
     */
    public void flipValueKeyframes()
    {
        boolean any = this.flipFlippableKeyframeValues();

        if (this.extraValueFlip != null)
        {
            any |= this.extraValueFlip.getAsBoolean();
        }

        if (any)
        {
            UIUtils.playClick();
        }
    }

    public boolean hasFlippableSelection()
    {
        for (UIKeyframeSheet sheet : this.getGraph().getSheets())
        {
            if (sheet.isBoneTrack || !sheet.selection.hasAny())
            {
                continue;
            }

            if (sheet.channel.getFactory() instanceof IKeyframeFlippable)
            {
                return true;
            }
        }

        return false;
    }

    private boolean flipFlippableKeyframeValues()
    {
        boolean any = false;

        for (UIKeyframeSheet sheet : this.getGraph().getSheets())
        {
            if (sheet.isBoneTrack || !(sheet.channel.getFactory() instanceof IKeyframeFlippable flippable) || !sheet.selection.hasAny())
            {
                continue;
            }

            sheet.channel.preNotify();

            for (Keyframe keyframe : sheet.selection.getSelected())
            {
                flippable.flip(keyframe);
            }

            sheet.channel.postNotify();
            any = true;
        }

        return any;
    }

    /**
     * Slide the selection along the timeline until its earliest keyframe sits on the playhead,
     * the keyframe counterpart of the clip timeline's Shift+S. The offset is measured once over
     * every track and applied to all of them, so a selection spanning several tracks keeps its
     * shape instead of collapsing each track onto the cursor.
     */
    private void shiftToCursor()
    {
        float min = Float.MAX_VALUE;

        for (UIKeyframeSheet sheet : this.getGraph().getSheets())
        {
            for (Keyframe keyframe : sheet.selection.getSelected())
            {
                min = Math.min(min, keyframe.getTick());
            }
        }

        /* Nothing selected, or the selection already starts on the playhead */
        if (min == Float.MAX_VALUE || min == this.getTick())
        {
            return;
        }

        float diff = this.getTick() - min;

        for (UIKeyframeSheet sheet : this.getGraph().getSheets())
        {
            if (!sheet.selection.hasAny())
            {
                continue;
            }

            sheet.channel.preNotify();
            sheet.setTickBy(diff, false);
            sheet.channel.postNotify();

            /* The shift carries keyframes past unselected ones, so re-sort and re-sync the indices */
            sheet.sort();
        }

        this.getGraph().pickSelected();
    }

    private void spreadKeyframes()
    {
        for (UIKeyframeSheet sheet : this.getGraph().getSheets())
        {
            List<Keyframe> selected = sheet.selection.getSelected();

            if (selected.isEmpty())
            {
                continue;
            }

            int min = Integer.MAX_VALUE;
            int max = Integer.MIN_VALUE;

            for (Keyframe keyframe : selected)
            {
                int index = sheet.channel.getKeyframes().indexOf(keyframe);

                min = Math.min(min, index);
                max = Math.max(max, index);
            }

            Keyframe minKf = sheet.channel.get(min);
            Keyframe maxKf = sheet.channel.get(max);
            int count = max - min;
            float distance = (maxKf.getTick() - minKf.getTick()) / count;

            sheet.channel.preNotify();

            for (int i = 1; i < count; i++)
            {
                int index = i + min;
                Keyframe kf = sheet.channel.get(index);

                kf.setTick(minKf.getTick() + i * distance);
            }

            sheet.channel.postNotify();

            sheet.selection.clear();

            for (int i = min; i <= max; i++)
            {
                sheet.selection.add(i);
            }
        }

        this.getGraph().pickSelected();
    }

    private void simplifyKeyframes()
    {
        for (UIKeyframeSheet sheet : this.getGraph().getSheets())
        {
            sheet.channel.simplify();
        }
    }

    /* Sheet editing */

    public boolean isEditing()
    {
        return this.currentGraph != this.dopeSheet;
    }

    /**
     * Whether a track can be opened in the vertical graph editor: scalar tracks
     * get the plain graph, transform and color tracks the per-component one.
     */
    public static boolean canEditSheet(UIKeyframeSheet sheet)
    {
        IKeyframeFactory factory = sheet.channel.getFactory();

        return KeyframeFactories.isNumeric(factory) || KeyframeFactories.isTransform(factory) || KeyframeFactories.isColor(factory);
    }

    public void editSheet(UIKeyframeSheet sheet)
    {
        if (sheet == null)
        {
            this.currentGraph = this.dopeSheet;
        }
        else
        {
            this.dopeSheet.clearSelection();
            this.dopeSheet.pickSelected();

            IKeyframeFactory factory = sheet.channel.getFactory();

            if (KeyframeFactories.isTransform(factory))
            {
                this.currentGraph = new UITransformKeyframeGraph(this, sheet);
            }
            else if (KeyframeFactories.isColor(factory))
            {
                this.currentGraph = new UIColorKeyframeGraph(this, sheet);
            }
            else
            {
                this.currentGraph = new UIKeyframeGraph(this, sheet);
            }

            this.resetView();
        }

        this.resize();
    }

    /* Caching keyframes */

    public void cacheKeyframes()
    {
        this.cache = new SheetCache(this.currentGraph.getSheets());
    }

    public void submitKeyframes()
    {
        /* Cache selection indices */
        Map<UIKeyframeSheet, Pair<List<Integer>, List<Integer>>> selection = new HashMap<>();

        for (UIKeyframeSheet sheet : this.currentGraph.getSheets())
        {
            List<Integer> last = sheet.sort();

            selection.put(sheet, new Pair<>(last, new ArrayList<>(sheet.selection.getIndices())));
        }

        /* Apply the data in order and submit to pre-/post-handlers */
        SheetCache cache = new SheetCache(this.currentGraph.getSheets());

        for (Pair<BaseType, UIKeyframeSheet> pair : this.cache.data)
        {
            pair.b.channel.fromData(pair.a);
            pair.b.selection.clear();
            pair.b.selection.addAll(selection.get(pair.b).a);
            pair.b.channel.preNotify(IValueListener.FLAG_UNMERGEABLE);
        }

        for (Pair<BaseType, UIKeyframeSheet> pair : cache.data)
        {
            pair.b.channel.fromData(pair.a);
            pair.b.selection.clear();
            pair.b.selection.addAll(selection.get(pair.b).b);
            pair.b.channel.postNotify(IValueListener.FLAG_UNMERGEABLE);
        }

        this.cache = null;
    }

    /* Copy-pasting */

    /**
     * Parses keyframe data from the given map structure into a map of keyframes corresponding to their keys.
     *
     * @param data the map data containing keyframe information. Each key in the map represents
     *             a collection of keyframe data, where the associated value contains type and keyframe details.
     *             If null, the method returns an empty map.
     * @return a map where each key corresponds to a collection of parsed {@link PastedKeyframes}.
     *         If no keyframe data is provided or the input is null, an empty map is returned.
     */
    public static Map<String, PastedKeyframes> parseKeyframes(MapType data)
    {
        if (data == null)
        {
            return Collections.emptyMap();
        }

        Map<String, PastedKeyframes> temp = new HashMap<>();

        for (String key : data.keys())
        {
            MapType map = data.getMap(key);
            ListType list = map.getList("keyframes");
            String type = map.getString("type");
            IKeyframeFactory serializer = KeyframeFactories.FACTORIES.get(type);

            if (serializer == null)
            {
                KeyframeFactories.LOGGER.warn("Ignored pasted keyframes for \"{}\": unknown factory type \"{}\"", key, type);

                continue;
            }

            for (int i = 0, c = list.size(); i < c; i++)
            {
                PastedKeyframes pastedKeyframes = temp.computeIfAbsent(key, k -> new PastedKeyframes(serializer));
                Keyframe keyframe = new Keyframe("", serializer);

                keyframe.fromData(list.getMap(i));
                pastedKeyframes.keyframes.add(keyframe);
            }
        }

        /* Parsed outside a channel, so the channel-load post-pass (legacy euler
         * continuity across neighbors) runs here instead */
        for (PastedKeyframes pastedKeyframes : temp.values())
        {
            if (pastedKeyframes.factory != null)
            {
                pastedKeyframes.factory.processKeyframes(pastedKeyframes.keyframes);
            }
        }

        return temp;
    }

    private void cutKeyframes()
    {
        if (this.currentGraph.getSelected() != null && this.copyPasteController.copy())
        {
            this.currentGraph.removeSelected();
            UIUtils.playClick();
        }
    }

    private MapType serializeKeyframes()
    {
        return serializeKeyframes(this.currentGraph.getSheets());
    }

    /**
     * Serialize the selected keyframes of the given sheets into the clipboard format
     * {@link #parseKeyframes(MapType)} reads back (one entry per sheet id).
     */
    public static MapType serializeKeyframes(List<UIKeyframeSheet> sheets)
    {
        MapType keyframes = new MapType();

        for (UIKeyframeSheet property : sheets)
        {
            List<Keyframe> selected = property.selection.getSelected();

            if (selected.isEmpty())
            {
                continue;
            }

            MapType data = new MapType();
            ListType list = new ListType();

            data.putString("type", CollectionUtils.getKey(KeyframeFactories.FACTORIES, property.channel.getFactory()));
            data.put("keyframes", list);

            for (Keyframe keyframe : selected)
            {
                list.add(keyframe.toData());
            }

            if (!list.isEmpty())
            {
                keyframes.put(property.id, data);
            }
        }

        return keyframes;
    }

    /**
     * Paste copied keyframes to clipboard
     */
    protected void pasteKeyframes(Map<String, PastedKeyframes> keyframes, float offset, int mouseY)
    {
        List<UIKeyframeSheet> sheets = this.currentGraph.getSheets();

        this.currentGraph.clearSelection();

        /* With no rows at all there's nothing to drop a single track onto, so it
         * takes the multi-track route and gets a track of its own instead */
        if (keyframes.size() == 1 && !sheets.isEmpty())
        {
            String key = keyframes.keySet().iterator().next();
            UIKeyframeSheet current = this.currentGraph.getSheet(mouseY);

            if (current == null)
            {
                /* Not over a track row (e.g. a group's summary row): prefer the sheet the
                 * keyframes came from over blindly falling back to the first sheet */
                current = this.currentGraph.getSheet(key);
            }

            if (current == null)
            {
                current = sheets.get(0);
            }

            pasteKeyframesTo(current, keyframes.get(key), offset);
        }
        else
        {
            pasteAllKeyframes(sheets, keyframes, offset, this.missingTrack);
        }

        this.currentGraph.pickSelected();
    }

    /**
     * Paste multi-track clipboard data onto the sheets whose ids match, keeping the
     * tracks' relative timing: the earliest pasted keyframe lands at {@code offset}
     * and everything else keeps its distance to it.
     */
    public static void pasteAllKeyframes(List<UIKeyframeSheet> sheets, Map<String, PastedKeyframes> keyframes, float offset)
    {
        pasteAllKeyframes(sheets, keyframes, offset, null);
    }

    /**
     * Tracks that no sheet matches are handed to {@code missingTrack} (when
     * given), so an editor whose tracks are created on demand can take them in
     * rather than drop them.
     */
    public static void pasteAllKeyframes(List<UIKeyframeSheet> sheets, Map<String, PastedKeyframes> keyframes, float offset, IMissingTrackPaste missingTrack)
    {
        float min = Float.MAX_VALUE;

        for (Map.Entry<String, PastedKeyframes> entry : keyframes.entrySet())
        {
            if (entry.getValue().keyframes.isEmpty())
            {
                continue;
            }

            entry.getValue().keyframes.sort((a, b) -> Float.compare(a.getTick(), b.getTick()));

            min = Math.min(min, entry.getValue().keyframes.get(0).getTick());
        }

        for (Map.Entry<String, PastedKeyframes> entry : keyframes.entrySet())
        {
            float entryMin = entry.getValue().keyframes.get(0).getTick();
            float d = min == Float.MAX_VALUE ? 0F : entryMin - min;
            boolean pasted = false;

            for (UIKeyframeSheet property : sheets)
            {
                if (!property.id.equals(entry.getKey()))
                {
                    continue;
                }

                pasteKeyframesTo(property, entry.getValue(), offset + d);

                pasted = true;
            }

            if (!pasted && missingTrack != null)
            {
                missingTrack.paste(entry.getKey(), entry.getValue(), offset + d);
            }
        }
    }

    /**
     * Insert the pasted keyframes into the channel, the earliest landing at
     * {@code offset} and the rest keeping their distance to it. Mismatched
     * factories insert nothing.
     */
    public static List<Keyframe> pasteKeyframesTo(KeyframeChannel channel, PastedKeyframes pastedKeyframes, float offset)
    {
        List<Keyframe> pasted = new ArrayList<>();

        if (channel.getFactory() != pastedKeyframes.factory)
        {
            return pasted;
        }

        float firstX = pastedKeyframes.keyframes.get(0).getTick();

        for (Keyframe keyframe : pastedKeyframes.keyframes)
        {
            keyframe.setTick(keyframe.getTick() - firstX + offset);

            if (KeyframeLoop.isGhostTick(channel, keyframe.getTick()))
            {
                continue;
            }

            int index = channel.insert(keyframe.getTick(), keyframe.getValue());
            Keyframe inserted = channel.get(index);

            inserted.copy(keyframe);
            pasted.add(inserted);
        }

        return pasted;
    }

    public static void pasteKeyframesTo(UIKeyframeSheet sheet, PastedKeyframes pastedKeyframes, float offset)
    {
        for (Keyframe select : pasteKeyframesTo(sheet.channel, pastedKeyframes, offset))
        {
            sheet.selection.add(sheet.channel.getKeyframes().indexOf(select));
        }
    }

    /* Getters & setters */

    public UIKeyframes missingTrack(IMissingTrackPaste missingTrack)
    {
        this.missingTrack = missingTrack;

        return this;
    }

    public UIKeyframes backgroundRenderer(Consumer<UIContext> backgroundRender)
    {
        this.backgroundRender = backgroundRender;

        return this;
    }

    public UIKeyframes rulerRenderer(Consumer<UIContext> rulerRender)
    {
        this.rulerRender = rulerRender;

        return this;
    }

    public UIKeyframes duration(Supplier<Integer> duration)
    {
        this.duration = duration;

        return this;
    }

    public IUIKeyframeGraph getGraph()
    {
        return this.currentGraph;
    }

    public Scale getXAxis()
    {
        return this.xAxis;
    }

    public int getDuration()
    {
        return this.duration == null ? 0 : this.duration.get();
    }

    public float getTick()
    {
        return (float) this.fromGraphX(this.getContext().mouseX);
    }

    public boolean isSelecting()
    {
        return this.selecting;
    }

    public boolean isNavigating()
    {
        return this.navigating;
    }

    /**
     * Ctrl was held at the middle press: the drag zooms around the press point instead of panning.
     */
    public boolean isZoomNavigating()
    {
        return this.navigating && this.zoomNavigating;
    }

    /**
     * Follow a middle drag along the time axis: pan with the cursor, or zoom with Ctrl (right zooms in).
     */
    public void navigateTime(int dx)
    {
        if (this.zoomNavigating)
        {
            this.zoomByDrag(this.xAxis, dx);
        }
        else
        {
            this.xAxis.setShift(this.xAxis.getShift() - dx / this.xAxis.getZoom());
        }
    }

    /**
     * Zoom an axis by a drag of the given pixels, around the point where the middle press began.
     */
    public void zoomByDrag(Scale scale, double pixels)
    {
        scale.zoomByDrag(scale.direction == ScrollDirection.HORIZONTAL ? this.originalX : this.originalY, pixels);
    }

    /**
     * Zoom the time axis smoothly one wheel step, around the cursor.
     */
    public void zoomTimeAt(UIContext context, double wheel)
    {
        this.xAxis.animateZoom(Scale.getAnchorX(context, this.xAxis.area), wheel, Scale.getWheelZoomSpeed());
    }

    public boolean isDraggingKeyframes()
    {
        return this.dragging == 1 && this.draggingData != null;
    }

    /* Sheet management */

    public void removeAllSheets()
    {
        this.dopeSheet.removeAllSheets();
    }

    public void addSheet(UIKeyframeSheet sheet)
    {
        this.dopeSheet.addSheet(sheet);
    }

    public void addElement(UIKeyframeElement element)
    {
        this.dopeSheet.addElement(element);
    }

    public UIKeyframes onClick(Consumer<Keyframe> clickCallback)
    {
        this.clickCallback = clickCallback;

        return this;
    }

    public UIKeyframes extraValueFlip(BooleanSupplier extraValueFlip)
    {
        this.extraValueFlip = extraValueFlip;

        return this;
    }

    public UIKeyframes highlighted(Predicate<UIKeyframeSheet> highlighted)
    {
        this.highlighted = highlighted;

        return this;
    }

    public boolean isHighlighted(UIKeyframeSheet sheet)
    {
        return this.highlighted != null && sheet != null && this.highlighted.test(sheet);
    }

    public void pickKeyframe(Keyframe keyframe)
    {
        this.getGraph().onCallback(keyframe);

        if (this.callback != null)
        {
            this.callback.accept(keyframe);
        }

        this.refreshEditorRow();
    }

    private void refreshEditorRow()
    {
        Keyframe keyframe = this.currentGraph.getSelected();
        boolean hasSelected = keyframe != null;

        this.editorRow.setVisible(hasSelected);

        if (!hasSelected)
        {
            return;
        }

        if (!this.tick.isDragging() && !this.tick.isFocused())
        {
            this.tick.setValue(keyframe.getTick());
        }

        if (!this.forcedDuration.isDragging() && !this.forcedDuration.isFocused())
        {
            this.forcedDuration.setValue(keyframe.getDuration());
        }

        this.motionShift.setEnabled(this.motionShiftHandles.canToggleSelected());
        this.motionShift.active(this.motionShiftHandles.hasSelected());
    }

    /* Graphing */

    public int toGraphX(double tick)
    {
        return (int) this.xAxis.to(tick);
    }

    public double fromGraphX(int mouseX)
    {
        return this.xAxis.from(mouseX);
    }

    public void resetView()
    {
        this.currentGraph.resetView();
    }

    public void resetViewX()
    {
        this.fitTime(this.currentGraph.getSheets(), false, this.graphArea.w, 30);
    }

    /**
     * Fit the time axis to the keyframes (or only the selected keyframes) of the given sheets.
     * Keyframes of all tracks count together, so a track with one keyframe still fits. One
     * moment gets 10 ticks on each side. No keyframes at all show the whole duration.
     */
    public void fitTime(List<UIKeyframeSheet> sheets, boolean selected, int width, int padding)
    {
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;

        for (UIKeyframeSheet sheet : sheets)
        {
            List<Keyframe> keys = selected ? sheet.selection.getSelected() : sheet.channel.getKeyframes();

            for (Keyframe key : keys)
            {
                min = Math.min(min, key.getTick());
                max = Math.max(max, key.getTick());
            }
        }

        if (!Double.isFinite(min))
        {
            min = 0;
            max = Math.max(20, this.getDuration());
        }

        if (max - min < 0.01D)
        {
            min -= 10;
            max += 10;
        }

        this.xAxis.viewOffset(min, max, width, padding);
    }

    public Area getGrabbingArea(UIContext context)
    {
        Area area = new Area();

        area.setPoints(this.originalX, this.originalY, context.mouseX, context.mouseY, 3);

        return area;
    }

    /* User input */

    @Override
    public void resize()
    {
        /* Save horizontal view range, and restore it after resize */
        double minValue = this.xAxis.getMinValue();
        double maxValue = this.xAxis.getMaxValue();

        int labelWidth = this.getLabelWidth();
        boolean showLabelResizer = this.currentGraph == this.dopeSheet;
        this.labelResizer.setVisible(showLabelResizer);
        if (showLabelResizer)
        {
            this.labelResizer.relative(this).x(labelWidth - 3).y(0.35F).w(6).h(0.3F);
        }

        super.resize();

        if (showLabelResizer)
        {
            this.graphArea.copy(this.area);
            this.graphArea.x += labelWidth;
            this.graphArea.w -= labelWidth;
        }
        else
        {
            this.graphArea.copy(this.area);
        }

        this.currentGraph.resize();

        if (!Operation.equals(minValue, maxValue))
        {
            this.xAxis.view(minValue, maxValue);
        }
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (this.area.isInside(context))
        {
            /* A click must hit what is displayed, not a view that is still zooming */
            this.stopZoom();
        }

        if (!this.scaling && !this.stacking && this.motionShiftHandles.mouseClicked(context))
        {
            return true;
        }

        if (this.currentGraph.mouseClicked(context))
        {
            return true;
        }

        if (this.scaling)
        {
            this.scaling = false;

            return true;
        }

        if (this.stacking)
        {
            this.stackKeyframes(context.mouseButton == 1);

            return true;
        }

        if (this.graphArea.isInside(context))
        {
            this.lastX = this.originalX = context.mouseX;
            this.lastY = this.originalY = context.mouseY;

            if (context.mouseButton == 0 && this.isRulerScrubZone(context))
            {
                if (Window.isShiftPressed())
                {
                    this.selecting = true;
                }
                else
                {
                    this.dragging = 0;
                    this.draggingData = null;
                    this.cacheKeyframes();
                }
            }
            else if (Window.isCtrlPressed() && Window.isAltPressed() && context.mouseButton == 0)
            {
                this.insertKeyframeColumnAtMouse(context);
            }
            else if (Window.isCtrlPressed() && context.mouseButton == 0)
            {
                this.removeOrCreateKeyframe(context);
            }
            else if (Window.isAltPressed() && context.mouseButton == 0)
            {
                this.duplicateOrSelectColumn(context);
            }
            else if (context.mouseButton == 0)
            {
                this.pickOrStartSelectingKeyframes(context);
            }
            else if (context.mouseButton == 2)
            {
                this.navigating = true;
                this.zoomNavigating = Window.isCtrlPressed();
            }

            return context.mouseButton != 1;
        }

        return super.subMouseClicked(context);
    }

    private boolean isRulerScrubZone(UIContext context)
    {
        return context.mouseY < TimelineRulerRenderer.getRulerBottom(this.graphArea);
    }

    private void insertKeyframeColumnAtMouse(UIContext context)
    {
        float tick = (float) this.fromGraphX(context.mouseX);

        if (!Window.isShiftPressed())
        {
            tick = Math.round(tick);
        }

        this.insertKeyframeColumn(tick, context.mouseY);
    }

    public void insertKeyframeColumn(float tick, int mouseY)
    {
        IUIKeyframeGraph graph = this.currentGraph;
        UIKeyframeGroup group = graph == this.dopeSheet ? this.dopeSheet.getHoveredGroup(mouseY) : null;
        List<UIKeyframeSheet> sheets = group == null ? graph.getSheets() : group.getSheets();

        for (UIKeyframeSheet sheet : sheets)
        {
            if (this.findKeyframeAt(sheet.channel, tick) == null)
            {
                graph.addKeyframe(sheet, tick, null);
            }
        }

        graph.clearSelection();

        for (UIKeyframeSheet sheet : sheets)
        {
            Keyframe keyframe = this.findKeyframeAt(sheet.channel, tick);

            if (keyframe != null)
            {
                sheet.selection.add(keyframe);
            }
        }

        graph.pickSelected();
    }

    private Keyframe findKeyframeAt(KeyframeChannel channel, float tick)
    {
        List keyframes = channel.getKeyframes();

        for (int i = 0; i < keyframes.size(); i++)
        {
            Keyframe keyframe = (Keyframe) keyframes.get(i);

            if (keyframe.getTick() == tick)
            {
                return keyframe;
            }
        }

        return null;
    }

    private void removeOrCreateKeyframe(UIContext context)
    {
        Pair<Keyframe, KeyframeType> keyframe = this.currentGraph.findKeyframe(context.mouseX, context.mouseY);

        if (keyframe != null && (keyframe.b == KeyframeType.LEFT_HANDLE || keyframe.b == KeyframeType.RIGHT_HANDLE))
        {
            return;
        }

        if (keyframe != null)
        {
            if (keyframe.b == KeyframeType.SUMMARY)
            {
                /* Removing through a summary keyframe removes its whole column in the group */
                UIKeyframeGroup group = this.currentGraph.getGroup(context.mouseY);

                if (group != null)
                {
                    group.removeColumn(keyframe.a.getTick());
                }

                this.currentGraph.clearSelection();
            }
            else
            {
                this.currentGraph.removeKeyframe(keyframe.a);
            }
        }
        else
        {
            Keyframe created = this.currentGraph.addKeyframe(context.mouseX, context.mouseY);

            if (created != null && this.clickCallback != null)
            {
                this.clickCallback.accept(created);
            }
        }
    }

    private void duplicateOrSelectColumn(UIContext context)
    {
        if (this.currentGraph.getSelected() != null && !Window.isShiftPressed())
        {
            int tick = (int) Math.round(this.fromGraphX(context.mouseX));

            this.pasteKeyframes(this.parseKeyframes(this.serializeKeyframes()), tick, context.mouseY);

            return;
        }

        this.currentGraph.selectByX(context.mouseX);
    }

    private void pickOrStartSelectingKeyframes(UIContext context)
    {
        Pair<Keyframe, KeyframeType> pair = this.currentGraph.findKeyframe(context.mouseX, context.mouseY);
        Keyframe found = pair == null ? null : pair.a;
        boolean shift = Window.isShiftPressed();

        if (found != null && pair.b != KeyframeType.SUMMARY && this.currentGraph.getSheet(found) == null)
        {
            pair = null;
            found = null;
        }

        if (shift && found == null)
        {
            this.selecting = true;
        }

        if (pair != null && pair.b == KeyframeType.SUMMARY)
        {
            UIKeyframeGroup group = this.currentGraph.getGroup(context.mouseY);

            if (group != null)
            {
                float tick = pair.a.getTick();

                if (shift && group.isColumnSelected(tick))
                {
                    group.deselectColumn(tick);
                    this.pickKeyframe(this.currentGraph.getSelected());

                    return;
                }

                if (!shift && !group.isColumnSelected(tick))
                {
                    this.currentGraph.clearSelection();
                }

                group.selectColumn(tick);
            }

            found = this.currentGraph.getSelected();

            this.pickKeyframe(found);
        }
        else if (found != null)
        {
            UIKeyframeSheet sheet = this.currentGraph.getSheet(found);

            if (shift && sheet.selection.has(found))
            {
                sheet.selection.remove(found);
                this.pickKeyframe(this.currentGraph.getSelected());

                return;
            }

            if (!shift && !sheet.selection.has(found))
            {
                this.currentGraph.clearSelection();
            }

            sheet.selection.add(found);

            this.pickKeyframe(found);
        }

        if (!this.selecting)
        {
            this.dragging = 0;
            this.draggingData = pair;

            if (pair != null)
            {
                found = pair.a;
            }

            this.cacheKeyframes();

            if (found != null)
            {
                this.originalT = found.getTick();
                this.originalV = found.getFactory().copy(found.getValue());
            }
        }
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        if (this.motionShiftHandles.mouseReleased())
        {
            return true;
        }

        this.currentGraph.mouseReleased(context);

        if (this.selecting)
        {
            boolean mouseHasMoved = Math.abs(context.mouseX - this.originalX) > 2 || Math.abs(context.mouseY - this.originalY) > 2;

            if (mouseHasMoved)
            {
                this.currentGraph.selectInArea(this.getGrabbingArea(context));
            }
            else
            {
                this.currentGraph.clearSelection();
            }
        }

        /* A drag that started on empty space only scrubbed the playhead, so the selection is
         * untouched; re-picking it would re-focus the first selected keyframe's track */
        if (this.dragging > 0 && this.draggingData != null)
        {
            this.submitKeyframes();
            this.currentGraph.pickSelected();
        }
        else if (this.dragging == 0 && this.draggingData != null && this.draggingData.b != KeyframeType.SUMMARY)
        {
            /* A keyframe was pressed and released without moving (dragging only
             * leaves 0 once the mouse passes the move threshold): a plain click.
             * Summary presses stay out: they stand for a whole group, not the
             * single representative keyframe the callback would receive. */
            if (this.clickCallback != null)
            {
                this.clickCallback.accept(this.draggingData.a);
            }

            if (this.draggingData.b == KeyframeType.REGULAR && context.isDoubleClick() && !Window.isShiftPressed())
            {
                this.openValueEditor(this.draggingData.a);
            }
        }

        this.navigating = false;
        this.zoomNavigating = false;
        this.selecting = false;
        this.dragging = -1;

        return super.subMouseReleased(context);
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        if (this.area.isInside(context) && this.stacking)
        {
            this.stackOffset = (float) Math.max(0.05F, this.stackOffset + Math.copySign(Window.isShiftPressed() ? 0.05F : 1, context.mouseWheel));

            return true;
        }

        if (this.area.isInside(context) && !this.navigating && !this.scaling)
        {
            this.currentGraph.mouseScrolled(context);

            return true;
        }

        return super.subMouseScrolled(context);
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (this.motionShiftHandles.isDragging())
        {
            if (context.isPressed(GLFW.GLFW_KEY_ESCAPE)) this.motionShiftHandles.cancel();

            return true;
        }

        if (this.currentGraph != this.dopeSheet && context.isPressed(GLFW.GLFW_KEY_ESCAPE) && !this.single)
        {
            this.editSheet(null);

            return true;
        }

        if ((this.scaling || this.stacking) && context.isPressed(GLFW.GLFW_KEY_ESCAPE))
        {
            /* Reset scaling */
            this.scaling = false;

            if (this.stacking)
            {
                this.stackKeyframes(true);
            }

            for (Map.Entry<Keyframe, Float> entry : this.scaleTicks.entrySet())
            {
                entry.getKey().setTick(entry.getValue(), true);
            }

            return true;
        }

        return super.subKeyPressed(context);
    }

    /* Rendering */

    @Override
    public void render(UIContext context)
    {
        if (this.dragging != -1 || this.selecting || this.navigating || this.scaling || this.stacking || this.motionShiftHandles.isDragging())
        {
            this.stopZoom();
        }
        else
        {
            this.xAxis.updateZoom();
            this.currentGraph.updateZoom();
        }

        super.render(context);

        this.handleMouse(context);
        this.updateKeyframeTooltip(context);

        context.batcher.clip(this.area, context);

        this.renderBackground(context);
        this.currentGraph.render(context);

        if (this.selecting)
        {
            context.batcher.normalizedBox(this.originalX, this.originalY, context.mouseX, context.mouseY, BBSColors.accentOverlay(Colors.A25));
        }

        this.currentGraph.postRender(context);
        this.renderOverlay(context);

        context.batcher.unclip(context);

        /* Draw label resizer on top so it is not covered by the semi-transparent background */
        if (this.labelResizer.isVisible() && (this.labelResizer.area.isInside(context) || this.labelResizer.isDragging()))
        {
            Area a = this.labelResizer.area;
            Scroll.bar(context.batcher, a.x, a.y, a.ex(), a.ey());
        }
    }

    protected void renderOverlay(UIContext context)
    {
        this.currentGraph.renderTopmostKeyframes(context);
        this.motionShiftHandles.render(context);
        this.renderOperationCard(context);

        if (this.editorRow.isVisible())
        {
            boolean lightInputs = BBSColors.lightInputs;

            BBSColors.lightInputs = false;

            try
            {
                this.editorRow.area.render(context.batcher, BBSColors.a0());
                this.editorRow.render(context);
            }
            finally
            {
                BBSColors.lightInputs = lightInputs;
            }
        }
    }

    private void updateKeyframeTooltip(UIContext context)
    {
        this.previewKeyframe = null;

        /* The global "Hide tooltips" kill-switch covers this tooltip too */
        if (!BBSSettings.keyframeTooltip.get() || BBSSettings.hideTooltips.get() || context.hasContextMenu())
        {
            return;
        }

        /* Alt is excluded too: its column select/duplicate gestures render their own
         * previews and cursor card right where the tooltip would sit */
        boolean busy = this.dragging != -1 || this.motionShiftHandles.isDragging() || this.selecting || this.navigating || this.scaling || this.stacking || Window.isAltPressed();

        if (busy || !this.graphArea.isInside(context) || this.isRulerScrubZone(context) || !this.canShowKeyframeTooltip(context))
        {
            return;
        }

        Pair<Keyframe, KeyframeType> pair = this.currentGraph.findKeyframe(context.mouseX, context.mouseY);

        if (pair == null || pair.b != KeyframeType.REGULAR || !KeyframePreviewRenderers.has(pair.a.getFactory()))
        {
            return;
        }

        Keyframe keyframe = pair.a;
        int x = this.toGraphX(keyframe.getTick());
        int y = this.currentGraph.getKeyframeY(keyframe);

        this.previewKeyframe = keyframe;
        /* The anchor is stored in screen space: tooltips render in postRender, outside
         * whatever viewport shift this element renders under right now */
        this.previewArea.set(context.globalX(x) - 4, context.globalY(y) - 4, 8, 8);
        context.tooltip.set(context, this);
    }

    /**
     * Whether the value preview tooltip may show right now. Subclasses veto it
     * during gestures of their own that the base editor doesn't know about
     * (e.g. the model editor's playhead scrubbing).
     */
    protected boolean canShowKeyframeTooltip(UIContext context)
    {
        return true;
    }

    /**
     * The hovered keyframe's value preview goes through the standard tooltip slot,
     * so it draws over the whole frame and vanishes whenever another element (an
     * overlay, a hovered widget) claims or resets the tooltip.
     */
    @Override
    public void renderTooltip(UIContext context, Area area)
    {
        if (this.previewKeyframe != null)
        {
            KeyframePreviewRenderers.renderPreview(context, this.previewKeyframe, this.previewArea);

            return;
        }

        super.renderTooltip(context, area);
    }

    private void renderOperationCard(UIContext context)
    {
        String label = null;

        if (this.scaling && !this.scaleTicks.isEmpty())
        {
            label = String.format(Locale.ENGLISH, "x%.2f, %s", this.scaleFactor, CARD_FORMAT.format(this.getScaledSpan()));
        }
        else if (this.stacking)
        {
            label = this.getStackCard(context);
        }
        else if (this.dragging == 1 && this.draggingData != null && (this.draggingData.b == KeyframeType.REGULAR || this.draggingData.b == KeyframeType.SUMMARY))
        {
            label = formatSigned(this.draggingData.a.getTick() - this.originalT);
        }
        else if (this.dragging == -1 && !this.selecting && this.graphArea.isInside(context) && Window.isAltPressed() && !Window.isShiftPressed())
        {
            label = this.getDuplicateCard(context);
        }

        if (label != null)
        {
            context.batcher.textCard(label, context.mouseX + 12, context.mouseY + 12, Colors.WHITE, Colors.A50);
        }
    }

    /** Current tick span of the keyframes being scaled (their applied, snapped ticks). */
    private float getScaledSpan()
    {
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;

        for (Keyframe keyframe : this.scaleTicks.keySet())
        {
            min = Math.min(min, keyframe.getTick());
            max = Math.max(max, keyframe.getTick());
        }

        return max - min;
    }

    private String getStackCard(UIContext context)
    {
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;

        for (UIKeyframeSheet sheet : this.currentGraph.getSheets())
        {
            for (Keyframe keyframe : sheet.selection.getSelected())
            {
                min = Math.min(min, keyframe.getTick());
                max = Math.max(max, keyframe.getTick());
            }
        }

        if (min > max)
        {
            return null;
        }

        float length = max - min + this.stackOffset;
        float currentTick = (float) this.fromGraphX(context.mouseX);
        int times = (int) Math.max(1, Math.ceil((currentTick - max) / length));
        float total = (max - min) + times * length;

        return CARD_FORMAT.format(this.stackOffset) + ", " + times + ", " + CARD_FORMAT.format(total);
    }

    /**
     * Where an Alt+click duplicate would land: the offset from the leftmost
     * selected keyframe to the tick under the mouse, which is exactly what the
     * paste displaces the copy by.
     */
    private String getDuplicateCard(UIContext context)
    {
        float min = Float.MAX_VALUE;

        for (UIKeyframeSheet sheet : this.currentGraph.getSheets())
        {
            for (Keyframe keyframe : sheet.selection.getSelected())
            {
                min = Math.min(min, keyframe.getTick());
            }
        }

        if (min == Float.MAX_VALUE)
        {
            return null;
        }

        return formatSigned(Math.round(this.fromGraphX(context.mouseX)) - min);
    }

    private static String formatSigned(float value)
    {
        String number = CARD_FORMAT.format(value);

        return value > 0 ? "+" + number : number;
    }

    public void renderRuler(UIContext context)
    {
        if (this.rulerRender != null)
        {
            this.rulerRender.accept(context);
        }
    }

    /**
     * Handle any related mouse logic during rendering
     */
    protected void handleMouse(UIContext context)
    {
        if (this.motionShiftHandles.isDragging())
        {
            this.motionShiftHandles.drag(context);

            return;
        }

        this.currentGraph.handleMouse(context, this.lastX, this.lastY);

        int mouseX = context.mouseX;
        int mouseY = context.mouseY;
        boolean mouseHasMoved = Math.abs(mouseX - this.originalX) > 2 || Math.abs(mouseY - this.originalY) > 2;

        if (this.scaling)
        {
            float tick = (float) this.fromGraphX(context.mouseX);
            float originalTick = (float) this.fromGraphX(this.originalX);
            float ratio = (tick - this.scalingAnchor) / (originalTick - this.scalingAnchor);

            /* Remembered for the cursor card, so it shows exactly what is applied */
            this.scaleFactor = ratio;

            for (Map.Entry<Keyframe, Float> entry : this.scaleTicks.entrySet())
            {
                Keyframe keyframe = entry.getKey();
                float oldTick = entry.getValue();
                float newTick = this.scalingAnchor + (oldTick - this.scalingAnchor) * ratio;

                if (Window.isCtrlPressed())
                {
                    newTick = Math.round(newTick);
                }

                keyframe.setTick(newTick, true);
            }
        }
        else if (this.dragging == 0 && mouseHasMoved)
        {
            this.dragging = 1;
        }
        else if (this.dragging == 1)
        {
            if (this.draggingData != null && this.currentGraph.getSelected() != null)
            {
                this.currentGraph.dragKeyframes(context, this.draggingData, this.originalX, this.originalY, this.originalT, this.originalV);
            }
            else
            {
                this.moveNoKeyframes(context);
            }
        }

        this.lastX = mouseX;
        this.lastY = mouseY;
    }

    protected void moveNoKeyframes(UIContext context)
    {}

    private void stopZoom()
    {
        this.xAxis.stopZoom();
        this.currentGraph.stopZoom();
    }

    /**
     * Playhead tick under the mouse. With Shift, it snaps to keyframes, the duration
     * edges, and whatever {@link #addScrubSnapPoints(TimelineSnap)} adds.
     */
    protected double getScrubTick(int mouseX)
    {
        double tick = this.fromGraphX(mouseX);

        if (!Window.isShiftPressed())
        {
            return tick;
        }

        TimelineSnap snap = new TimelineSnap(this::toGraphX, mouseX, tick);

        for (UIKeyframeSheet sheet : this.currentGraph.getSheets())
        {
            if (sheet.channel == null)
            {
                continue;
            }

            for (Object object : sheet.channel.getKeyframes())
            {
                snap.add(((Keyframe) object).getTick());
            }
        }

        snap.add(0);

        if (this.getDuration() > 0)
        {
            snap.add(this.getDuration());
        }

        this.addScrubSnapPoints(snap);

        return snap.get();
    }

    protected void addScrubSnapPoints(TimelineSnap snap)
    {}

    /**
     * Render background, specifically backdrop and borders if the duration is present
     */
    protected void renderBackground(UIContext context)
    {
        this.area.render(context.batcher, BBSColors.a75());
        this.graphArea.render(context.batcher, BBSColors.a25());

        if (this.backgroundRender != null)
        {
            if (this.currentGraph == this.dopeSheet)
            {
                context.batcher.clip(this.graphArea, context);
                this.backgroundRender.accept(context);
                context.batcher.unclip(context);
            }
            else
            {
                this.backgroundRender.accept(context);
            }
        }
    }

    /* Caching state */

    public KeyframeState cacheState()
    {
        KeyframeState state = new KeyframeState();

        state.extra.putDouble("x_min", this.xAxis.getMinValue());
        state.extra.putDouble("x_max", this.xAxis.getMaxValue());
        UIKeyframeSheet selectedSheet = this.currentGraph.getSheet(this.currentGraph.getSelected());

        if (selectedSheet != null)
        {
            state.extra.putString("selected_sheet", selectedSheet.id);
        }

        if (this.isEditing())
        {
            UIKeyframeSheet sheet = this.currentGraph.getLastSheet();

            if (sheet != null)
            {
                state.extra.putString("edit", sheet.id);
            }
        }

        this.currentGraph.saveState(state.extra);
        for (UIKeyframeSheet sheet : this.dopeSheet.getSheets())
        {
            state.selected.put(sheet.id, new ArrayList<>(sheet.selection.getIndices()));
        }

        return state;
    }

    public void applyState(KeyframeState state)
    {
        /* The view goes back first: everything below is read by, or applied to,
         * whichever graph ends up active */
        this.applyEditedSheet(state.extra);

        this.xAxis.view(state.extra.getDouble("x_min"), state.extra.getDouble("x_max"));
        this.currentGraph.restoreState(state.extra);

        for (UIKeyframeSheet sheet : this.dopeSheet.getSheets())
        {
            List<Integer> indices = state.selected.get(sheet.id);

            sheet.selection.clear();

            if (indices != null)
            {
                sheet.selection.addAll(indices);
            }
        }

        UIKeyframeSheet selectedSheet = this.currentGraph.getSheet(state.extra.getString("selected_sheet"));
        Keyframe selected = selectedSheet == null ? null : selectedSheet.selection.getFirst();

        this.currentGraph.pickKeyframe(selected == null ? this.currentGraph.getSelected() : selected);
    }

    /**
     * Reopen the track the snapshot was taken on: its curve editor, or the dope
     * sheet when the snapshot holds none. A track that is gone (the change being
     * undone removed it) falls back to the dope sheet.
     */
    private void applyEditedSheet(MapType extra)
    {
        UIKeyframeSheet sheet = extra.has("edit") ? this.dopeSheet.getSheet(extra.getString("edit")) : null;

        if (sheet == null)
        {
            /* A single-sheet editor has no dope sheet to fall back to */
            if (this.isEditing() && !this.single)
            {
                this.editSheet(null);
            }
        }
        else if (!this.isEditing() || this.currentGraph.getLastSheet() != sheet)
        {
            this.editSheet(sheet);
        }
    }

    public void copyViewport(UIKeyframes lastEditor)
    {
        this.getDopeSheet().setTrackHeight(lastEditor.getDopeSheet().getTrackHeight());
        this.getXAxis().copy(lastEditor.getXAxis());
        this.getDopeSheet().getYAxis().copy(lastEditor.getDopeSheet().getYAxis());
    }

    public enum ContextGroup
    {
        CREATE, VIEW, SELECT, TIME, VALUE, LOOP, REMOVE
    }

    public static class PastedKeyframes
    {
        public IKeyframeFactory factory;
        public List<Keyframe> keyframes = new ArrayList<>();

        public PastedKeyframes(IKeyframeFactory factory)
        {
            this.factory = factory;
        }
    }

    /**
     * Takes in pasted tracks the timeline has no row for. Editors whose tracks
     * are created on demand (a film replay's form animation) can attach the
     * channel and fill it; without one those keyframes are dropped.
     */
    public static interface IMissingTrackPaste
    {
        public boolean paste(String id, PastedKeyframes keyframes, float offset);
    }

    private static class SheetCache
    {
        public List<Pair<BaseType, UIKeyframeSheet>> data = new ArrayList<>();

        public SheetCache(Collection<UIKeyframeSheet> sheets)
        {
            for (UIKeyframeSheet sheet : sheets)
            {
                if (sheet.selection.hasAny())
                {
                    this.data.add(new Pair<>(sheet.channel.toData(), sheet));
                }
            }
        }
    }
}
