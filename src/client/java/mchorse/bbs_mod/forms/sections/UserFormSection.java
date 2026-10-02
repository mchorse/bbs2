package mchorse.bbs_mod.forms.sections;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.categories.FormCategory;
import mchorse.bbs_mod.forms.categories.RecentFormCategory;
import mchorse.bbs_mod.forms.categories.UserFormCategory;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class UserFormSection extends FormSection
{
    public List<UserFormCategory> categories = new ArrayList<>();
    private boolean writable;
    private String loadError;

    public static File getUserCategoriesFile(int index)
    {
        return BBSMod.getSettingsPath("forms/" + index + ".json");
    }

    public UserFormSection(FormCategories parent)
    {
        super(parent);
    }

    @Override
    public void initiate()
    {
        this.releaseWorld();

        File folder = getUserCategoriesFile(0).getParentFile();

        if (folder.isDirectory())
        {
            this.loadNewCategories();
        }

        this.writable = this.loadError == null;
    }

    private void loadNewCategories()
    {
        /* Just in case 420 categories, because it's blazing */
        for (int i = 0; i < 420; i++)
        {
            File file = getUserCategoriesFile(i);

            if (!file.isFile())
            {
                break;
            }

            UserFormCategory category = new UserFormCategory(IKey.EMPTY, this.parent.visibility.get(UUID.randomUUID().toString()), this);

            try
            {
                MapType data = (MapType) DataToString.read(file);

                category.fromData(data);
                this.categories.add(category);
            }
            catch (Exception e)
            {
                if (this.loadError == null)
                {
                    this.loadError = file.getAbsolutePath();
                }

                System.err.println("Failed to load user form category: " + file.getAbsolutePath());
                e.printStackTrace();
            }
        }
    }

    public void releaseWorld()
    {
        this.categories.clear();
        this.writable = false;
        this.loadError = null;
    }

    public boolean isWritable()
    {
        return this.writable;
    }

    public boolean checkWritable()
    {
        if (this.writable)
        {
            return true;
        }

        UIBaseMenu menu = UIScreen.getCurrentMenu();
        IKey error = UIKeys.FORMS_CATEGORIES_READ_ONLY.format(this.loadError == null ? getUserCategoriesFile(0).getParent() : this.loadError);

        if (menu != null)
        {
            menu.context.notifyError(error);
        }
        else
        {
            System.err.println(error.get());
        }

        return false;
    }

    @Override
    public List<FormCategory> getCategories()
    {
        List<FormCategory> categoryList = new ArrayList<>();

        for (UserFormCategory category : this.categories)
        {
            categoryList.add(category);
        }

        return categoryList;
    }

    public void writeUserCategories()
    {
        if (!this.checkWritable())
        {
            return;
        }

        for (int i = 0; i < this.categories.size(); i++)
        {
            this.writeUserCategory(i, this.categories.get(i));
        }
    }

    public void writeUserCategories(UserFormCategory formCategory)
    {
        int index = this.categories.indexOf(formCategory);

        if (index >= 0 && this.checkWritable())
        {
            this.writeUserCategory(index, formCategory);
        }
    }

    private void writeUserCategory(int index, FormCategory category)
    {
        File file = getUserCategoriesFile(index);

        file.getParentFile().mkdirs();

        try
        {
            DataToString.write(file, category.toData(), true);
        }
        catch (Exception e)
        {
            System.err.println("Failed to save user category: " + file.getAbsolutePath());
            e.printStackTrace();
        }
    }

    public boolean addUserCategory(UserFormCategory category)
    {
        if (!this.checkWritable())
        {
            return false;
        }

        int index = 0;

        for (FormCategory formCat : this.categories)
        {
            if (formCat instanceof RecentFormCategory || formCat instanceof UserFormCategory)
            {
                index += 1;
            }
            else
            {
                break;
            }
        }

        this.categories.add(index, category);
        this.parent.markDirty();
        this.writeUserCategories();

        return true;
    }

    public boolean removeUserCategory(UserFormCategory category)
    {
        if (!this.categories.contains(category) || !this.checkWritable())
        {
            return false;
        }

        File lastFile = getUserCategoriesFile(this.categories.size() - 1);

        if (lastFile.isFile())
        {
            lastFile.delete();
        }

        this.categories.remove(category);
        this.parent.markDirty();
        this.parent.visibility.remove(category.visible.getId());

        this.writeUserCategories();

        return true;
    }
}
