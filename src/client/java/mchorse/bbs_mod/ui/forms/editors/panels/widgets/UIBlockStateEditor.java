package mchorse.bbs_mod.ui.forms.editors.panels.widgets;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.KeyframeAccent;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.util.function.Consumer;

public class UIBlockStateEditor extends UIElement
{
    private final Consumer<BlockState> callback;
    private BlockState blockState;
    private boolean opened;

    public UIBlockStateEditor(Consumer<BlockState> callback)
    {
        this.callback = callback;
        this.blockState = Blocks.AIR.defaultBlockState();

        this.context((menu) ->
        {
            Item item = this.blockState.getBlock().asItem();

            if (item != Items.AIR)
            {
                menu.action(Icons.PLAYER, UIKeys.ITEM_STACK_CONTEXT_GIVE, () -> UIItemStack.giveToPlayer(new ItemStack(item)));
            }
        });

        this.h(UIConstants.CONTROL_HEIGHT);
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (this.area.isInside(context) && context.mouseButton == 0)
        {
            this.opened = true;

            UIUnifiedPickOverlayPanel panel = UIUnifiedPickOverlayPanel.forBlock((state) ->
            {
                this.acceptBlockState(state);
            }, this.blockState);

            panel.onClose((a) -> this.opened = false);
            UIOverlay.addOverlay(this.getContext(), panel);
            UIUtils.playClick();

            return true;
        }

        return super.subMouseClicked(context);
    }

    public void setBlockState(BlockState blockState)
    {
        this.blockState = blockState == null ? Blocks.AIR.defaultBlockState() : blockState;
    }

    /** Whether the block picker overlay is currently open off this slot. */
    public boolean isOpened()
    {
        return this.opened;
    }

    private void acceptBlockState(BlockState blockState)
    {
        this.blockState = blockState == null ? Blocks.AIR.defaultBlockState() : blockState;

        if (this.callback != null)
        {
            this.callback.accept(this.blockState);
        }
    }

    public static void renderBlockState(UIContext context, BlockState blockState, int x, int y)
    {
        if (blockState == null)
        {
            return;
        }

        UIItemStack.renderItemStack(context, new ItemStack(blockState.getBlock().asItem()), x, y);
    }

    @Override
    public void render(UIContext context)
    {
        KeyframeAccent accent = this.getAccent();

        /* Match the trackpad's input styling: a flat fill of the shared input surface tone
         * (washed by the keyframe accent), instead of the old bright vanilla-slot gray. */
        this.area.render(context.batcher, accent.wash(BBSColors.inputSurface()));

        renderBlockState(context, this.blockState, this.area.mx() - 8, this.area.my() - 8);

        /* Framing outline: a soft white edge by default, brightening while hovered, and the
         * primary color while the block picker overlay is open. */
        if (this.opened || this.area.isInside(context))
        {
            int outline = this.opened
                ? Colors.opaque(BBSSettings.primaryColor.get())
                : Colors.setA(Colors.WHITE, 0.2F);

            context.batcher.outline(this.area.x, this.area.y, this.area.ex(), this.area.ey(), outline);
        }

        /* Keyframe accent: outline the slot to pair with the fill wash (blue when animated, yellow on a keyframe). */
        this.renderAccentBorder(context);

        super.render(context);
    }
}