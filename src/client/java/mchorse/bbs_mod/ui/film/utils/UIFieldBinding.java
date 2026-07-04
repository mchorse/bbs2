package mchorse.bbs_mod.ui.film.utils;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.UIClipsPanel;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditor;
import mchorse.bbs_mod.ui.film.utils.keyframes.UIFilmKeyframes;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.function.Consumer;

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
        field.context((menu) -> actions(menu, editor, property));

        return field;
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
     * Whole-value edit choke point: auto-key at the playhead when the property
     * is animated, plain static set otherwise.
     */
    public static <T> void set(IUIClipsDelegate editor, BaseKeyframeFactoryValue<T> property, T value)
    {
        if (property.isAnimated())
        {
            float tick = cursorTick(editor, property);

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
    public static <T> void edit(IUIClipsDelegate editor, BaseKeyframeFactoryValue<T> property, Consumer<T> mutator)
    {
        if (property.isAnimated())
        {
            float tick = cursorTick(editor, property);

            BaseValue.edit(property, (p) -> mutator.accept(AutoKey.ensureKeyframe(p.getTrack(), tick).getValue()));
        }
        else
        {
            BaseValue.edit(property, (p) -> mutator.accept(p.getOriginalValue()));
        }
    }

    /**
     * The playhead tick in the coordinate space of the property's track (i.e.
     * relative to the owning clip, clamped to its duration).
     */
    public static float cursorTick(IUIClipsDelegate editor, BaseKeyframeFactoryValue<?> property)
    {
        Clip clip = findClip(property);

        if (clip == null)
        {
            return editor.getCursor();
        }

        return MathUtils.clamp(editor.getCursor() - clip.tick.get(), 0, clip.duration.get());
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

    private static <T> void addTrack(IUIClipsDelegate editor, BaseKeyframeFactoryValue<T> property)
    {
        float tick = cursorTick(editor, property);

        BaseValue.edit(property, (p) ->
        {
            KeyframeChannel<T> track = p.createTrack();

            /* Seed the track with the static value at the playhead, so
             * attaching a track doesn't visibly change anything */
            if (track.isEmpty())
            {
                track.insert(tick, p.getFactory().copy(p.getOriginalValue()));
            }
        });

        editTrack(editor, property);
    }

    private static void editTrack(IUIClipsDelegate editor, BaseKeyframeFactoryValue<?> property)
    {
        Clip clip = findClip(property);

        if (clip == null || !property.hasTrack())
        {
            return;
        }

        UIKeyframeEditor keyframeEditor = new UIKeyframeEditor((consumer) -> new UIFilmKeyframes(editor, consumer));

        keyframeEditor.view.single().duration(() -> clip.duration.get());

        if (editor instanceof UIClipsPanel panel && clip.getParent() instanceof Clips clips)
        {
            keyframeEditor.view.rulerRenderer((context) ->
            {
                UIReplaysEditor.renderRuler(context, keyframeEditor.view, panel, clips, clip.tick.get());
            });
        }

        keyframeEditor.view.addSheet(new UIKeyframeSheet(property.getId(), IKey.constant(property.getId()), Colors.ACTIVE, false, property.getTrack(), property));

        editor.embedView(keyframeEditor);
        keyframeEditor.view.resetView();
        keyframeEditor.view.editSheet(keyframeEditor.view.getGraph().getSheets().get(0));
        keyframeEditor.view.getGraph().clearSelection();
    }
}
