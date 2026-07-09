package mchorse.bbs_mod.settings.ui;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.Settings;
import mchorse.bbs_mod.settings.value.ValueKeyCombo;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanels;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIClickable;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.selectors.UISelectorsEditor;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class UISettingsOverlayPanel extends UIOverlayPanel
{
    private static final int SIDE_WIDTH = 130;

    public UITextbox search;
    public UIScrollView sections;
    public UIScrollView options;

    private Settings settings;
    private ValueGroup category;
    private UIIcon currentModule;
    private String filter = "";

    private final Map<String, UIIcon> moduleButtons = new HashMap<>();

    public UISettingsOverlayPanel()
    {
        super(UIKeys.CONFIG_TITLE);

        this.search = new UITextbox(100, (str) ->
        {
            this.filter = str.toLowerCase().trim();
            this.refresh();
        });
        this.search.placeholder(UIKeys.GENERAL_SEARCH);
        this.search.relative(this.content).xy(6, 6).w(SIDE_WIDTH - 12).h(20);

        this.sections = new UIScrollView(ScrollDirection.VERTICAL);
        this.sections.relative(this.content).x(4).y(34).w(SIDE_WIDTH - 8).h(1F, -38);
        this.sections.column(2).vertical().stretch().scroll().padding(2).height(16);

        this.options = new UIScrollView(ScrollDirection.VERTICAL);
        this.options.scroll.scrollSpeed = 51;
        this.options.relative(this.content).x(SIDE_WIDTH).y(0).w(1F, -SIDE_WIDTH).h(1F);
        this.options.column().scroll().vertical().stretch().padding(8).height(20);

        UIIcon defaultButton = null;
        String defaultMod = null;

        for (Settings settings : BBSMod.getSettings().modules.values())
        {
            /* Skip internal modules (e.g. section open/closed memory) that opt out of the UI */
            if (!settings.isVisible())
            {
                continue;
            }

            UIIcon icon = new UIIcon(settings.icon, (b) -> this.selectConfig(settings.getId(), b));

            icon.tooltip(L10n.lang(UIValueFactory.getTitleKey(settings)), Direction.LEFT);
            this.icons.add(icon);
            this.moduleButtons.put(settings.getId(), icon);

            if (defaultButton == null || settings.getId().equals("bbs"))
            {
                defaultButton = icon;
                defaultMod = settings.getId();
            }
        }

        this.content.add(this.search, this.sections, this.options);

        this.selectConfig(defaultMod, defaultButton);
        this.markContainer();

        /* Entity selectors are edited in the "Entity selectors" section, so
         * they have to be persisted once the settings are closed */
        this.onClose((e) -> BBSModClient.getSelectors().save());
    }

    public boolean isCurrent(ValueGroup category)
    {
        return this.filter.isEmpty() && this.category == category;
    }

    @Override
    public void applyDefaultSize()
    {
        this.w(430).h(380);
    }

    public void selectConfig(String mod, UIIcon button)
    {
        this.settings = BBSMod.getSettings().modules.get(mod);
        this.currentModule = button;
        this.filter = "";
        this.search.setText("");

        this.buildSections();
    }

    public void showCategory(String mod, String categoryId)
    {
        this.selectConfig(mod, this.moduleButtons.get(mod));

        if (this.settings != null)
        {
            ValueGroup group = this.settings.categories.get(categoryId);

            if (group != null)
            {
                this.selectCategory(group);
            }
        }
    }

    public void selectCategory(ValueGroup category)
    {
        this.category = category;

        if (!this.filter.isEmpty())
        {
            this.filter = "";
            this.search.setText("");
        }

        this.refresh();
    }

    private void buildSections()
    {
        this.sections.removeAll();
        this.category = null;

        for (ValueGroup category : this.getCategories())
        {
            if (!category.isVisible())
            {
                continue;
            }

            if (this.category == null)
            {
                this.category = category;
            }

            this.sections.add(new UISectionButton(this, category));
        }

        this.sections.resize();
        this.refresh();
    }

    public void refresh()
    {
        if (this.settings == null)
        {
            return;
        }

        this.options.removeAll();

        if (this.filter.isEmpty())
        {
            if (this.category != null)
            {
                this.options.add(new UISectionHeader(this, this.category));
                this.appendValues(this.category, false);

                if (this.category.getId().equals("entity_selectors"))
                {
                    this.options.add(new UISelectorsEditor().marginTop(8));
                }
            }
        }
        else
        {
            boolean first = true;

            for (ValueGroup category : this.getCategories())
            {
                if (!category.isVisible() || !this.hasMatch(category))
                {
                    continue;
                }

                UISectionHeader header = new UISectionHeader(this, category);

                if (!first)
                {
                    header.marginTop(16);
                }

                this.options.add(header);
                this.appendValues(category, true);

                first = false;
            }
        }

        this.options.resize();
    }

    public void applyVideoPreset(int width, int height)
    {
        BBSSettings.videoArguments.set(BBSSettings.DEFAULT_FFMPEG_ARGUMENTS);
        BBSSettings.videoWidth.set(width);
        BBSSettings.videoHeight.set(height);
        BBSSettings.videoFrameRate.set(60);

        this.refresh();
    }

    public void swapVideoResolution()
    {
        int width = BBSSettings.videoWidth.get();

        BBSSettings.videoWidth.set(BBSSettings.videoHeight.get());
        BBSSettings.videoHeight.set(width);

        this.refresh();
    }

    private List<ValueGroup> getCategories()
    {
        return new ArrayList<>(this.settings.categories.values());
    }

    private void appendValues(ValueGroup category, boolean filtered)
    {
        List<BaseValue> values = category.getAll();

        for (BaseValue value : values)
        {
            if (!this.isValueVisible(value) || (filtered && !this.matches(value)))
            {
                continue;
            }

            List<UIElement> elements = UIValueMap.create(value, this);
            boolean first = true;

            for (UIElement element : elements)
            {
                /* The first element is the setting's row (label + control); hang the
                 * reset menu off it so right-clicking anywhere in the row restores the default */
                if (first)
                {
                    this.addResetContext(element, value);
                    first = false;
                }

                this.options.add(element);
            }
        }
    }

    /**
     * Attach a right-click "Reset value" context menu to a setting's row. Only values backed by
     * a simple stored value (i.e. {@link BaseValueBasic}) know their default, so composite values
     * without one are left without the menu.
     */
    private void addResetContext(UIElement row, BaseValue value)
    {
        if (!(value instanceof BaseValueBasic<?> basic))
        {
            return;
        }

        row.context((menu) -> menu.action(Icons.REFRESH, UIKeys.CONFIG_RESET_VALUE, () ->
        {
            basic.reset();
            this.refresh();
        }));
    }

    private boolean hasMatch(ValueGroup category)
    {
        for (BaseValue value : category.getAll())
        {
            if (this.isValueVisible(value) && this.matches(value))
            {
                return true;
            }
        }

        return false;
    }

    private boolean matches(BaseValue value)
    {
        String label = this.getValueLabel(value).toLowerCase();

        return label.contains(this.filter) || value.getId().toLowerCase().contains(this.filter);
    }

    private String getValueLabel(BaseValue value)
    {
        IKey key = L10n.lang(UIValueFactory.getValueLabelKey(value));

        if (value instanceof ValueKeyCombo combo)
        {
            key = combo.get().label;
        }

        return key.get();
    }

    private boolean isValueVisible(BaseValue value)
    {
        if (!value.isVisible())
        {
            return false;
        }

        if (value == BBSSettings.editorPreviewCustomWidth || value == BBSSettings.editorPreviewCustomHeight)
        {
            return BBSSettings.editorPreviewSizeMode.get() == 1;
        }
        else if (value == BBSSettings.editorPreviewResolutionScale)
        {
            return BBSSettings.editorPreviewSizeMode.get() == 2;
        }

        return true;
    }

    @Override
    protected void renderBackground(UIContext context)
    {
        super.renderBackground(context);

        int x = this.content.area.x;
        int y = this.content.area.y;
        int ey = this.content.area.ey();

        context.batcher.box(x, y, x + SIDE_WIDTH, ey, BBSColors.a25());

        if (this.currentModule != null)
        {
            this.currentModule.area.render(context.batcher, BBSColors.primaryColor(Colors.A100));
        }
    }

    /**
     * A clickable section row in the left list — icon plus localized title,
     * highlighted with the menu gradient when it's the active section.
     */
    public static class UISectionButton extends UIClickable<UISectionButton>
    {
        private final UISettingsOverlayPanel panel;
        private final ValueGroup category;
        private final IKey label;

        public UISectionButton(UISettingsOverlayPanel panel, ValueGroup category)
        {
            super(null);

            this.panel = panel;
            this.category = category;
            this.label = L10n.lang(UIValueFactory.getCategoryTitleKey(category));
            this.callback = (b) -> panel.selectCategory(category);

            this.tooltip(L10n.lang(UIValueFactory.getCategoryTooltipKey(category)), Direction.RIGHT);
        }

        @Override
        protected UISectionButton get()
        {
            return this;
        }

        @Override
        protected void renderSkin(UIContext context)
        {
            Icon icon = this.category.icon != null ? this.category.icon : this.panel.settings.icon;

            if (this.panel.isCurrent(this.category))
            {
                UIDashboardPanels.renderHighlight(context.batcher, this.area, Direction.LEFT);
            }
            else if (this.hover)
            {
                this.area.render(context.batcher, Colors.setA(Colors.WHITE, 0.1F));
            }

            context.batcher.icon(icon, Colors.WHITE, this.area.x + 5, this.area.my(), 0F, 0.5F);

            FontRenderer font = context.batcher.getFont();
            String label = font.limitToWidth(this.label.get(), this.area.w - 28);

            context.batcher.text(label, this.area.x + 23, this.area.my(font.getHeight()), Colors.WHITE, true);
        }
    }

    /**
     * The page header above a section's options — icon, title and a divider
     * underline.
     */
    public static class UISectionHeader extends UIElement
    {
        /* Atlas icons draw a 12x12 glyph centered in a 16x16 sprite, so there are 2px of transparent
         * padding on each edge. We nudge icons by this much so their visible edge lands where intended. */
        private static final int ICON_VISUAL_INSET = 3;

        private final ValueGroup category;
        private final IKey label;

        public UISectionHeader(UISettingsOverlayPanel panel, ValueGroup category)
        {
            this.category = category;
            this.label = L10n.lang(UIValueFactory.getCategoryTitleKey(category));

            this.h(18);

            if (category.getId().equals("video"))
            {
                UIIcon presets = new UIIcon(Icons.FILM, (b) -> b.getContext().replaceContextMenu((menu) ->
                {
                    menu.action(Icons.FILM, UIKeys.VIDEO_SETTINGS_PRESETS_720p, () -> panel.applyVideoPreset(1280, 720));
                    menu.action(Icons.FILM, UIKeys.VIDEO_SETTINGS_PRESETS_1080P, () -> panel.applyVideoPreset(1920, 1080));
                    menu.action(Icons.FILM, UIKeys.VIDEO_SETTINGS_PRESETS_1080P_SQUARE, () -> panel.applyVideoPreset(1080, 1080));
                    menu.action(Icons.FILM, UIKeys.VIDEO_SETTINGS_PRESETS_1440P, () -> panel.applyVideoPreset(2560, 1440));
                    menu.action(Icons.FILM, UIKeys.VIDEO_SETTINGS_PRESETS_4K, () -> panel.applyVideoPreset(3840, 2160));
                }));
                UIIcon swap = new UIIcon(Icons.EXCHANGE, (b) -> panel.swapVideoResolution());

                swap.tooltip(UIKeys.VIDEO_SETTINGS_SWAP);
                swap.wh(16, 16);
                presets.tooltip(UIKeys.GENERAL_PRESETS);
                presets.wh(16, 16);

                UIElement row = UI.row(swap, presets);

                /* Same 2px sprite-padding compensation as the title icon, nudging the visible glyphs
                 * back out to their intended right margin */
                row.relative(this).x(1F, ICON_VISUAL_INSET - 4).y(0.5F, -1).wh(32, 16).anchor(1F, 0.5F);
                this.add(row);
            }
        }

        @Override
        public void render(UIContext context)
        {
            FontRenderer font = context.batcher.getFont();
            int x = this.area.x;

            if (this.category.icon != null)
            {
                /* Left-anchored, the glyph would render 2px in from area.x; nudge the icon and the
                 * title left so the icon's visible left edge sits flush on the divider */
                x -= ICON_VISUAL_INSET;
                context.batcher.icon(this.category.icon, Colors.WHITE, x, this.area.my() - 1, 0F, 0.5F);
                x += 20;
            }

            context.batcher.text(this.label.get(), x, this.area.my(font.getHeight()) - 1, Colors.WHITE, true);
            context.batcher.box(this.area.x, this.area.ey() - 1, this.area.ex(), this.area.ey(), BBSColors.a100());

            super.render(context);
        }
    }
}
