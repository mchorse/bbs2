package mchorse.bbs_mod.forms;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.utils.factory.MapFactory;

public class FormArchitect extends MapFactory<Form, Void>
{
    @Override
    public String getTypeKey()
    {
        return "id";
    }
}