package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.constraints.ModelConstraintsConfig;
import mchorse.bbs_mod.cubic.constraints.ModelConstraintsIO;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.widgets.UIModelBoneList;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.presets.UIDataContextMenu;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.ModelConstraintsManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class UIModelConstraintsFormPanel extends UIFormPanel<ModelForm>
{
    private static final float DEFAULT_MIN = -180F;
    private static final float DEFAULT_MAX = 180F;

    public UIModelBoneList bones;

    public UIToggle enabled;
    public UITrackpad minX;
    public UITrackpad minY;
    public UITrackpad minZ;
    public UITrackpad maxX;
    public UITrackpad maxY;
    public UITrackpad maxZ;
    public UIButton applyToChildren;

    private UISection params;
    private UIElement limitFields;

    private String selectedBone = "";
    private final Map<String, ModelConstraintsConfig.BoneConstraint> data = new HashMap<>();
    private ModelInstance modelInstance;
    private boolean syncingUI;

    public UIModelConstraintsFormPanel(UIForm editor)
    {
        super(editor);

        IKey axis = UIKeys.GENERAL_FORMAT_DUO_PARENT;

        this.bones = new UIModelBoneList((bone) ->
        {
            this.selectedBone = bone;
            this.updateFields();
        });
        this.bones.context(() -> new UIDataContextMenu(ModelConstraintsManager.INSTANCE, this.bones.getPresetGroup(), this::toPresetData, this::applyPresetData).tooltips("_CopyModelConstraints",
            UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_CONTEXT_COPY,
            UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_CONTEXT_PASTE,
            UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_CONTEXT_RESET,
            UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_CONTEXT_SAVE,
            UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_CONTEXT_NAME
        ));

        this.enabled = new UIToggle(UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_ENABLED, (b) ->
        {
            if (this.syncingUI || this.selectedBone.isEmpty())
            {
                return;
            }

            if (b.getValue())
            {
                this.data.put(this.selectedBone, this.readFromFields(true));
            }
            else
            {
                this.data.remove(this.selectedBone);
            }

            this.updateFieldsEnabled();
            this.commitChanges();
        });

        this.minX = axisTrackpad((v) -> this.onFieldChanged(), Colors.RED, axis.format(UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_MIN, UIKeys.GENERAL_X));
        this.minY = axisTrackpad((v) -> this.onFieldChanged(), Colors.GREEN, axis.format(UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_MIN, UIKeys.GENERAL_Y));
        this.minZ = axisTrackpad((v) -> this.onFieldChanged(), Colors.BLUE, axis.format(UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_MIN, UIKeys.GENERAL_Z));
        this.maxX = axisTrackpad((v) -> this.onFieldChanged(), Colors.RED, axis.format(UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_MAX, UIKeys.GENERAL_X));
        this.maxY = axisTrackpad((v) -> this.onFieldChanged(), Colors.GREEN, axis.format(UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_MAX, UIKeys.GENERAL_Y));
        this.maxZ = axisTrackpad((v) -> this.onFieldChanged(), Colors.BLUE, axis.format(UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_MAX, UIKeys.GENERAL_Z));
        this.applyToChildren = new UIButton(UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_APPLY_TO_CHILDREN, (b) -> this.applySelectedToChildren());

        /* The limits only mean anything for a bone that is actually constrained, so they are grouped
         * and dropped out of the layout otherwise, leaving just the "Enabled" toggle. */
        this.limitFields = UI.column(
            UI.label(UIKeys.GENERAL_FORMAT_DUO_DIVIDE.format(UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_MIN, UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_MAX)).marginTop(UIConstants.SECTION_GAP),
            UI.label(UIKeys.GENERAL_X),
            UI.row(this.minX, this.maxX),
            UI.label(UIKeys.GENERAL_Y),
            UI.row(this.minY, this.maxY),
            UI.label(UIKeys.GENERAL_Z),
            UI.row(this.minZ, this.maxZ),
            this.applyToChildren.marginTop(UIConstants.SECTION_GAP)
        );

        this.params = new UISection(UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_SETTINGS);
        this.params.rememberAs("form_model_constraints_params");

        this.options.add(
            this.bones,
            this.params
        );

        this.bones.expandUntil(this.options);
    }

    private static UITrackpad axisTrackpad(Consumer<Double> c, int color, IKey tooltip)
    {
        UITrackpad t = new UITrackpad(c).degrees().onlyNumbers().limit(-180D, 180D);
        t.textbox.setColor(color);
        t.tooltip(tooltip);
        return t;
    }

    @Override
    public void startEdit(ModelForm form)
    {
        super.startEdit(form);

        ModelInstance model = ModelFormRenderer.getModel(form);
        this.modelInstance = model;

        this.data.clear();
        this.selectedBone = "";

        if (!this.bones.setModel(form, model))
        {
            this.setElementsEnabled(false);
            this.setDefaults();
            this.enabled.setValue(false);
            this.options.resize();
            return;
        }

        this.setElementsEnabled(true);

        ModelConstraintsConfig config = null;
        if (this.form != null && this.form.constraints.get() instanceof MapType map)
        {
            config = ModelConstraintsIO.fromData(map);
        }

        if (config != null && config.bones() != null)
        {
            this.load(config);
        }

        if (!this.bones.getBones().isEmpty())
        {
            this.selectBone(this.bones.getFirstBone());
        }
        else
        {
            this.setDefaults();
            this.enabled.setValue(false);
        }

        this.options.resize();
    }

    @Override
    public boolean pickBoneInList(String bone)
    {
        if (!this.bones.has(bone))
        {
            return false;
        }

        this.selectBone(bone);

        return true;
    }

    @Override
    public boolean isAdvancedFormPanel()
    {
        return true;
    }

    private void selectBone(String bone)
    {
        this.selectedBone = bone == null ? "" : bone;

        if (!this.selectedBone.isEmpty())
        {
            this.bones.setCurrentScroll(this.selectedBone);
        }

        this.updateFields();
    }

    private void updateFields()
    {
        if (this.selectedBone.isEmpty())
        {
            this.syncingUI = true;
            this.enabled.setValue(false);
            this.setDefaults();
            this.syncingUI = false;
            this.updateFieldsEnabled();
            return;
        }

        ModelConstraintsConfig.BoneConstraint c = this.data.get(this.selectedBone);

        this.syncingUI = true;

        try
        {
            if (c == null || !c.enabled())
            {
                this.enabled.setValue(false);
                this.setDefaults();
            }
            else
            {
                this.enabled.setValue(true);
                this.minX.setValue(c.minX());
                this.minY.setValue(c.minY());
                this.minZ.setValue(c.minZ());
                this.maxX.setValue(c.maxX());
                this.maxY.setValue(c.maxY());
                this.maxZ.setValue(c.maxZ());
            }
        }
        finally
        {
            this.syncingUI = false;
        }

        this.updateFieldsEnabled();
    }

    private void updateFieldsEnabled()
    {
        boolean panelEnabled = this.bones.isEnabled();
        boolean active = panelEnabled && this.enabled.getValue() && !this.selectedBone.isEmpty();
        boolean hasChildren = active && !this.getDescendantBones(this.selectedBone).isEmpty();

        this.applyToChildren.setEnabled(hasChildren);

        this.params.fields.removeAll();
        this.params.fields.add(this.enabled);

        if (active)
        {
            this.params.fields.add(this.limitFields);
        }

        this.options.resize();
    }

    private void setDefaults()
    {
        this.minX.setValue(DEFAULT_MIN);
        this.minY.setValue(DEFAULT_MIN);
        this.minZ.setValue(DEFAULT_MIN);
        this.maxX.setValue(DEFAULT_MAX);
        this.maxY.setValue(DEFAULT_MAX);
        this.maxZ.setValue(DEFAULT_MAX);
    }

    private void onFieldChanged()
    {
        if (this.syncingUI || !this.enabled.getValue() || this.selectedBone.isEmpty())
        {
            return;
        }

        this.data.put(this.selectedBone, this.readFromFields(true));
        this.commitChanges();
    }

    private ModelConstraintsConfig.BoneConstraint readFromFields(boolean enabled)
    {
        return new ModelConstraintsConfig.BoneConstraint(
            enabled,
            (float) this.minX.getValue(),
            (float) this.minY.getValue(),
            (float) this.minZ.getValue(),
            (float) this.maxX.getValue(),
            (float) this.maxY.getValue(),
            (float) this.maxZ.getValue()
        );
    }

    private void applySelectedToChildren()
    {
        if (this.syncingUI || this.selectedBone.isEmpty() || !this.enabled.getValue())
        {
            return;
        }

        List<String> descendants = this.getDescendantBones(this.selectedBone);

        if (descendants.isEmpty())
        {
            return;
        }

        ModelConstraintsConfig.BoneConstraint constraint = this.readFromFields(true);

        for (String child : descendants)
        {
            this.data.put(child, constraint);
        }

        this.commitChanges();
    }

    private List<String> getDescendantBones(String bone)
    {
        if (bone == null || bone.isEmpty() || this.modelInstance == null || this.modelInstance.model == null)
        {
            return Collections.emptyList();
        }

        IModel model = this.modelInstance.model;

        List<String> descendants = new ArrayList<>(model.getAllChildrenKeys(bone));

        if (!this.bones.getBones().isEmpty())
        {
            descendants.removeIf((id) -> !this.bones.getBones().contains(id));
        }

        return descendants;
    }

    private void commitChanges()
    {
        if (this.form == null)
        {
            return;
        }

        MapType map = this.toPresetData();
        this.form.constraints.set(map.isEmpty() ? null : map);
    }

    /**
     * Only the list and the toggle need switching: the limits are added by
     * {@link #updateFieldsEnabled} exactly when the selected bone is constrained.
     */
    private void setElementsEnabled(boolean enabled)
    {
        this.bones.setEnabled(enabled);
        this.enabled.setEnabled(enabled);
        this.updateFieldsEnabled();
    }

    private void load(ModelConstraintsConfig config)
    {
        this.data.clear();

        if (config == null || config.bones() == null)
        {
            return;
        }

        for (Map.Entry<String, ModelConstraintsConfig.BoneConstraint> entry : config.bones().entrySet())
        {
            String bone = entry.getKey();
            ModelConstraintsConfig.BoneConstraint constraint = entry.getValue();

            if (bone == null || bone.isEmpty() || constraint == null || !constraint.enabled())
            {
                continue;
            }

            if (!this.bones.getBones().isEmpty() && !this.bones.has(bone))
            {
                continue;
            }

            this.data.put(bone, constraint);
        }
    }

    private MapType toPresetData()
    {
        Map<String, ModelConstraintsConfig.BoneConstraint> out = new HashMap<>();

        for (Map.Entry<String, ModelConstraintsConfig.BoneConstraint> entry : this.data.entrySet())
        {
            String bone = entry.getKey();
            ModelConstraintsConfig.BoneConstraint constraint = entry.getValue();

            if (bone == null || bone.isEmpty() || constraint == null || !constraint.enabled())
            {
                continue;
            }

            if (!this.bones.getBones().isEmpty() && !this.bones.has(bone))
            {
                continue;
            }

            out.put(bone, constraint);
        }

        if (out.isEmpty())
        {
            return new MapType();
        }

        return ModelConstraintsIO.toData(new ModelConstraintsConfig(out));
    }

    private void applyPresetData(MapType map)
    {
        String current = this.selectedBone;

        this.load(ModelConstraintsIO.fromData(map));

        if (!this.bones.has(current))
        {
            current = this.bones.getFirstBone();
        }

        if (current.isEmpty())
        {
            this.selectedBone = "";
            this.bones.deselect();
            this.updateFields();
        }
        else
        {
            this.selectBone(current);
        }

        this.commitChanges();
    }
}
