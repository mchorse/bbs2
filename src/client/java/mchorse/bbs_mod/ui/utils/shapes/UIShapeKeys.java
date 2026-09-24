package mchorse.bbs_mod.ui.utils.shapes;

import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.presets.UIDataContextMenu;
import mchorse.bbs_mod.utils.pose.ShapeKeysManager;

import java.util.Set;
import java.util.function.Consumer;

public class UIShapeKeys extends UIElement
{
    public UILabel title;
    public UIStringList list;
    public UITrackpad value;

    private String lastKey = "";
    private String group = "";
    private ShapeKeys shapeKeys;
    private final Consumer<ShapeKeys> callback;

    public UIShapeKeys(Consumer<ShapeKeys> callback)
    {
        this.callback = callback;

        this.list = new UIStringList((l) -> this.pick(l.isEmpty() ? null : l.get(0), false));
        this.list.background().h(this.list.scroll.scrollItemSize * 6);
        this.list.cancelScrolling();
        this.list.multi();
        this.list.context(() -> new UIDataContextMenu(ShapeKeysManager.INSTANCE, group, () -> this.shapeKeys.toData(), (data) ->
        {
            String current = this.list.getCurrentFirst();

            this.changedShapeKeys(() -> this.shapeKeys.fromData(data));
            this.pick(current, true);
        }).tooltips("_CopyShapeKeys",
            UIKeys.SHAPE_KEYS_CONTEXT_COPY,
            UIKeys.SHAPE_KEYS_CONTEXT_PASTE,
            UIKeys.SHAPE_KEYS_CONTEXT_RESET,
            UIKeys.SHAPE_KEYS_CONTEXT_SAVE,
            UIKeys.SHAPE_KEYS_CONTEXT_NAME
        ));
        this.value = new UITrackpad((v) -> this.setValue(v.floatValue()));
        this.title = UI.label(UIKeys.SHAPE_KEYS_TITLE);

        this.column().vertical().stretch();

        this.add(this.title, this.list, this.value);
    }

    public void setShapeKeys(String group, Set<String> keys, ShapeKeys shapeKeys)
    {
        this.group = group;
        this.shapeKeys = shapeKeys;

        this.list.clear();
        this.list.add(keys);
        this.list.sort();

        boolean hasKeys = !this.list.getList().isEmpty();

        this.value.setVisible(hasKeys);

        if (hasKeys)
        {
            this.pick(this.list.getList().get(0), true);
        }
    }

    public void setShapeKeys(ShapeKeys shapeKeys)
    {
        this.shapeKeys = shapeKeys;

        String current = this.list.getCurrentFirst();

        if (current != null)
        {
            this.pick(current, false);
        }
    }

    protected void changedShapeKeys(Runnable runnable)
    {
        if (runnable != null)
        {
            if (this.callback != null)
            {
                this.shapeKeys = this.shapeKeys.copy();
            }

            runnable.run();

            if (this.callback != null)
            {
                this.callback.accept(this.shapeKeys);
            }
        }
    }

    protected void setValue(float v)
    {
        this.changedShapeKeys(() ->
        {
            Float original = this.shapeKeys.shapeKeys.getOrDefault(this.lastKey, 0F);
            float delta = v - original;

            for (String s : this.list.getCurrent())
            {
                Float value = this.shapeKeys.shapeKeys.getOrDefault(s, 0F);

                this.shapeKeys.shapeKeys.put(s, value + delta);
            }
        });
    }

    private void pick(String key, boolean select)
    {
        this.lastKey = key;

        this.value.setEnabled(key != null);

        if (key == null)
        {
            return;
        }

        this.value.setValue(this.shapeKeys.shapeKeys.getOrDefault(key, 0F));

        if (select)
        {
            this.list.setCurrentScroll(key);
        }
    }
}
