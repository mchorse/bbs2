package mchorse.bbs_mod.ui.framework.elements.input;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.value.ValueKeyCombo;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.keys.Keybind;
import mchorse.bbs_mod.ui.utils.keys.KeybindSettings;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.graphics.window.BBSInput;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class UIKeybinds extends UIScrollView
{
    public Map<String, KeybindCategory> keybinds = new HashMap<>();

    /**
     * Clickable rows recorded during the last render, in this scroll view's content space (i.e. the
     * same coordinates {@link #preRender(UIContext)} draws with, mouse included).
     */
    private final List<KeybindRegion> regions = new ArrayList<>();

    public UIKeybinds()
    {
        super();

        this.markContainer();
        this.scroll.opposite = true;
        this.scroll.cancelScrolling();
    }

    public void addKeybind(Keybind keybind)
    {
        IKey categoryKey = keybind.getCategory();
        KeybindCategory category = this.keybinds.get(categoryKey.get());

        if (category == null)
        {
            category = new KeybindCategory(categoryKey);
            this.keybinds.put(categoryKey.get(), category);
        }

        category.add(keybind);
    }

    public void clear()
    {
        this.keybinds.clear();
        this.regions.clear();
    }

    /**
     * The setting that persists this keybind, or null if it isn't a registered (rebindable) keybind.
     */
    private ValueKeyCombo getValue(Keybind keybind)
    {
        return KeybindSettings.getValue(keybind.getCombo());
    }

    private void addRegion(Keybind keybind, ValueKeyCombo value, int x1, int y1, int x2, int y2)
    {
        this.regions.add(new KeybindRegion(keybind, value, x1, y1, x2, y2));
    }

    private KeybindRegion findRegion(int x, int y)
    {
        for (KeybindRegion region : this.regions)
        {
            if (x >= region.x1 && x <= region.x2 && y >= region.y1 && y <= region.y2)
            {
                return region;
            }
        }

        return null;
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton != 0)
        {
            return super.subMouseClicked(context);
        }

        /* Shift the mouse into content space (matching how the rows were recorded) before testing */
        this.apply(context);
        KeybindRegion region = this.findRegion(context.mouseX, context.mouseY);
        this.unapply(context);

        if (region != null)
        {
            UIKeybindEditorOverlay.open(context, region.value);

            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public void render(UIContext context)
    {
        int cx = 40;

        context.batcher.box(this.area.x, this.area.y, cx, this.area.ey(), Colors.A75);
        context.batcher.gradientHBox(cx, this.area.y, this.area.ex(), this.area.ey(), Colors.A75, 0);

        super.render(context);
    }

    @Override
    protected void preRender(UIContext context)
    {
        super.preRender(context);

        int x = this.area.x + 10;
        int y = this.area.y + 10;
        int i = 0;

        this.regions.clear();

        KeybindCategory general = this.keybinds.get("");

        i = general == null ? i : general.render(context, this, x, y, i) + 10;

        for (KeybindCategory category : this.keybinds.values())
        {
            if (category != general)
            {
                i = category.render(context, this, x, y, i) + 10;
            }
        }

        this.scroll.scrollSize = i + 3;
        this.scroll.clamp();
    }

    /**
     * A recorded clickable keybind row along with the setting that persists it.
     */
    private static class KeybindRegion
    {
        public final Keybind keybind;
        public final ValueKeyCombo value;
        public final int x1, y1, x2, y2;

        public KeybindRegion(Keybind keybind, ValueKeyCombo value, int x1, int y1, int x2, int y2)
        {
            this.keybind = keybind;
            this.value = value;
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
        }
    }

    public static class KeybindCategory
    {
        public IKey title;
        public List<Keybind> keybinds = new ArrayList<>();
        public boolean shouldClean;

        public KeybindCategory(IKey title)
        {
            this.title = title;
        }

        public void add(Keybind keybind)
        {
            if (this.shouldClean)
            {
                this.keybinds.clear();
                this.shouldClean = false;
            }

            this.keybinds.add(keybind);
        }

        public int render(UIContext context, UIKeybinds parent, int x, int y, int i)
        {
            int color = Colors.A100 | BBSSettings.primaryColor.get();

            String title = this.title.get();
            FontRenderer font = context.batcher.getFont();

            if (!title.isEmpty())
            {
                context.batcher.box(x - 10, y + i - 2, x + font.getWidth(title) + 2, y + i + font.getHeight() + 2, color);
                context.batcher.text(title, x, y + i);
                i += 14;
            }

            for (Keybind keybind : this.keybinds)
            {
                String combo = keybind.getKeyCombo();
                String label = keybind.getLabel().get();
                int w = font.getWidth(combo);

                ValueKeyCombo value = parent.getValue(keybind);
                int rowX1 = x - 2;
                int rowY1 = y + i - 2;
                int rowX2 = x + w + 5 + font.getWidth(label) + 2;
                int rowY2 = y + i + font.getHeight() + 2;

                /* Only registered keybinds can be rebound; the rest stay as plain read-only rows */
                boolean editable = value != null;
                boolean hover = editable
                    && context.mouseX >= rowX1 && context.mouseX <= rowX2
                    && context.mouseY >= rowY1 && context.mouseY <= rowY2;

                if (hover)
                {
                    context.batcher.box(rowX1, rowY1, rowX2, rowY2, Colors.A50 | BBSSettings.primaryColor.get());
                    context.requestCursor(BBSInput.HAND_CURSOR);
                }

                context.batcher.box(x - 2, y + i - 2, x + w + 2, y + i + font.getHeight() + 2, color);
                context.batcher.text(combo, x, y + i);
                context.batcher.textShadow(label, x + w + 5, y + i, hover ? Colors.lerpRGB(Colors.WHITE, BBSSettings.primaryColor.get(), 0.2F) : Colors.WHITE);

                if (editable)
                {
                    parent.addRegion(keybind, value, rowX1, rowY1, rowX2, rowY2);
                }

                i += 14;
            }

            return i;
        }
    }
}
