package mchorse.bbs_mod.ui.framework.elements.input;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.settings.value.ValueKeyCombo;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.EventPropagation;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.util.math.MatrixStack;

/**
 * Full-screen modal for rebinding a keybind. It dims the screen, prompts the user to press a key
 * combination and echoes the held keys live beneath the prompt. The capture itself is delegated to
 * a hidden {@link UIKeybind} in reading mode, so this overlay shares the exact accumulate-keys-then-
 * apply-on-release behaviour of the inline keybind input; here we only draw the prompt and, on
 * completion, copy the resulting combo into the {@link ValueKeyCombo} that persists it.
 */
public class UIKeybindEditorOverlay extends UIElement
{
    /** Font scale for the live held-keys label */
    private static final int COMBO_SCALE = 2;

    /** Equal vertical gap between the prompt, the held keys and the hint */
    private static final int GAP = 12;

    private final ValueKeyCombo value;
    private final UIKeybind capture;

    public static void open(UIContext context, ValueKeyCombo value)
    {
        UIKeybindEditorOverlay overlay = new UIKeybindEditorOverlay(value);

        overlay.full(context.menu.overlay);
        context.menu.overlay.add(overlay);
        context.menu.overlay.resize();
    }

    public UIKeybindEditorOverlay(ValueKeyCombo value)
    {
        super();

        this.value = value;

        /* The hidden reader drives the capture; it renders nothing since this overlay draws the
         * prompt. It stays enabled (thus visible) so it keeps receiving key events. */
        this.capture = new UIKeybind((combo) -> this.apply(combo))
        {
            @Override
            public void render(UIContext context)
            {}
        };
        this.capture.reading = true;
        this.capture.combo.keys.clear();

        this.add(this.capture);

        this.eventPropagataion(EventPropagation.BLOCK).markContainer();
    }

    private void apply(KeyCombo combo)
    {
        /* An empty combo means the capture was cancelled (Escape) — leave the binding untouched */
        if (this.value != null && !combo.keys.isEmpty())
        {
            combo.sortModifiers();
            this.value.set(combo);
        }

        this.removeFromParent();
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        /* Clicking anywhere cancels the rebind */
        this.removeFromParent();

        return true;
    }

    @Override
    public void render(UIContext context)
    {
        this.area.render(context.batcher, Colors.A75);

        FontRenderer font = context.batcher.getFont();
        int lineHeight = font.getHeight();
        int comboHeight = lineHeight * COMBO_SCALE;

        boolean empty = this.capture.combo.keys.isEmpty();
        String title = UIKeys.KEYS_EDITOR_PRESS.get();
        String hint = UIKeys.KEYS_EDITOR_HINT.get();
        String combo = empty ? "..." : this.capture.combo.getKeyCombo();
        int comboColor = empty ? Colors.setA(Colors.WHITE, 0.5F) : BBSColors.primaryColor(Colors.A100);

        /* Stack the three labels with an equal gap between each */
        int totalHeight = lineHeight + GAP + comboHeight + GAP + lineHeight;
        int cx = this.area.mx();
        int titleY = this.area.my() - totalHeight / 2;
        int comboY = titleY + lineHeight + GAP;
        int hintY = comboY + comboHeight + GAP;

        context.batcher.textShadow(title, cx - font.getWidth(title) / 2, titleY);
        this.renderCombo(context, combo, cx, comboY, comboColor);
        context.batcher.text(hint, cx - font.getWidth(hint) / 2, hintY, Colors.setA(Colors.WHITE, 0.6F));

        super.render(context);
    }

    /**
     * Draw the held-keys label at {@link #COMBO_SCALE}× via a scaled matrix, centered horizontally.
     */
    private void renderCombo(UIContext context, String combo, int cx, int y, int color)
    {
        MatrixStack matrices = context.batcher.getContext().getMatrices();
        int width = context.batcher.getFont().getWidth(combo);

        matrices.push();
        matrices.translate((float) (cx - width), (float) y, 0F);
        matrices.scale(COMBO_SCALE, COMBO_SCALE, 1F);
        context.batcher.textShadow(combo, 0, 0, color);
        matrices.pop();
    }
}
