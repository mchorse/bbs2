package mchorse.bbs_mod.ui.framework.elements.input.keyframes.preview;

import net.minecraft.item.Item;
import mchorse.bbs_mod.ui.forms.editors.panels.widgets.UIBlockStateEditor;
import mchorse.bbs_mod.ui.framework.UIContext;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Items;

public class BlockStateKeyframePreviewRenderer implements IKeyframePreviewRenderer<IBlockState>
{
    public static final int SIZE = 16;

    @Override
    public int getWidth(UIContext context, IBlockState value)
    {
        /* Blocks without an item form (air, fire, ...) draw nothing, so no card for them */
        return Item.getItemFromBlock(value.getBlock()) == Items.AIR ? 0 : SIZE;
    }

    @Override
    public int getHeight(UIContext context, IBlockState value)
    {
        return SIZE;
    }

    @Override
    public void render(UIContext context, IBlockState value, int x, int y)
    {
        UIBlockStateEditor.renderBlockState(context, value, x, y);
    }
}
