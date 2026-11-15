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
import mchorse.bbs_mod.forms.forms.ParticleForm;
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
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.keys.KeyCodes;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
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

    private String search = "";
    private List<Form> searched = new ArrayList<>();

    public static int getFormsPerRow(int width)
    {
        return Math.max(1, width / CELL_WIDTH);
    }

    public static void renderCell(UIContext context, int x, int y, Form form, Form selected)
    {
        context.batcher.clip(x, y, CELL_WIDTH, CELL_HEIGHT, context);

        Area viewport = context.getViewport();
        boolean hover = (viewport == null || viewport.isInside(context))
            && context.mouseX >= x && context.mouseX < x + CELL_WIDTH
            && context.mouseY >= y && context.mouseY < y + CELL_HEIGHT;

        if (selected == form)
        {
            context.batcher.box(x, y, x + CELL_WIDTH, y + CELL_HEIGHT, Colors.A50 | BBSSettings.primaryColor.get());
            context.batcher.outline(x, y, x + CELL_WIDTH, y + CELL_HEIGHT, Colors.A50 | BBSSettings.primaryColor.get(), 2);
        }
        else if (hover)
        {
            context.batcher.box(x, y, x + CELL_WIDTH, y + CELL_HEIGHT, Colors.A25 | BBSSettings.primaryColor.get());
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
                if (!userForms.checkWritable())
                {
                    return;
                }

                UIOverlay.addOverlay(this.getContext(), new UIPromptOverlayPanel(UIKeys.FORMS_CATEGORIES_ADD_CATEGORY_TITLE, UIKeys.FORMS_CATEGORIES_ADD_CATEGORY_DESCRIPTION, (str) ->
                {
                    if (userForms.addUserCategory(new UserFormCategory(IKey.constant(str), formCategories.visibility.get(UUID.randomUUID().toString()), userForms)))
                    {
                        list.setupForms(formCategories);
                    }
                }));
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
                    String name = Minecraft.getInstance().player.getGameProfile().name();

                    stringifier.jsonLike();
                    stringifier.indent = "";

                    Window.setClipboard("/bbs morph " + name + " " + stringifier.toString(data));
                });

                Collection<PlayerInfo> playerList = Minecraft.getInstance().getConnection().getOnlinePlayers();

                if (playerList.size() > 1)
                {
                    menu.action(Icons.ARROW_RIGHT, UIKeys.FORMS_CATEGORIES_CONTEXT_SHARE_FORM, () ->
                    {
                        this.getContext().replaceContextMenu((newMenu) ->
                        {
                            for (PlayerInfo entry : playerList)
                            {
                                if (entry.getProfile().id().equals(Minecraft.getInstance().player.getGameProfile().id()))
                                {
                                    continue;
                                }

                                newMenu.action(Icons.ARROW_RIGHT, IKey.constant(entry.getProfile().name()), () ->
                                {
                                    ClientNetwork.sendSharedForm(this.selected, entry.getProfile().id());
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
            this.setVisible(true);

            return;
        }

        String qwerty = KeyCodes.cyrillicToQwerty(this.search);

        for (Form form : this.category.getForms())
        {
            String id = form.getFormId().toLowerCase();
            String name = form.getDisplayName().toLowerCase();

            if (id.contains(this.search) || id.contains(qwerty) || name.contains(this.search) || name.contains(qwerty))
            {
                this.searched.add(form);
            }
        }

        this.setVisible(!this.searched.isEmpty());
    }

    @Override
    public int getHeightForWidth(int columnWidth)
    {
        if (!this.isVisible() || columnWidth <= 0)
        {
            return 0;
        }

        List<Form> forms = this.getForms();

        if (forms.isEmpty() || !this.category.visible.get())
        {
            return HEADER_HEIGHT;
        }

        int perRow = getFormsPerRow(columnWidth);

        return HEADER_HEIGHT + ((forms.size() + perRow - 1) / perRow) * CELL_HEIGHT;
    }

    public List<Form> getForms()
    {
        if (this.search.isEmpty())
        {
            return this.category.getForms();
        }

        return this.searched;
    }

    public Icon getIcon()
    {
        if (this instanceof UIRecentFormCategory)
        {
            return Icons.TIME;
        }

        if (this instanceof UIUserFormCategory)
        {
            return Icons.FOLDER;
        }

        if (this instanceof UIModelFormCategory)
        {
            return Icons.POSE;
        }

        List<Form> forms = this.category.getForms();

        if (!forms.isEmpty() && forms.get(0) instanceof ParticleForm)
        {
            return Icons.PARTICLE;
        }

        return switch (this.category.visible.getId())
        {
            case "mobs_animals" -> Icons.CHICKEN;
            case "mobs_neutral" -> Icons.MORPH;
            case "mobs_hostile" -> Icons.SKULL;
            case "extra" -> Icons.SHAPES;
            default -> Icons.PROPERTIES;
        };
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.area.isInside(context))
        {
            int y = context.mouseY - this.area.y;

            if (!this.category.visible.get() || y < HEADER_HEIGHT)
            {
                if (context.mouseButton == 0 && context.mouseX - this.area.x < this.getHeaderWidth(context))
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
                    this.list.clickForm(this, form, context);

                    return true;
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
        if (this.isVisible() && this.area.w > 0 && this.area.h > 0 && this.area.isInside(context))
        {
            int x = context.mouseX - this.area.x;
            int y = context.mouseY - this.area.y;
            int perRow = getFormsPerRow(this.area.w);

            if (x >= this.area.w || y >= this.area.h)
            {
                return -1;
            }

            if (!this.category.visible.get() || y < HEADER_HEIGHT)
            {
                return outOfBounds ? 0 : -1;
            }

            y -= HEADER_HEIGHT;

            List<Form> forms = this.getForms();
            int column = x / CELL_WIDTH;

            if (column >= perRow)
            {
                return outOfBounds ? Math.min((y / CELL_HEIGHT + 1) * perRow, forms.size()) : -1;
            }

            int i = column + y / CELL_HEIGHT * perRow;

            if (outOfBounds && x % CELL_WIDTH >= CELL_WIDTH / 2)
            {
                i += 1;
            }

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

    private int getHeaderWidth(UIContext context)
    {
        return Math.min(this.area.w, 44 + context.batcher.getFont().getWidth(this.category.getProcessedTitle()));
    }

    private void renderHeader(UIContext context)
    {
        int width = this.getHeaderWidth(context);
        int centerY = this.area.y + HEADER_HEIGHT / 2;
        boolean hovered = this.area.isInside(context) && context.mouseX < this.area.x + width && context.mouseY < this.area.y + HEADER_HEIGHT;

        context.batcher.clip(this.area.x, this.area.y, width, HEADER_HEIGHT, context);
        context.batcher.box(this.area.x, this.area.y, this.area.x + width, this.area.y + HEADER_HEIGHT, Colors.A50);

        if (this.selected != null || hovered)
        {
            int alpha = this.selected != null ? Colors.A50 : Colors.A25;

            context.batcher.box(this.area.x, this.area.y, this.area.x + width, this.area.y + HEADER_HEIGHT, alpha | BBSSettings.primaryColor.get());
        }

        context.batcher.icon(this.category.visible.get() ? Icons.ARROW_SMALL_DOWN : Icons.ARROW_SMALL, this.area.x + 10, centerY, 0.5F, 0.5F);
        context.batcher.icon(this.getIcon(), this.area.x + 26, centerY, 0.5F, 0.5F);
        context.batcher.textShadow(this.category.getProcessedTitle(), this.area.x + 40, centerY - context.batcher.getFont().getHeight() / 2);
        context.batcher.unclip(context);
    }

    @Override
    public void render(UIContext context)
    {
        int layoutWidth = Math.max(CELL_WIDTH, this.area.w);
        List<Form> forms = this.getForms();

        if (!this.isVisible() || this.area.w <= 0 || this.area.h <= 0)
        {
            return;
        }

        int draggedIndex = this.list.isDragging() ? this.getIndex(context, true) : -1;
        boolean renderForms = !forms.isEmpty() && this.category.visible.get();

        super.render(context);

        if (!renderForms && draggedIndex == 0)
        {
            this.area.render(context.batcher, Colors.A100 | BBSSettings.primaryColor.get());
        }

        this.renderHeader(context);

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
    }
}
