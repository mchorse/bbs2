package mchorse.bbs_mod.ui.framework.elements.input.keyframes;

import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Hosts a {@link UIKeyframes} dope sheet and carries its selection undo state.
 * Keyframe values are edited elsewhere — the film's unified properties panel,
 * the form editor's own panels (via {@link mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding}),
 * and the model editor's inline MoLang fields — so this is just the timeline plus
 * the undo plumbing.
 */
public class UIKeyframeEditor extends UIElement
{
    public UIKeyframes view;

    public UIKeyframeEditor(Function<Consumer<Keyframe>, UIKeyframes> factory)
    {
        this(factory, null);
    }

    public UIKeyframeEditor(Function<Consumer<Keyframe>, UIKeyframes> factory, Consumer<Keyframe> onClick)
    {
        this.view = factory.apply((keyframe) -> {});

        if (onClick != null)
        {
            this.view.onClick(onClick);
        }

        this.add(this.view.full(this).w(1F));
    }

    @Override
    public void applyUndoData(MapType data)
    {
        super.applyUndoData(data);

        KeyframeState state = new KeyframeState();

        state.extra = data.getMap("extra");

        for (BaseType type : data.getList("selection"))
        {
            state.selected.add(DataStorageUtils.intListFromData(type));
        }

        this.view.applyState(state);
    }

    @Override
    public void collectUndoData(MapType data)
    {
        super.collectUndoData(data);

        KeyframeState keyframeState = this.view.cacheState();
        ListType selection = new ListType();

        for (List<Integer> integers : keyframeState.selected)
        {
            selection.add(DataStorageUtils.intListToData(integers));
        }

        data.put("extra", keyframeState.extra);
        data.put("selection", selection);
    }
}
