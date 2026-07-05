package mchorse.bbs_mod.ui.forms.editors.panels.widgets;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.KeyframeAccent;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.lwjgl.opengl.GL11;

import java.util.function.Consumer;

public class UIBlockStateEditor extends UIElement
{
    /** Opaque light gray fill of the slot's interior (Minecraft's GUI slot background). */
    private static final int SLOT_FILL = 0xFFC6C6C6;

    private final Consumer<BlockState> callback;
    private BlockState blockState;
    private boolean opened;

    public UIBlockStateEditor(Consumer<BlockState> callback)
    {
        this.callback = callback;
        this.blockState = Blocks.AIR.getDefaultState();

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
        this.blockState = blockState == null ? Blocks.AIR.getDefaultState() : blockState;
    }

    /** Whether the block picker overlay is currently open off this slot. */
    public boolean isOpened()
    {
        return this.opened;
    }

    private void acceptBlockState(BlockState blockState)
    {
        this.blockState = blockState == null ? Blocks.AIR.getDefaultState() : blockState;

        if (this.callback != null)
        {
            this.callback.accept(this.blockState);
        }
    }

    @Override
    public void render(UIContext context)
    {
        KeyframeAccent accent = this.getAccent();
        int border = this.opened ? Colors.A100 | BBSSettings.primaryColor.get() : Colors.WHITE;

        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), border);
        context.batcher.box(this.area.x + 1, this.area.y + 1, this.area.ex() - 1, this.area.ey() - 1, accent.wash(SLOT_FILL));

        ItemStack stack = new ItemStack(this.blockState.getBlock().asItem());

        if (!stack.isEmpty())
        {
            MatrixStack matrices = context.batcher.getContext().getMatrices();
            CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();

            matrices.push();
            consumers.setUI(true);
            context.batcher.getContext().drawItem(stack, this.area.mx() - 8, this.area.my() - 8);
            context.batcher.getContext().drawItemInSlot(context.batcher.getFont().getRenderer(), stack, this.area.mx() - 8, this.area.my() - 8);
            consumers.setUI(false);
            matrices.pop();

            RenderSystem.depthFunc(GL11.GL_ALWAYS);
        }

        /* Keyframe accent: outline the slot to pair with the fill wash (blue when animated, yellow on a keyframe). */
        this.renderAccentBorder(context);

        super.render(context);
    }
}