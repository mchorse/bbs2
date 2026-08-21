package mchorse.bbs_mod.ui.film.utils;

import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

/**
 * The multi-edit primitive: writes an edited value into the keyframe at the
 * playhead and, in multi-edit mode, also adds the edit's difference to every
 * other selected keyframe of the same track (Blender-style selection-wide
 * editing, same delta semantics as dragging keyframes in the curve editor).
 * Only numeric tracks fan out; compound and non-numeric values stay untouched.
 * Callers invoke this inside their channel's {@link BaseValue#edit} bracket,
 * so the fanned writes share the edit's undo entry and sync batch.
 */
public class MultiEdit
{
    public static <T> void setValue(ICursor cursor, KeyframeChannel<T> channel, Keyframe<T> keyframe, T value)
    {
        if (cursor.isMultiEdit() && KeyframeFactories.isNumeric(channel.getFactory()))
        {
            UIKeyframeSheet sheet = cursor.findSheet(channel);

            if (sheet != null)
            {
                /* The row's selection shifts by the difference between the new value
                 * and the keyframe's previous one; the edited keyframe itself (when
                 * selected) is overwritten with the exact value below */
                sheet.setValue(value, keyframe.getValue(), false);
            }
        }

        keyframe.setValue(channel.getFactory().copy(value));
    }
}
