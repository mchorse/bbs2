package mchorse.bbs_mod.ui.forms.categories;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.model.ModelManager;
import mchorse.bbs_mod.data.DataStringifier;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.categories.FormCategory;
import mchorse.bbs_mod.forms.categories.UserFormCategory;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.sections.UserFormSection;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.UIFormList;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public class UIFormCategory extends UIElement
{
    public static final int HEADER_HEIGHT = 20;
    public static final int CELL_WIDTH = 60;
    public static final int CELL_HEIGHT = 80;

    public UIFormList list;
    public FormCategory category;
    public Form selected;

    private int last;
    private String search = "";
    private List<Form> searched = new ArrayList<>();

    public static void renderCell(UIContext context, int x, int y, Form form, Form selected)
    {
        context.batcher.clip(x, y, CELL_WIDTH, CELL_HEIGHT, context);

        if (selected == form)
        {
            context.batcher.box(x, y, x + CELL_WIDTH, y + CELL_HEIGHT, Colors.A50 | BBSSettings.primaryColor.get());
            context.batcher.outline(x, y, x + CELL_WIDTH, y + CELL_HEIGHT, Colors.A50 | BBSSettings.primaryColor.get(), 2);
        }

        FormUtilsClient.renderUI(form, context, x, y, x + CELL_WIDTH, y + CELL_HEIGHT);

        context.batcher.unclip(context);
    }

    public UIFormCategory(FormCategory category, UIFormList list)
    {
        this.category = category;
        this.list = list;

        this.context((menu) ->
        {
            FormCategories formCategories = BBSModClient.getFormCategories();
            UserFormSection userForms = formCategories.getUserForms();

            menu.action(Icons.EDIT, UIKeys.GENERAL_EDIT, () ->
            {
                this.list.palette.toggleEditor();
            });

            if (this.selected instanceof ModelForm)
            {
                menu.action(Icons.FOLDER, UIKeys.FORMS_CATEGORIES_CONTEXT_OPEN_MODEL_FOLDER, () ->
                {
                    ModelForm form = (ModelForm) this.selected;

                    UIUtils.openFolder(BBSMod.getAssetsPath(ModelManager.MODELS_PREFIX + form.model.get() + "/"));
                });
            }

            menu.action(Icons.ADD, UIKeys.FORMS_CATEGORIES_CONTEXT_ADD_CATEGORY, () ->
            {
                UIOverlay.addOverlay(this.getContext(), new UIPromptOverlayPanel(
                    UIKeys.FORMS_CATEGORIES_ADD_CATEGORY_TITLE,
                    UIKeys.FORMS_CATEGORIES_ADD_CATEGORY_DESCRIPTION,
                    (str) ->
                    {
                        userForms.addUserCategory(new UserFormCategory(IKey.constant(str), formCategories.visibility.get(UUID.randomUUID().toString()), userForms));
                        list.setupForms(formCategories);
                    }
                ));
            });

            if (this.selected != null)
            {
                menu.action(Icons.COPY, UIKeys.FORMS_CATEGORIES_CONTEXT_COPY_FORM, () -> Window.setClipboard(FormUtils.toData(this.selected)));
                menu.action(Icons.COPY, UIKeys.FORMS_CATEGORIES_CONTEXT_COPY_TO_CATEGORY, () ->
                {
                    this.getContext().replaceContextMenu((m) ->
                    {
                        for (UserFormCategory formCategory : userForms.categories)
                        {
                            if (formCategory == this.category)
                            {
                                continue;
                            }

                            m.action(Icons.ADD, UIKeys.FORMS_CATEGORIES_CONTEXT_COPY_TO.format(formCategory.getProcessedTitle()), () ->
                            {
                                formCategory.addForm(FormUtils.copy(this.selected));
                            });
                        }
                    });
                });
                menu.action(Icons.COPY, UIKeys.FORMS_CATEGORIES_CONTEXT_COPY_COMMAND, () ->
                {
                    MapType data = FormUtils.toData(this.selected);
                    DataStringifier stringifier = new DataStringifier();
                    String name = MinecraftClient.getInstance().player.getGameProfile().getName();

                    stringifier.jsonLike();
                    stringifier.indent = "";

                    Window.setClipboard("/bbs morph " + name + " " + stringifier.toString(data));
                });

                Collection<PlayerListEntry> playerList = MinecraftClient.getInstance().getNetworkHandler().getPlayerList();

                if (playerList.size() > 1)
                {
                    menu.action(Icons.ARROW_RIGHT, UIKeys.FORMS_CATEGORIES_CONTEXT_SHARE_FORM, () ->
                    {
                        this.getContext().replaceContextMenu((newMenu) ->
                        {
                            for (PlayerListEntry entry : playerList)
                            {
                                if (entry.getProfile().getId().equals(MinecraftClient.getInstance().player.getGameProfile().getId()))
                                {
                                    continue;
                                }

                                newMenu.action(Icons.ARROW_RIGHT, IKey.constant(entry.getProfile().getName()), () ->
                                {
                                    ClientNetwork.sendSharedForm(this.selected, entry.getProfile().getId());
                                });
                            }
                        });
                    });
                }
            }
        });

        this.h(UIConstants.CONTROL_HEIGHT);
    }

    public void search(String search)
    {
        this.search = search.toLowerCase();

        this.searched.clear();

        if (search.isEmpty())
        {
            return;
        }

        for (Form form : this.category.getForms())
        {
            if (form.getFormId().toLowerCase().contains(search) || form.getDisplayName().toLowerCase().contains(search))
            {
                this.searched.add(form);
            }
        }
    }

    /**
     * Pixel height for the category at a given column width (used before {@link #area} is laid out).
     */
    public int computeContentHeight(int columnWidth)
    {
        int width = Math.max(CELL_WIDTH, columnWidth);
        List<Form> forms = this.getForms();

        if (!this.search.isEmpty() && forms.isEmpty())
        {
            return 0;
        }

        int perRow = Math.max(1, width / CELL_WIDTH);
        int h = HEADER_HEIGHT;

        if (!forms.isEmpty() && this.category.visible.get())
        {
            int i = 0;

            for (Form ignored : forms)
            {
                if (i == perRow)
                {
                    h += CELL_HEIGHT;
                    i = 0;
                }

                i += 1;
            }

            h += CELL_HEIGHT;
        }

        return h;
    }

    public void refreshLayoutForSearch(int columnWidth)
    {
        this.applyHeight(this.computeContentHeight(columnWidth), false);
    }

    private void applyHeight(int h, boolean resizeParent)
    {
        if (this.last == h)
        {
            return;
        }

        this.last = h;
        this.h(h);

        if (!resizeParent)
        {
            return;
        }

        UIElement container = this.getParentContainer();

        if (container != null)
        {
            container.resize();
        }
    }

    public List<Form> getForms()
    {
        if (this.search.isEmpty())
        {
            return this.category.getForms();
        }

        return this.searched;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.area.isInside(context))
        {
            int x = context.mouseX - this.area.x;
            int y = context.mouseY - this.area.y - HEADER_HEIGHT;

            if (y < 0)
            {
                if (x < this.area.x + 30 + context.batcher.getFont().getWidth(this.category.title.get()))
                {
                    this.category.visible.set(!this.category.visible.get());

                    return true;
                }
                else
                {
                    return super.subMouseClicked(context);
                }
            }

            List<Form> forms = this.getForms();
            int i = this.getIndex(context, false);

            if (i >= 0 && i < forms.size())
            {
                Form form = forms.get(i);

                this.select(form, true);

                if (context.mouseButton == 0)
                {
                    this.list.beginDrag(this, form, context);
                }
            }
            else
            {
                this.select(null, true);
            }
        }

        return super.subMouseClicked(context);
    }

    public int getIndex(UIContext context, boolean outOfBounds)
    {
        if (this.area.isInside(context))
        {
            int x = context.mouseX - this.area.x;
            int y = context.mouseY - this.area.y - HEADER_HEIGHT;
            int perRow = Math.max(1, Math.max(CELL_WIDTH, this.area.w) / CELL_WIDTH);

            if (y < 0)
            {
                return outOfBounds ? 0 : -1;
            }

            int i = x / CELL_WIDTH + y / CELL_HEIGHT * perRow;

            if (outOfBounds && x % CELL_WIDTH >= CELL_WIDTH / 2)
            {
                i += 1;
            }

            List<Form> forms = this.getForms();

            if (i >= 0 && (outOfBounds || i < forms.size()))
            {
                return i;
            }
        }

        return -1;
    }

    public int getDropIndex(UIContext context)
    {
        int i = this.getIndex(context, true);

        if (i < 0)
        {
            return -1;
        }

        List<Form> visible = this.getForms();
        List<Form> all = this.category.getForms();

        if (visible.isEmpty())
        {
            return 0;
        }

        if (i >= visible.size())
        {
            int last = CollectionUtils.getIndex(all, visible.get(visible.size() - 1));

            return last < 0 ? all.size() : last + 1;
        }

        int dest = CollectionUtils.getIndex(all, visible.get(i));

        return dest < 0 ? i : dest;
    }

    public void select(Form form, boolean notify)
    {
        if (this.list != null)
        {
            this.list.selectCategory(this, form, notify);
        }

        this.selected = form;
    }

    @Override
    public void render(UIContext context)
    {
        int layoutWidth = Math.max(CELL_WIDTH, this.area.w);
        List<Form> forms = this.getForms();
        int contentH = this.computeContentHeight(layoutWidth);

        if (!this.search.isEmpty() && forms.isEmpty())
        {
            this.applyHeight(contentH, true);

            return;
        }

        int draggedIndex = this.list.isDragging() ? this.getIndex(context, true) : -1;
        boolean renderForms = !forms.isEmpty() && this.category.visible.get();

        super.render(context);

        if (!renderForms && draggedIndex == 0)
        {
            this.area.render(context.batcher, Colors.A100 | BBSSettings.primaryColor.get());
        }

        context.batcher.textCard(this.category.getProcessedTitle(), this.area.x + 26, this.area.y + 6);

        if (this.category.visible.get())
        {
            context.batcher.icon(Icons.MOVE_DOWN, this.area.x + 16, this.area.y + 5, 0.5F, 0F);
        }
        else
        {
            context.batcher.icon(Icons.MOVE_UP, this.area.x + 16, this.area.y + 4, 0.5F, 0F);
        }

        if (renderForms)
        {
            int perRow = Math.max(1, layoutWidth / CELL_WIDTH);
            int rows = (forms.size() + perRow - 1) / perRow;
            int first = 0;
            int last = rows - 1;
            Area viewport = context.getViewport();

            if (viewport != null)
            {
                int gridY = this.area.y + HEADER_HEIGHT;

                first = Math.max(0, (viewport.y - gridY) / CELL_HEIGHT - 1);
                last = Math.min(rows - 1, (viewport.ey() - gridY) / CELL_HEIGHT);
            }

            for (int row = first; row <= last; row++)
            {
                int y = this.area.y + HEADER_HEIGHT + row * CELL_HEIGHT;
                int start = row * perRow;
                int end = Math.min(start + perRow, forms.size());
                int index = start;

                for (; index < end; index++)
                {
                    Form form = forms.get(index);
                    int x = this.area.x + (index - start) * CELL_WIDTH;

                    if (draggedIndex == index)
                    {
                        context.batcher.box(x, y, x + 2, y + CELL_HEIGHT, Colors.A100 | BBSSettings.primaryColor.get());
                    }

                    if (this.list.isDragging(this, form))
                    {
                        continue;
                    }

                    renderCell(context, x, y, form, this.selected);
                }

                if (draggedIndex >= end && (draggedIndex < start + perRow || (draggedIndex >= forms.size() && row == rows - 1)))
                {
                    int x = this.area.x + (end - start) * CELL_WIDTH;

                    context.batcher.box(x, y, x + 2, y + CELL_HEIGHT, Colors.A100 | BBSSettings.primaryColor.get());
                }
            }
        }

        this.applyHeight(contentH, true);
    }
}