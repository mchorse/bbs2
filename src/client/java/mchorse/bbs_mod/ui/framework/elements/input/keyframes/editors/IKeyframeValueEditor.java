package mchorse.bbs_mod.ui.framework.elements.input.keyframes.editors;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;

import java.util.function.Consumer;

/**
 * Opens a quick editor for a keyframe's value (see {@link KeyframeValueEditors}).
 * The editor passes every edited value to the callback, which applies it to the
 * keyframe selection.
 */
public interface IKeyframeValueEditor <T>
{
    public void open(UIContext context, UIKeyframeSheet sheet, T value, Consumer<T> callback);
}
