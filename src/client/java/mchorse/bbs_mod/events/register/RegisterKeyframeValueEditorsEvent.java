package mchorse.bbs_mod.events.register;

import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.editors.IKeyframeValueEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.editors.KeyframeValueEditors;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

import java.util.function.Predicate;

/**
 * Posted right after BBS registered its own quick keyframe value editors. An editor
 * can be registered for every keyframe of a factory, or for the sheets a predicate
 * accepts (a particular form property), which go ahead of the factory editors.
 */
public class RegisterKeyframeValueEditorsEvent
{
    public void register(IKeyframeFactory factory, IKeyframeValueEditor editor)
    {
        KeyframeValueEditors.register(factory, editor);
    }

    public void register(Predicate<UIKeyframeSheet> sheets, IKeyframeValueEditor editor)
    {
        KeyframeValueEditors.register(sheets, editor);
    }
}
