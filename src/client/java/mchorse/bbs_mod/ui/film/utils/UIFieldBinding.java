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
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.utils.KeyframeAccent;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.AnimationEvaluator;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIFieldBinding
{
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

    public static KeyframeAccent accentAt(ICursor cursor, BaseKeyframeFactoryValue<?> property)
    {
        if (property == null || !property.isAnimated())
        {
            return KeyframeAccent.NONE;
        }

        int tick = (int) cursorTick(cursor, property);

        return hasKeyframeAt(property, tick) ? KeyframeAccent.KEYFRAME : KeyframeAccent.KEYFRAMABLE;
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

    public static <T> void set(ICursor cursor, BaseKeyframeFactoryValue<T> property, T value)
    {
        if (property.isAnimated() || cursor.isAutoKey())
        {
            float tick = cursorTick(cursor, property);
            boolean created = !property.hasTrack();

            BaseValue.edit(property, (p) ->
            {
                Keyframe<T> keyframe = ensureAutoKey(p, tick);

                MultiEdit.setValue(cursor, p.getTrack(), keyframe, value);
            });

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

    private static <V> Keyframe<V> ensureAutoKey(BaseKeyframeFactoryValue<V> property, float tick)
    {
        if (!property.hasTrack())
        {
            KeyframeChannel<V> track = property.createTrack();

            track.insert(tick, property.getFactory().copy(property.getOriginalValue()));
        }

        return AutoKey.ensureKeyframe(property.getTrack(), tick);
    }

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

    public static <T> void attachTrack(ICursor cursor, BaseKeyframeFactoryValue<T> property)
    {
        attachTrack(cursor, property, null);
    }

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

    public static <T> void addTrack(IUIClipsDelegate editor, BaseKeyframeFactoryValue<T> property)
    {
        attachTrack(editor, property);
        markTracksChanged(editor);
        revealInDopesheet(editor, property);
    }

    public static void replayAddTrack(UIFilmPanel panel, BaseKeyframeFactoryValue<?> property)
    {
        attachTrack(panel, property);
        panel.getEditorState().markTracksChanged();
    }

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

    private static void insertKeyframe(ICursor cursor, BaseKeyframeFactoryValue<?> property)
    {
        float tick = cursorTick(cursor, property);

        BaseValue.edit(property, (p) -> AutoKey.ensureKeyframe(p.getTrack(), tick));
    }

    private static void editTrack(IUIClipsDelegate editor, BaseKeyframeFactoryValue<?> property)
    {
        revealInDopesheet(editor, property);
    }

    private static void revealInDopesheet(IUIClipsDelegate editor, BaseKeyframeFactoryValue<?> property)
    {
        if (editor instanceof UIClipsPanel panel)
        {
            panel.filmPanel.replayEditor.focusClipTrack(property);
        }
    }

    public static void markTracksChanged(IUIClipsDelegate editor)
    {
        if (editor instanceof UIClipsPanel panel)
        {
            panel.filmPanel.getEditorState().markTracksChanged();
        }
    }

    public static List<BaseKeyframeFactoryValue<?>> collectTracked(BaseValue root)
    {
        return AnimationEvaluator.collectTracked(root);
    }
}
