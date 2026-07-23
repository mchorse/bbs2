package mchorse.bbs_mod.ui.film.utils;

import mchorse.bbs_mod.camera.values.ValuePoint;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.UIClipsPanel;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.utils.KeyframeAccent;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.AnimationEvaluator;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Shared binding glue between plain UI fields and animatable properties
 * (factory leaves with an optional embedded keyframe track).
 *
 * Editing goes through here as the single auto-key choke point: when the
 * property is animated, an edit inserts or updates a keyframe at the playhead
 * (clip-relative) instead of touching the static value; otherwise it falls
 * through to the regular static edit. The right-click menu created by
 * {@link #menu(UIElement, IUIClipsDelegate, BaseKeyframeFactoryValue)} is how
 * tracks get attached to and removed from properties.
 */
public class UIFieldBinding
{
    /**
     * Attach the track management context menu (add/edit/remove keyframe
     * track) to a field bound to the given property.
     */
    public static <E extends UIElement> E menu(E field, IUIClipsDelegate editor, BaseKeyframeFactoryValue<?> property)
    {
        decorate(field, editor, property);
        insertTrackKey(field, editor, () -> property, (p) -> addTrack(editor, p));

        return field;
    }

    /**
     * Track management context menu + accent, but WITHOUT the insert-frame key &mdash; for a field
     * whose insert key is owned by a surrounding group (a Position/Angle section that keys all of its
     * components at once). See {@link #insertTracksKey(UIElement, IUIClipsDelegate, List)}.
     */
    public static <E extends UIElement> E decorate(E field, IUIClipsDelegate editor, BaseKeyframeFactoryValue<?> property)
    {
        field.context((menu) -> actions(menu, editor, property));
        accent(field, editor, property);

        return field;
    }

    /**
     * Build the three axis trackpads (X/Y/Z) of a flattened {@link ValuePoint}, each bound to its own
     * child track: auto-key edit, playhead display, track menu and insert-frame key, exactly like a
     * scalar bound field. The axes key independently &mdash; the point carries no compound track
     * anymore. Returned in X, Y, Z order.
     */
    public static UITrackpad[] pointFields(IUIClipsDelegate editor, ValuePoint point)
    {
        return new UITrackpad[] {
            boundAxis(editor, point.x, UIKeys.GENERAL_X),
            boundAxis(editor, point.y, UIKeys.GENERAL_Y),
            boundAxis(editor, point.z, UIKeys.GENERAL_Z)
        };
    }

    private static UITrackpad boundAxis(IUIClipsDelegate editor, ValueDouble axis, IKey label)
    {
        UITrackpad field = new UITrackpad();

        field.tooltip(label);
        field.bind(FilmBindings.value(editor, axis));
        field.context((menu) -> actions(menu, editor, axis));
        insertTrackKey(field, editor, () -> axis, (p) -> addTrack(editor, p));

        return field;
    }

    /**
     * Track management context menu + insert-frame key for a BOUND field whose accent comes
     * from its binding &mdash; the replay flavor of the clip panels' bound decoration. The
     * property resolves lazily, for fields that outlive replay switches.
     */
    public static <E extends UIElement> E replayDecorate(E field, UIFilmPanel panel, Supplier<BaseKeyframeFactoryValue<?>> property)
    {
        field.context((menu) ->
        {
            BaseKeyframeFactoryValue<?> resolved = property.get();

            if (resolved != null)
            {
                replayActions(menu, panel, resolved);
            }
        });
        insertTrackKey(field, panel, property, (p) -> replayAddTrack(panel, p));

        return field;
    }

    /**
     * Blender-style state feedback: the field tints itself by its bound property's keyframe
     * state (blue when animated, yellow when a keyframe sits at the playhead, none when static).
     * The supplier is re-read every frame so the tint tracks the playhead; the element decides
     * how to reflect it (see {@link KeyframeAccent} and {@link UIElement#accent}).
     */
    private static void accent(UIElement field, ICursor cursor, BaseKeyframeFactoryValue<?> property)
    {
        accent(field, cursor, () -> property);
    }

    public static void accent(UIElement field, ICursor cursor, Supplier<? extends BaseKeyframeFactoryValue<?>> property)
    {
        field.accent(() -> accentAt(cursor, property.get()));
    }

    /**
     * The property's keyframe accent at the playhead: NONE when static (or null),
     * KEYFRAME when a keyframe sits at the cursor tick, KEYFRAMABLE otherwise.
     */
    public static KeyframeAccent accentAt(ICursor cursor, BaseKeyframeFactoryValue<?> property)
    {
        if (property == null || !property.isAnimated())
        {
            return KeyframeAccent.NONE;
        }

        int tick = (int) cursorTick(cursor, property);

        return hasKeyframeAt(property, tick) ? KeyframeAccent.KEYFRAME : KeyframeAccent.KEYFRAMABLE;
    }

    /* Self-syncing display: the field re-reads its shown value from the property
     * every frame (evaluated at the playhead when animated), unless the user is
     * interacting with it. No owner lists or per-panel refresh plumbing — a field
     * given sync keeps itself fresh through playhead scrubs, edits from other
     * panels and undo/redo alike. */

    public static UITrackpad sync(UITrackpad field, ICursor cursor, BaseKeyframeFactoryValue<? extends Number> property)
    {
        return sync(field, cursor, () -> property);
    }

    public static UITrackpad sync(UITrackpad field, ICursor cursor, Supplier<? extends BaseKeyframeFactoryValue<? extends Number>> property)
    {
        attachSync(field, () -> field.isDragging() || field.textbox.isFocused(), cursor, property, (value) -> field.setValue(value.doubleValue()));

        return field;
    }

    public static UIToggle sync(UIToggle field, ICursor cursor, BaseKeyframeFactoryValue<Boolean> property)
    {
        return sync(field, cursor, () -> property);
    }

    public static UIToggle sync(UIToggle field, ICursor cursor, Supplier<? extends BaseKeyframeFactoryValue<Boolean>> property)
    {
        attachSync(field, () -> false, cursor, property, field::setValue);

        return field;
    }

    public static UITextbox sync(UITextbox field, ICursor cursor, BaseKeyframeFactoryValue<String> property)
    {
        return sync(field, cursor, () -> property);
    }

    public static UITextbox sync(UITextbox field, ICursor cursor, Supplier<? extends BaseKeyframeFactoryValue<String>> property)
    {
        attachSync(field, () -> field.textbox.isFocused(), cursor, property, field::setText);

        return field;
    }

    public static UIColor sync(UIColor field, ICursor cursor, Supplier<? extends BaseKeyframeFactoryValue<Color>> property)
    {
        attachSync(field, () -> field.picker.hasParent(), cursor, property, (value) -> field.setColor(value.getARGBColor()));

        return field;
    }

    /** Escape hatch for widgets without a dedicated overload: an explicit busy predicate and display setter. */
    public static <T, E extends UIElement> E sync(E field, ICursor cursor, Supplier<Boolean> busy, Supplier<? extends BaseKeyframeFactoryValue<? extends T>> property, Consumer<? super T> display)
    {
        attachSync(field, busy, cursor, property, display);

        return field;
    }

    private static <T> void attachSync(UIElement field, Supplier<Boolean> busy, ICursor cursor, Supplier<? extends BaseKeyframeFactoryValue<? extends T>> property, Consumer<? super T> display)
    {
        field.add(new UIRenderable((context) ->
        {
            BaseKeyframeFactoryValue<? extends T> resolved = property.get();

            if (resolved != null && !busy.get())
            {
                display.accept(resolved.evaluateAt(cursorTick(cursor, resolved)));
            }
        }));
    }

    private static boolean hasKeyframeAt(BaseKeyframeFactoryValue<?> property, int tick)
    {
        for (Keyframe<?> keyframe : property.getTrack().getKeyframes())
        {
            if ((int) keyframe.getTick() == tick)
            {
                return true;
            }
        }

        return false;
    }

    public static void actions(ContextMenuManager menu, IUIClipsDelegate editor, BaseKeyframeFactoryValue<?> property)
    {
        if (!property.hasTrack())
        {
            menu.action(Icons.CURVES, UIKeys.FILM_PROPERTY_TRACK_ADD, () -> addTrack(editor, property));
        }
        else
        {
            menu.action(Icons.EDIT, UIKeys.FILM_PROPERTY_TRACK_EDIT, () -> editTrack(editor, property));
            menu.action(Icons.REMOVE, UIKeys.FILM_PROPERTY_TRACK_REMOVE, Colors.NEGATIVE, () ->
            {
                BaseValue.edit(property, BaseKeyframeFactoryValue::removeTrack);
                markTracksChanged(editor);
            });
        }
    }

    /**
     * Attach the track management context menu to a field bound to a
     * replay-level property (a replay or form tree leaf): tracks live on the
     * film's absolute timeline and show up as rows of the replays dope sheet.
     */
    public static <E extends UIElement> E replayMenu(E field, UIFilmPanel panel, BaseKeyframeFactoryValue<?> property)
    {
        field.context((menu) -> replayActions(menu, panel, property));
        accent(field, panel, property);
        insertTrackKey(field, panel, () -> property, (p) -> replayAddTrack(panel, p));

        return field;
    }

    /**
     * Same as {@link #replayMenu(UIElement, UIFilmPanel, BaseKeyframeFactoryValue)},
     * but resolving the property lazily — for fields that outlive replay
     * switches (e.g. the replay properties panel's fixed fields).
     */
    public static <E extends UIElement> E replayMenu(E field, UIFilmPanel panel, Supplier<BaseKeyframeFactoryValue<?>> property)
    {
        field.context((menu) ->
        {
            BaseKeyframeFactoryValue<?> resolved = property.get();

            if (resolved != null)
            {
                replayActions(menu, panel, resolved);
            }
        });
        accent(field, panel, property);
        insertTrackKey(field, panel, property, (p) -> replayAddTrack(panel, p));

        return field;
    }

    public static void replayActions(ContextMenuManager menu, UIFilmPanel panel, BaseKeyframeFactoryValue<?> property)
    {
        if (!property.hasTrack())
        {
            menu.action(Icons.CURVES, UIKeys.FILM_PROPERTY_TRACK_ADD, () -> replayAddTrack(panel, property));
        }
        else
        {
            menu.action(Icons.EDIT, UIKeys.FILM_PROPERTY_TRACK_EDIT, () -> panel.replayEditor.focusTrack(property));
            menu.action(Icons.REMOVE, UIKeys.FILM_PROPERTY_TRACK_REMOVE, Colors.NEGATIVE, () ->
            {
                BaseValue.edit(property, BaseKeyframeFactoryValue::removeTrack);
                panel.getEditorState().markTracksChanged();
            });
        }
    }

    /**
     * Whole-value edit choke point: auto-key at the playhead when the property
     * is animated (or auto-key mode is on), plain static set otherwise.
     */
    public static <T> void set(ICursor cursor, BaseKeyframeFactoryValue<T> property, T value)
    {
        if (property.isAnimated() || cursor.isAutoKey())
        {
            float tick = cursorTick(cursor, property);
            boolean created = !property.hasTrack();

            BaseValue.edit(property, (p) -> ensureAutoKey(p, tick).setValue(value));

            if (created)
            {
                cursor.markTracksChanged();
            }
        }
        else
        {
            property.set(value);
        }
    }

    /**
     * Find or create the keyframe at {@code tick}. When auto-key mode makes an edit
     * key a not-yet-animated property, a fresh track is created and seeded at the
     * tick with the current static value, so the first keyframe preserves the state
     * the property was in instead of dropping to factory defaults.
     */
    private static <V> Keyframe<V> ensureAutoKey(BaseKeyframeFactoryValue<V> property, float tick)
    {
        if (!property.hasTrack())
        {
            KeyframeChannel<V> track = property.createTrack();

            track.insert(tick, property.getFactory().copy(property.getOriginalValue()));
        }

        return AutoKey.ensureKeyframe(property.getTrack(), tick);
    }

    /**
     * The playhead tick in the coordinate space of the property's track: film
     * absolute for properties without an owning clip (replay properties),
     * clip-relative (clamped to its duration) for clip properties.
     */
    public static float cursorTick(ICursor cursor, BaseKeyframeFactoryValue<?> property)
    {
        Clip clip = findClip(property);

        if (clip == null)
        {
            return cursor.getCursor();
        }

        return MathUtils.clamp(cursor.getCursor() - clip.tick.get(), 0, clip.duration.get());
    }

    public static Clip findClip(BaseValue property)
    {
        BaseValue current = property;

        while (current != null)
        {
            if (current instanceof Clip clip)
            {
                return clip;
            }

            current = current.getParent();
        }

        return null;
    }

    /**
     * Attach a track to the property, seeded with the static value at the
     * playhead so attaching doesn't visibly change anything.
     */
    public static <T> void attachTrack(ICursor cursor, BaseKeyframeFactoryValue<T> property)
    {
        attachTrack(cursor, property, null);
    }

    /**
     * Attach a track seeded from the given supplier (for properties whose
     * static value is an empty container, like the IK/physics controls, so the
     * first keyframe matches what's configured instead of drifting to defaults).
     */
    public static <T> void attachTrack(ICursor cursor, BaseKeyframeFactoryValue<T> property, Supplier<Object> seed)
    {
        float tick = cursorTick(cursor, property);

        BaseValue.edit(property, (p) ->
        {
            KeyframeChannel<T> track = p.createTrack();

            if (track.isEmpty())
            {
                Object value = seed == null ? null : seed.get();

                track.insert(tick, p.getFactory().copy(value == null ? p.getOriginalValue() : (T) value));
            }
        });
    }

    /** The clip-level "Add keyframe track": attach, notify track consumers, reveal the row. */
    public static <T> void addTrack(IUIClipsDelegate editor, BaseKeyframeFactoryValue<T> property)
    {
        attachTrack(editor, property);
        markTracksChanged(editor);
        revealInDopesheet(editor, property);
    }

    /** The replay/form-level "Add keyframe track": attach + tell the dope sheet to rebuild. */
    public static void replayAddTrack(UIFilmPanel panel, BaseKeyframeFactoryValue<?> property)
    {
        attachTrack(panel, property);
        panel.getEditorState().markTracksChanged();
    }

    /**
     * Register the insert-frame key on a bound field: pressing it while hovering
     * the field attaches a keyframe track when the field has none (the keyboard
     * equivalent of the right-click "Add keyframe track"), or inserts a keyframe at
     * the playhead when a track already exists. Gated to the mouse being over the
     * field; the timeline's insert-frame steps aside over the properties panel so
     * this fires.
     */
    public static void insertTrackKey(UIElement field, ICursor cursor, Supplier<? extends BaseKeyframeFactoryValue<?>> property, Consumer<BaseKeyframeFactoryValue<?>> addTrack)
    {
        field.keys().register(Keys.FILM_CONTROLLER_INSERT_FRAME, () ->
        {
            BaseKeyframeFactoryValue<?> resolved = property.get();

            if (resolved == null)
            {
                return;
            }

            if (resolved.hasTrack())
            {
                insertKeyframe(cursor, resolved);
            }
            else
            {
                addTrack.accept(resolved);
            }
        }).inside().active(() -> property.get() != null);
    }

    /**
     * Register the insert-frame key on a container so that pressing it anywhere inside inserts (or
     * attaches) a track for EVERY given property at once &mdash; e.g. a Position section keys X/Y/Z
     * together and an Angle section keys yaw/pitch/roll/fov together. The component fields carry the
     * track menu + accent via {@link #decorate} but not their own insert key, so the group owns it.
     * Each property is keyed independently, so this is a handful of undo steps, one per component.
     */
    public static void insertTracksKey(UIElement host, IUIClipsDelegate editor, List<? extends BaseKeyframeFactoryValue<?>> properties)
    {
        host.keys().register(Keys.FILM_CONTROLLER_INSERT_FRAME, () ->
        {
            for (BaseKeyframeFactoryValue<?> property : properties)
            {
                if (property == null)
                {
                    continue;
                }

                if (property.hasTrack())
                {
                    insertKeyframe(editor, property);
                }
                else
                {
                    attachTrack(editor, property);
                }
            }

            markTracksChanged(editor);
        }).inside();
    }

    /** Insert (or reuse) a keyframe at the playhead on the property's existing track. */
    private static void insertKeyframe(ICursor cursor, BaseKeyframeFactoryValue<?> property)
    {
        float tick = cursorTick(cursor, property);

        BaseValue.edit(property, (p) -> AutoKey.ensureKeyframe(p.getTrack(), tick));
    }

    private static void editTrack(IUIClipsDelegate editor, BaseKeyframeFactoryValue<?> property)
    {
        revealInDopesheet(editor, property);
    }

    /**
     * Clip property tracks live on the dopesheet panel: scroll to the property's row
     * once the dopesheet reconciled (no curve editor opens).
     */
    private static void revealInDopesheet(IUIClipsDelegate editor, BaseKeyframeFactoryValue<?> property)
    {
        if (editor instanceof UIClipsPanel panel)
        {
            panel.filmPanel.replayEditor.focusClipTrack(property);
        }
    }

    /** Track topology changed — track consumers reconcile on their own. */
    public static void markTracksChanged(IUIClipsDelegate editor)
    {
        if (editor instanceof UIClipsPanel panel)
        {
            panel.filmPanel.getEditorState().markTracksChanged();
        }
    }

    /**
     * Collect every property in a value subtree that has a keyframe track
     * attached (keyframes within channels themselves don't count).
     */
    public static List<BaseKeyframeFactoryValue<?>> collectTracked(BaseValue root)
    {
        return AnimationEvaluator.collectTracked(root);
    }

}
