package mchorse.bbs_mod.ui.film.utils;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.UIClipsPanel;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditor;
import mchorse.bbs_mod.ui.film.utils.keyframes.UIFilmKeyframes;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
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
    /** Colors cycled over the clip's track list in the dope sheet */
    private static final int[] TRACK_COLORS = {Colors.ACTIVE, Colors.RED, Colors.GREEN, Colors.BLUE, Colors.YELLOW};

    /**
     * Attach the track management context menu (add/edit/remove keyframe
     * track) to a field bound to the given property.
     */
    public static <E extends UIElement> E menu(E field, IUIClipsDelegate editor, BaseKeyframeFactoryValue<?> property)
    {
        field.context((menu) -> actions(menu, editor, property));
        accent(field, editor, property);

        return field;
    }

    /**
     * Blender-style state marker in the field's top right corner: accent when
     * the property is animated, yellow when a keyframe sits at the playhead.
     */
    private static void accent(UIElement field, ICursor cursor, BaseKeyframeFactoryValue<?> property)
    {
        accent(field, cursor, () -> property);
    }

    private static void accent(UIElement field, ICursor cursor, Supplier<BaseKeyframeFactoryValue<?>> property)
    {
        field.add(new UIRenderable((context) ->
        {
            BaseKeyframeFactoryValue<?> resolved = property.get();

            if (resolved == null || !resolved.isAnimated())
            {
                return;
            }

            int tick = (int) cursorTick(cursor, resolved);
            int color = Colors.A100 | (hasKeyframeAt(resolved, tick) ? Colors.YELLOW : Colors.ACTIVE);
            Area area = field.area;

            context.batcher.box(area.ex() - 5, area.y + 1, area.ex() - 1, area.y + 5, color);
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

        return field;
    }

    public static void replayActions(ContextMenuManager menu, UIFilmPanel panel, BaseKeyframeFactoryValue<?> property)
    {
        if (!property.hasTrack())
        {
            menu.action(Icons.CURVES, UIKeys.FILM_PROPERTY_TRACK_ADD, () ->
            {
                attachTrack(panel, property);
                panel.replayEditor.updateChannelsList();
            });
        }
        else
        {
            menu.action(Icons.EDIT, UIKeys.FILM_PROPERTY_TRACK_EDIT, () -> panel.replayEditor.focusTrack(property));
            menu.action(Icons.REMOVE, UIKeys.FILM_PROPERTY_TRACK_REMOVE, Colors.NEGATIVE, () ->
            {
                BaseValue.edit(property, BaseKeyframeFactoryValue::removeTrack);
                panel.replayEditor.updateChannelsList();
            });
        }
    }

    /**
     * Whole-value edit choke point: auto-key at the playhead when the property
     * is animated, plain static set otherwise.
     */
    public static <T> void set(ICursor cursor, BaseKeyframeFactoryValue<T> property, T value)
    {
        if (property.isAnimated())
        {
            float tick = cursorTick(cursor, property);

            BaseValue.edit(property, (p) -> AutoKey.ensureKeyframe(p.getTrack(), tick).setValue(value));
        }
        else
        {
            property.set(value);
        }
    }

    /**
     * Component edit choke point for in-place mutable compound values (points,
     * angles): the mutator receives the keyframe's value at the playhead when
     * animated, or the static value underneath otherwise.
     */
    public static <T> void edit(ICursor cursor, BaseKeyframeFactoryValue<T> property, Consumer<T> mutator)
    {
        if (property.isAnimated())
        {
            float tick = cursorTick(cursor, property);

            BaseValue.edit(property, (p) -> mutator.accept(AutoKey.ensureKeyframe(p.getTrack(), tick).getValue()));
        }
        else
        {
            BaseValue.edit(property, (p) -> mutator.accept(p.getOriginalValue()));
        }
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

    private static <T> void addTrack(IUIClipsDelegate editor, BaseKeyframeFactoryValue<T> property)
    {
        attachTrack(editor, property);
        openClipTracks(editor, findClip(property), property);
    }

    private static void editTrack(IUIClipsDelegate editor, BaseKeyframeFactoryValue<?> property)
    {
        openClipTracks(editor, findClip(property), property);
    }

    /**
     * Collect every property in a value subtree that has a keyframe track
     * attached (keyframes within channels themselves don't count).
     */
    public static List<BaseKeyframeFactoryValue<?>> collectTracked(BaseValue root)
    {
        return AnimationEvaluator.collectTracked(root);
    }

    /**
     * Embed a dope sheet listing all of the clip's property tracks into the
     * timeline area. When a focus property is given, its curve view is opened
     * right away; otherwise the dope sheet overview is shown.
     */
    public static void openClipTracks(IUIClipsDelegate editor, Clip clip, BaseKeyframeFactoryValue<?> focus)
    {
        if (clip == null)
        {
            return;
        }

        List<BaseKeyframeFactoryValue<?>> tracked = collectTracked(clip);

        if (tracked.isEmpty())
        {
            return;
        }

        UIKeyframeEditor keyframeEditor = new UIKeyframeEditor((consumer) -> new UIFilmKeyframes(editor, consumer));

        keyframeEditor.setUndoId("clip_property_tracks");
        keyframeEditor.view.duration(() -> clip.duration.get());

        if (editor instanceof UIClipsPanel panel && clip.getParent() instanceof Clips clips)
        {
            keyframeEditor.view.rulerRenderer((context) ->
            {
                UIReplaysEditor.renderRuler(context, keyframeEditor.view, panel, clips, clip.tick.get());
            });
        }

        UIKeyframeSheet focusSheet = null;
        int i = 0;

        for (BaseKeyframeFactoryValue<?> leaf : tracked)
        {
            String label = trackLabel(clip, leaf);
            UIKeyframeSheet sheet = new UIKeyframeSheet(label, IKey.constant(label), TRACK_COLORS[i % TRACK_COLORS.length], false, leaf.getTrack(), leaf);

            keyframeEditor.view.addSheet(sheet);

            if (leaf == focus)
            {
                focusSheet = sheet;
            }

            i += 1;
        }

        editor.embedView(keyframeEditor);
        keyframeEditor.view.resetView();

        if (focusSheet != null)
        {
            keyframeEditor.view.editSheet(focusSheet);
            keyframeEditor.view.getGraph().clearSelection();
        }
    }

    /**
     * Human readable track label: the property's path relative to the clip.
     */
    private static String trackLabel(Clip clip, BaseKeyframeFactoryValue<?> leaf)
    {
        DataPath path = leaf.getRelativePath(clip);

        if (path == null || path.strings.size() <= 1)
        {
            return leaf.getId();
        }

        return String.join("/", path.strings.subList(1, path.strings.size()));
    }
}
