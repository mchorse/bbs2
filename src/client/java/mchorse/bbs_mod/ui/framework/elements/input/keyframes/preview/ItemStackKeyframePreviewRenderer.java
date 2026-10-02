package mchorse.bbs_mod.ui.framework.elements.input.keyframes.preview;

import mchorse.bbs_mod.ui.forms.editors.panels.widgets.UIItemStack;
import mchorse.bbs_mod.ui.framework.UIContext;
import net.minecraft.world.item.ItemStack;

public class ItemStackKeyframePreviewRenderer implements IKeyframePreviewRenderer<ItemStack>
{
    public static final int SIZE = 16;

    @Override
    public int getWidth(UIContext context, ItemStack value)
    {
        /* An empty stack draws nothing, so an empty card would be shown otherwise */
        return value.isEmpty() ? 0 : SIZE;
    }

    @Override
    public int getHeight(UIContext context, ItemStack value)
    {
        return SIZE;
    }

    @Override
    public void render(UIContext context, ItemStack value, int x, int y)
    {
        UIItemStack.renderItemStack(context, value, x, y);
    }
}
