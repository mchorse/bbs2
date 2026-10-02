package mchorse.bbs_mod.ui.framework.elements.input.keyframes.preview;

import mchorse.bbs_mod.ui.forms.editors.panels.widgets.UIBlockStateEditor;
import mchorse.bbs_mod.ui.framework.UIContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

public class BlockStateKeyframePreviewRenderer implements IKeyframePreviewRenderer<BlockState>
{
    public static final int SIZE = 16;

    @Override
    public int getWidth(UIContext context, BlockState value)
    {
        /* Blocks without an item form (air, fire, ...) draw nothing, so no card for them */
        return value.getBlock().asItem() == Items.AIR ? 0 : SIZE;
    }

    @Override
    public int getHeight(UIContext context, BlockState value)
    {
        return SIZE;
    }

    @Override
    public void render(UIContext context, BlockState value, int x, int y)
    {
        UIBlockStateEditor.renderBlockState(context, value, x, y);
    }
}
