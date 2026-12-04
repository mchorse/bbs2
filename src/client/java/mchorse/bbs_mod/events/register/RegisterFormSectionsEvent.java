package mchorse.bbs_mod.events.register;

import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.sections.FormSection;

import java.util.List;

/**
 * Posted every time the form palette's sections are set up, after BBS's own sections
 * and before they are initiated. Registered sections are initiated along with them.
 */
public class RegisterFormSectionsEvent
{
    public final FormCategories categories;

    private final List<FormSection> sections;

    public RegisterFormSectionsEvent(FormCategories categories, List<FormSection> sections)
    {
        this.categories = categories;
        this.sections = sections;
    }

    public void register(FormSection section)
    {
        this.sections.add(section);
    }
}
