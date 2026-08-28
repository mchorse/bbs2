package mchorse.bbs_mod.ui.forms.editors.panels.widgets;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.bindings.IBinding;
import mchorse.bbs_mod.ui.framework.elements.bindings.Sync;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.KeyframeAccent;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.function.Consumer;

public class UIItemStack extends UIElement
{
    private Consumer<ItemStack> callback;
    private ItemStack stack;
    private boolean opened;

    public UIItemStack(Consumer<ItemStack> callback)
    {
        this.stack = ItemStack.EMPTY;
        this.callback = callback;

        this.context((menu) ->
        {
            menu.action(Icons.CLOSE, UIKeys.ITEM_STACK_CONTEXT_RESET, () ->
            {
                if (this.callback != null)
                {
                    this.callback.accept(ItemStack.EMPTY);
                }

                this.setStack(ItemStack.EMPTY);
            });

            if (!this.stack.isEmpty())
            {
                menu.action(Icons.PLAYER, UIKeys.ITEM_STACK_CONTEXT_GIVE, () -> giveToPlayer(this.stack));
            }
        });

        this.h(UIConstants.CONTROL_HEIGHT);
    }

    public void setStack(ItemStack stack)
    {
        this.stack = stack == null ? ItemStack.EMPTY : stack.copy();
    }

    /** Bind this slot to an item stack property (see UITrackpad.bind for the contract). */
    public UIItemStack bind(IBinding<ItemStack> binding)
    {
        this.callback = binding::commit;

        this.accent(binding::accent);

        Sync<ItemStack> sync = new Sync<>(binding, this::isOpened, this::setStack);

        this.add(sync);
        sync.refresh();

        return this;
    }

    /** Whether the item picker overlay is currently open off this slot. */
    public boolean isOpened()
    {
        return this.opened;
    }

    protected boolean subMouseClicked(UIContext context)
    {
        if (this.area.isInside(context) && context.mouseButton == 0)
        {
            this.opened = true;

            UIUnifiedPickOverlayPanel panel = UIUnifiedPickOverlayPanel.forItem((i) ->
            {
                if (this.callback != null)
                {
                    this.callback.accept(i);
                }

                this.setStack(i);
            }, this.stack);

            panel.onClose((a) -> this.opened = false);

            UIOverlay.addOverlay(this.getContext(), panel);
            UIUtils.playClick();

            return true;
        }
        else
        {
            return super.subMouseClicked(context);
        }
    }

    public void render(UIContext context)
    {
        KeyframeAccent accent = this.getAccent();

        /* Match the trackpad's input styling: a flat fill of the shared input surface tone
         * (washed by the keyframe accent), instead of the old bright vanilla-slot gray. */
        this.area.render(context.batcher, accent.wash(BBSColors.inputSurface()));

        renderItemStack(context, this.stack, this.area.mx() - 8, this.area.my() - 8);

        /* Framing outline: a soft white edge by default, brightening while hovered, and the
         * primary color while the item picker overlay is open. */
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

    /**
     * Render an item stack (the icon plus its count/durability decorations) with the
     * given top-left corner in UI space. This is the shared item drawing used by the
     * slot widgets and the keyframe value previews.
     */
    public static void renderItemStack(UIContext context, ItemStack stack, int x, int y)
    {
        if (stack == null || stack.isEmpty())
        {
            return;
        }

        MatrixStack matrices = context.batcher.getContext().getMatrices();
        CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();

        matrices.push();
        consumers.setUI(true);
        context.batcher.getContext().drawItem(stack, x, y);
        context.batcher.getContext().drawItemInSlot(context.batcher.getFont().getRenderer(), stack, x, y);
        consumers.setUI(false);
        matrices.pop();

        RenderStates.depthAlways();
    }

    /**
     * Delivers {@code stack} to the local player via the vanilla {@code /give} command,
     * preserving count and NBT (custom name, enchantments, etc.). Silently ignored if the
     * stack is empty or the player has no active network connection. Requires the player
     * to have sufficient permissions for {@code /give}.
     */
    static void giveToPlayer(ItemStack stack)
    {
        if (stack == null || stack.isEmpty())
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.player == null || mc.player.networkHandler == null)
        {
            return;
        }

        Identifier id = Registries.ITEM.getId(stack.getItem());
        StringBuilder command = new StringBuilder("give @s ").append(id);
        NbtComponent customData = stack.get(DataComponentTypes.CUSTOM_DATA);

        if (customData != null && !customData.isEmpty())
        {
            command.append("[minecraft:custom_data=").append(customData.getNbt()).append(']');
        }

        command.append(' ').append(stack.getCount());

        mc.player.networkHandler.sendChatCommand(command.toString());
    }
}