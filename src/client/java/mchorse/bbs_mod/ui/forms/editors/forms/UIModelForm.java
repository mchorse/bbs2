package mchorse.bbs_mod.ui.forms.editors.forms;

import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.panels.UIActionsFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIIKFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIModelConstraintsFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIModelFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIModelIKFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIModelPhysicsFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIPhysicsFormPanel;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.StringUtils;
import org.joml.Matrix4f;

public class UIModelForm extends UIForm<ModelForm>
{
    public UIModelFormPanel modelPanel;

    public UIModelForm()
    {
        this.modelPanel = new UIModelFormPanel(this);
        this.modelPanel.poseEditor.transform.hotkeyDrag(() -> this.editor == null ? null : this.editor.buildHotkeyDrag(this.modelPanel.poseEditor.transform));
        this.modelPanel.poseEditor.transform.worldTransform(new FormBoneWorldProvider(this));
        this.defaultPanel = this.modelPanel;

        this.registerPanel(this.defaultPanel, UIKeys.FORMS_EDITORS_MODEL_POSE, Icons.POSE).helpKey("form_editor.model_pose");
        this.registerPanel(new UIModelIKFormPanel(this), UIKeys.FORMS_EDITORS_MODEL_IK, Icons.LIMB).helpKey("form_editor.model_ik");
        this.registerPanel(new UIModelPhysicsFormPanel(this), UIKeys.FORMS_EDITORS_MODEL_PHYSICS_TITLE, Icons.DROP).helpKey("form_editor.model_physics");
        this.registerPanel(new UIModelConstraintsFormPanel(this), UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_TITLE, Icons.LOCKED).helpKey("form_editor.model_constraints");
        this.registerPanel(new UIActionsFormPanel(this), UIKeys.FORMS_EDITORS_ACTIONS_TITLE, Icons.MORE).helpKey("form_editor.actions");
        this.registerDefaultPanels();

        this.defaultPanel.keys().register(Keys.FORMS_PICK_TEXTURE, () ->
        {
            if (this.view != this.modelPanel)
            {
                this.setPanel(this.modelPanel);
            }

            this.modelPanel.pick.clickItself();
        });
    }

    @Override
    public void registerFilmPanels(Form form)
    {
        super.registerFilmPanels(form);

        this.registerFilmIKPanel();
        this.registerFilmPhysicsPanel();
    }

    /**
     * Register the film-only IK animation tab. It keyframes the model form's IK controls
     * and rebinds its IK/pole targets at the playhead — a film/timeline concept — so, like
     * {@link #registerFilmAnchorPanel()}, it is added only by the film's inline editor (for
     * any model form, root or body part), never by the standalone editor. The chain
     * structure stays in the standalone editor's config tab.
     */
    public void registerFilmIKPanel()
    {
        UIIKFormPanel panel = new UIIKFormPanel(this);

        /* Slot the IK animation tab in before the General tab (not after every other tab),
         * keeping the body-animation tabs — Pose, IK, Physics — grouped ahead of it */
        this.registerPanelBefore(panel, UIKeys.FILM_PROPERTIES_TAB_IK, Icons.LIMB, (UIFormPanel<ModelForm>) (UIFormPanel) this.generalPanel);
    }

    /** Register the film-only physics animation tab (see {@link #registerFilmIKPanel()}). */
    public void registerFilmPhysicsPanel()
    {
        UIPhysicsFormPanel panel = new UIPhysicsFormPanel(this);

        this.registerPanelBefore(panel, UIKeys.FILM_PROPERTIES_TAB_PHYSICS, Icons.DROP, (UIFormPanel<ModelForm>) (UIFormPanel) this.generalPanel);
    }

    @Override
    public UIPropTransform getEditableTransform()
    {
        return this.modelPanel.poseEditor.transform;
    }

    @Override
    public UIPropTransform getGizmoTransform()
    {
        return this.modelPanel.poseEditor.transform;
    }

    @Override
    public String getGizmoBonePath()
    {
        return this.bonePath();
    }

    @Override
    public BaseKeyframeFactoryValue<?> getGizmoProperty()
    {
        return this.modelPanel.poseEditor.selectedProperty();
    }

    @Override
    public Matrix4f getOrigin(float transition)
    {
        return this.getOrigin(transition, this.bonePath(), this.modelPanel.poseEditor.transform.getSpace());
    }

    @Override
    public Matrix4f getOriginMatrix(float transition)
    {
        return this.getOrigin(transition, this.bonePath(), TransformSpace.LOCAL);
    }

    private String bonePath()
    {
        return StringUtils.combinePaths(FormUtils.getPath(this.form), this.modelPanel.poseEditor.groups.list.getCurrentFirst());
    }
}
