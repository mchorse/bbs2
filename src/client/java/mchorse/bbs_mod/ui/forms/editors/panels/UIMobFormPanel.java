package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.input.list.UISearchList;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextarea;
import mchorse.bbs_mod.ui.framework.elements.input.text.utils.TextLine;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class UIMobFormPanel extends UIFormPanel<MobForm>
{
    private static List<String> mobIDs;

    public UIButton pick;
    public UIToggle slim;
    public UISearchList<String> mobID;
    public UITextarea<TextLine> mobNBT;

    static
    {
        mobIDs = new ArrayList<>();

        for (RegistryKey<EntityType<?>> key : Registries.ENTITY_TYPE.getKeys())
        {
            mobIDs.add(key.getValue().toString());
        }

        mobIDs.sort(Comparator.comparing((a) -> a));
    }

    public static List<String> getMobIDs()
    {
        return mobIDs;
    }

    public UIMobFormPanel(UIForm editor)
    {
        super(editor);

        this.pick = new UIButton(UIKeys.FORMS_EDITOR_MODEL_PICK_TEXTURE, (b) ->
        {
            Link link = this.getValue(this.form.texture);

            UITexturePicker.open(this.getContext(), link, (l) -> this.setValue(this.form.texture, l));
        });
        this.decorateAnimatable(this.pick, () -> this.form.texture);
        this.slim = new UIToggle(UIKeys.FORMS_EDITOR_SLIM, (b) ->
        {
            this.setValue(this.form.slim, b.getValue());
        });
        this.slim.tooltip(UIKeys.FORMS_EDITOR_SLIM_TOOLTIP);
        this.animate(this.slim, () -> this.form.slim);

        this.mobID = new UISearchList<>(new UIStringList((l) -> this.setValue(this.form.mobID, l.get(0))));
        this.mobID.list.background().add(mobIDs);
        this.mobID.h(20 + 16 * 8);
        this.animate(this.mobID, () -> this.form.mobID, () -> this.mobID.search.textbox.isFocused(), this.mobID.list::setCurrentScroll);

        this.mobNBT = new UITextarea<>((t) -> this.setValue(this.form.mobNBT, t));
        this.mobNBT.background().h(160);
        this.mobNBT.wrap();
        this.animate(this.mobNBT, () -> this.form.mobNBT, this.mobNBT::isFocused, this.mobNBT::setText);

        this.options.add(this.pick, this.slim, this.mobID, this.mobNBT);
    }

    @Override
    public void startEdit(MobForm form)
    {
        super.startEdit(form);

        this.mobID.list.setCurrentScroll(this.getValue(this.form.mobID));
        this.mobNBT.setText(this.getValue(this.form.mobNBT));
    }
}
