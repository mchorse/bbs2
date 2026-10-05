package mchorse.bbs_mod.ui.forms;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.categories.FormCategory;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.categories.UIFormCategory;
import mchorse.bbs_mod.ui.forms.categories.UIRecentFormCategory;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.morphing.UIMorphFormCategoryFilterOverlayPanel;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.renderer.RenderHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class UIFormList extends UIElement
{
    public IUIFormList palette;
    public Runnable doubleClick;

    public UIScrollView forms;

    public UIElement bar;
    public UITextbox search;
    public UIIcon edit;
    public UIIcon close;
    public UIIcon categoryFilter;
    public UIIcon collapseAll;
    public UIIcon expandAll;

    private UIFormCategory recent;
    private List<UIFormCategory> categories = new ArrayList<>();
    private Form hoveredForm;

    private long lastUpdate;
    private int lastScroll;
    private boolean pendingScrollToSelected;

    /* Dragging */
    private int dragX;
    private int dragY;
    private boolean dragging;
    private UIFormCategory draggedCategory;
    private Form draggedForm;

    public UIFormList(IUIFormList palette)
    {
        this.palette = palette;
        this.doubleClick = palette::exit;

        int margin = UIConstants.MARGIN;

        this.forms = new UIScrollView();
        this.forms.column(UIConstants.MARGIN).vertical().stretch().scroll();
        this.forms.scroll.cancelScrolling();
        this.bar = new UIElement();
        this.search = new UITextbox(100, this::onSearchQuery).placeholder(UIKeys.FORMS_LIST_SEARCH);
        this.edit = new UIIcon(Icons.EDIT, this::edit);
        this.edit.tooltip(UIKeys.FORMS_LIST_EDIT, Direction.BOTTOM);
        this.close = new UIIcon(Icons.CLOSE, this::close);
        this.collapseAll = new UIIcon(Icons.COLLAPSE, this::collapseCategories);
        this.collapseAll.tooltip(UIKeys.FORMS_LIST_COLLAPSE_ALL, Direction.BOTTOM);
        this.expandAll = new UIIcon(Icons.EXPAND, this::expandCategories);
        this.expandAll.tooltip(UIKeys.FORMS_LIST_EXPAND_ALL, Direction.BOTTOM);

        this.forms.relative(this).xy(margin, 20 + margin * 2).w(1F, -margin * 2).h(1F, -20 - margin * 3);
        this.bar.relative(this).xy(margin, margin).w(1F, -margin * 2).h(20).row().height(20);
        this.search.wh(0, 20);
        this.close.w(20);
        this.collapseAll.w(20);
        this.expandAll.w(20);

        this.categoryFilter = new UIIcon(Icons.FILTER, this::openMorphCategoryFilter);
        this.categoryFilter.tooltip(UIKeys.MORPHING_FILTER_CATEGORIES, Direction.BOTTOM);
        this.categoryFilter.w(20);
        this.bar.add(this.categoryFilter, this.collapseAll, this.expandAll, this.search, this.edit, this.close);

        this.add(this.forms, this.bar);

        this.search.keys().register(Keys.FORMS_FOCUS, this::focusSearchInput);

        this.markContainer();
        this.setupForms(BBSModClient.getFormCategories());
    }

    private void openMorphCategoryFilter(UIIcon b)
    {
        Set<String> disabled = BBSSettings.disabledMorphFormCategories.get();
        FormCategories formCategories = BBSModClient.getFormCategories();
        UIMorphFormCategoryFilterOverlayPanel panel = new UIMorphFormCategoryFilterOverlayPanel(
            disabled,
            formCategories.getAllCategories()
        );

        UIOverlay.addOverlay(this.getContext(), panel);

        panel.onClose(e ->
        {
            BBSSettings.disabledMorphFormCategories.set(disabled);
            Form selected = this.getSelected();
            this.setupForms(formCategories);
            this.setSelected(selected);
        });
    }

    public boolean isDragging()
    {
        return this.dragging;
    }

    public boolean isDragging(UIFormCategory category, Form form)
    {
        return this.dragging && this.draggedCategory == category && this.draggedForm == form;
    }

    public void clickForm(UIFormCategory category, Form form, UIContext context)
    {
        if (context.isDoubleClick())
        {
            this.clearDrag();
            this.doubleClick.run();

            return;
        }

        this.dragX = context.mouseX();
        this.dragY = context.mouseY();
        this.draggedCategory = category;
        this.draggedForm = form;
        this.dragging = false;
    }

    private void clearDrag()
    {
        this.draggedCategory = null;
        this.draggedForm = null;
        this.dragging = false;
    }

    public void focusSearchInput()
    {
        UIContext context = this.getContext();

        if (context != null)
        {
            this.search.clickItself(context);
        }
    }

    public void setupForms(FormCategories forms)
    {
        this.categories.clear();
        this.forms.removeAll();

        for (FormCategory category : forms.getAllCategories())
        {
            if (BBSSettings.disabledMorphFormCategories.get().contains(category.visible.getId()))
            {
                continue;
            }

            UIFormCategory uiCategory = category.createUI(this);

            this.forms.add(uiCategory);
            this.categories.add(uiCategory);

            if (uiCategory instanceof UIRecentFormCategory)
            {
                this.recent = uiCategory;
            }
        }

        this.lastUpdate = forms.getLastUpdate();
        this.applySearchFromTextbox();
    }

    private void onSearchQuery(String search)
    {
        this.applySearchFilter(search);
    }

    private void applySearchFromTextbox()
    {
        this.applySearchFilter(this.search.getText());
    }

    private void applySearchFilter(String raw)
    {
        String s = raw == null ? "" : raw.trim();

        for (UIFormCategory category : this.categories)
        {
            category.search(s);
        }

        this.resize();
    }

    private void edit(UIIcon b)
    {
        this.palette.toggleEditor();
    }

    private void close(UIIcon b)
    {
        this.palette.exit();
    }

    private void collapseCategories(UIIcon button)
    {
        this.setCategoriesExpanded(false);
    }

    private void expandCategories(UIIcon button)
    {
        this.setCategoriesExpanded(true);
    }

    private void setCategoriesExpanded(boolean expanded)
    {
        for (UIFormCategory category : this.categories)
        {
            category.category.visible.set(expanded);
        }

        this.forms.resize();
    }

    public void selectCategory(UIFormCategory category, Form form, boolean notify)
    {
        this.deselect();

        category.selected = form;

        if (notify)
        {
            this.palette.accept(form);
        }
    }

    public void deselect()
    {
        for (UIFormCategory category : this.categories)
        {
            category.selected = null;
        }
    }

    public UIFormCategory getSelectedCategory()
    {
        for (UIFormCategory category : this.categories)
        {
            if (category.selected != null)
            {
                return category;
            }
        }

        return null;
    }

    public Form getSelected()
    {
        UIFormCategory category = this.getSelectedCategory();

        return category == null ? null : category.selected;
    }

    public void setSelected(Form form)
    {
        boolean found = false;

        this.deselect();

        for (UIFormCategory category : this.categories)
        {
            int index = category.category.getForms().indexOf(form);

            if (index == -1)
            {
                category.selected = null;
            }
            else
            {
                found = true;

                category.select(category.category.getForms().get(index), false);
            }
        }

        if (!found && form != null && this.recent != null)
        {
            Form copy = FormUtils.copy(form);

            this.recent.category.addForm(copy);
            this.recent.select(copy, false);
        }
    }

    public void scrollToSelected()
    {
        this.pendingScrollToSelected = true;
    }

    private void scrollToSelectedForm()
    {
        UIFormCategory category = this.getSelectedCategory();

        if (category == null || !category.isVisible())
        {
            return;
        }

        this.forms.resize();

        int contentY = category.area.y - this.forms.area.y;
        int itemHeight = UIFormCategory.HEADER_HEIGHT;
        int index = category.getForms().indexOf(category.selected);

        if (category.category.visible.get() && index >= 0)
        {
            int perRow = UIFormCategory.getFormsPerRow(category.area.w);

            contentY += UIFormCategory.HEADER_HEIGHT + (index / perRow) * UIFormCategory.CELL_HEIGHT;
            itemHeight = UIFormCategory.CELL_HEIGHT;
        }

        this.forms.scroll.setScroll(contentY - (this.forms.area.h - itemHeight) / 2);
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        if (this.dragging && this.draggedCategory != null && this.draggedForm != null)
        {
            this.dropDraggedForm(context);
        }

        this.clearDrag();

        return super.subMouseReleased(context);
    }

    private void dropDraggedForm(UIContext context)
    {
        UIFormCategory hovered = null;
        int dest = -1;

        this.forms.apply(context);

        try
        {
            for (UIFormCategory category : this.categories)
            {
                dest = category.getDropIndex(context);

                if (dest >= 0)
                {
                    hovered = category;

                    break;
                }
            }
        }
        finally
        {
            this.forms.unapply(context);
        }

        if (hovered == null || !hovered.category.canModify(this.draggedForm))
        {
            return;
        }

        Form copy = FormUtils.copy(this.draggedForm);
        boolean move = this.draggedCategory.category.canModify(copy);

        if (move)
        {
            int src = CollectionUtils.getIndex(this.draggedCategory.category.getForms(), this.draggedForm);

            if (this.draggedCategory == hovered && src >= 0)
            {
                if (src < dest)
                {
                    dest -= 1;
                }

                if (src == dest)
                {
                    return;
                }
            }

            this.draggedCategory.category.removeForm(this.draggedForm);
        }

        hovered.category.addForm(dest, copy);
        this.applySearchFromTextbox();
        this.selectCategory(hovered, copy, true);
    }

    @Override
    public void render(UIContext context)
    {
        FormCategories categories = BBSModClient.getFormCategories();

        if (this.lastScroll >= 0)
        {
            this.forms.scroll.scrollTo(this.lastScroll);

            this.lastScroll = -1;
        }

        if (this.lastUpdate != categories.getLastUpdate())
        {
            this.lastScroll = (int) this.forms.scroll.getScroll();

            Form selected = this.getSelected();

            this.setupForms(categories);
            this.setSelected(selected);
        }

        this.refreshCategoryLayout();

        RenderHelper.enableGUIStandardItemLighting();

        super.render(context);

        RenderHelper.disableStandardItemLighting();

        if (this.pendingScrollToSelected && this.forms.area.w > 0)
        {
            this.scrollToSelectedForm();

            this.pendingScrollToSelected = false;
        }

        if (this.draggedCategory != null && this.draggedForm != null)
        {
            if (context.hasContextMenu())
            {
                this.clearDrag();

                return;
            }

            if (!this.dragging)
            {
                int dx = context.mouseX() - this.dragX;
                int dy = context.mouseY() - this.dragY;

                if (dx * dx + dy * dy > 81)
                {
                    this.dragging = true;
                }
            }

            if (this.dragging)
            {
                RenderHelper.enableGUIStandardItemLighting();
                UIFormCategory.renderCell(context, context.mouseX() - UIFormCategory.CELL_WIDTH / 2, context.mouseY() - UIFormCategory.CELL_HEIGHT / 2, this.draggedForm, this.draggedForm);
                RenderHelper.disableStandardItemLighting();
            }
        }

        this.updateFormTooltip(context);
    }

    private void updateFormTooltip(UIContext context)
    {
        this.hoveredForm = null;

        if (this.dragging || context.hasContextMenu() || !this.forms.area.isInside(context))
        {
            return;
        }

        this.forms.apply(context);

        try
        {
            for (UIFormCategory category : this.categories)
            {
                int index = category.getIndex(context, false);

                if (index >= 0)
                {
                    this.hoveredForm = category.getForms().get(index);
                    context.tooltip.set(context, this);

                    return;
                }
            }
        }
        finally
        {
            this.forms.unapply(context);
        }
    }

    @Override
    public void renderTooltip(UIContext context, Area area)
    {
        if (this.hoveredForm == null || BBSSettings.hideTooltips.get())
        {
            return;
        }

        FontRenderer font = context.batcher.getFont();
        String name = this.hoveredForm.getDisplayName();
        String id = this.hoveredForm.getFormId();
        int width = Math.max(font.getWidth(name), font.getWidth(id));
        int lineHeight = font.getHeight() + 4;
        int height = lineHeight + font.getHeight();
        int x = MathUtils.clamp(context.mouseX() + 12, 3, Math.max(3, context.menu.width - width - 3));
        int y = MathUtils.clamp(context.mouseY() + 12, 3, Math.max(3, context.menu.height - height - 3));

        context.batcher.box(x - 3, y - 3, x + width + 2, y + height + 3, Colors.A50);
        context.batcher.textShadow(name, x, y, Colors.WHITE);
        context.batcher.textShadow(id, x, y + lineHeight, Colors.LIGHTER_GRAY);
    }

    private void refreshCategoryLayout()
    {
        for (UIFormCategory category : this.categories)
        {
            if (category.area.h != category.getHeightForWidth(this.forms.area.w))
            {
                this.forms.resize();

                return;
            }
        }
    }
}
