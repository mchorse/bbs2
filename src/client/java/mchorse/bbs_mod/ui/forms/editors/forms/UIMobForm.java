package mchorse.bbs_mod.ui.forms.editors.forms;

import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.panels.UIMobFormPanel;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.StringUtils;
import org.joml.Matrix4f;

public class UIMobForm extends UIForm<MobForm>
{
    public UIMobFormPanel mobPanel;

    public UIMobForm()
    {
        super();

        this.mobPanel = new UIMobFormPanel(this);
        this.mobPanel.poseEditor.transform.hotkeyDrag(() -> this.editor == null ? null : this.editor.buildHotkeyDrag(this.mobPanel.poseEditor.transform));
        this.mobPanel.poseEditor.transform.worldTransform(new FormBoneWorldProvider(this));
        this.defaultPanel = this.mobPanel;

        this.registerPanel(this.defaultPanel, UIKeys.FORMS_EDITORS_MOB_TITLE, Icons.MORPH).helpKey("form_editor.mob");
        this.registerDefaultPanels();

        this.defaultPanel.keys().register(Keys.FORMS_PICK_TEXTURE, () ->
        {
            this.setPanel(this.mobPanel);
            this.mobPanel.pick.clickItself();
        });
    }
    @Override
    public UIPropTransform getEditableTransform()
    {
        return this.mobPanel.poseEditor.transform;
    }

    @Override
    public UIPropTransform getGizmoTransform()
    {
        return this.mobPanel.poseEditor.transform;
    }

    @Override
    public String getGizmoBonePath()
    {
        return this.bonePath();
    }

    @Override
    public BaseKeyframeFactoryValue<?> getGizmoProperty()
    {
        return this.mobPanel.poseEditor.selectedProperty();
    }

    @Override
    public Matrix4f getOrigin(float transition)
    {
        return this.getOrigin(transition, this.bonePath(), this.mobPanel.poseEditor.transform.getSpace());
    }

    @Override
    public Matrix4f getOriginMatrix(float transition)
    {
        return this.getOrigin(transition, this.bonePath(), TransformSpace.LOCAL);
    }

    private String bonePath()
    {
        return StringUtils.combinePaths(FormUtils.getPath(this.form), this.mobPanel.poseEditor.groups.list.getCurrentFirst());
    }
}
