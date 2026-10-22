package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.cubic.ik.ModelIKConfig;
import mchorse.bbs_mod.cubic.ik.ModelIKDebug;
import mchorse.bbs_mod.cubic.ik.ModelIKIO;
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
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.presets.UIDataContextMenu;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.ModelIKManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class UIModelIKFormPanel extends UIFormPanel<ModelForm>
{
    public UIModelBoneList bones;

    public UIToggle debug;
    public UIToggle boneController;
    public UIToggle enabled;
    public UIColor color;
    public UIButton target;
    public UITrackpad chainLength;
    public UIToggle pole;
    public UIButton poleTarget;
    public UITrackpad poleAngle;
    public UITrackpad softness;
    public UITrackpad weight;
    public UIToggle tipRotation;
    public UIToggle depenetrate;

    private UISection settings;
    private UIElement colorFields;
    private UIElement chainFields;
    private UIElement poleFields;
    private UIElement tuningFields;

    private String selectedBone = "";
    private Map<String, IKData> ikData = new HashMap<>();
    private boolean syncingUI;

    private static class IKData
    {
        public String target = "";
        public int chainLength = ModelIKConfig.DEFAULT_CHAIN_LENGTH;
        public boolean pole = true;
        public String poleTarget = ModelIKConfig.DEFAULT_POLE_TARGET;
        public float poleAngle = ModelIKConfig.DEFAULT_POLE_ANGLE;
        public float softness = ModelIKConfig.DEFAULT_SOFTNESS;
        public float weight = ModelIKConfig.DEFAULT_WEIGHT;
        public boolean enabled;
        public boolean tipRotation = ModelIKConfig.DEFAULT_TIP_ROTATION;
        public boolean depenetrate = ModelIKConfig.DEFAULT_DEPENETRATE;
        public boolean controller;
        public int color = ModelIKConfig.DEFAULT_COLOR;
    }

    public UIModelIKFormPanel(UIForm editor)
    {
        super(editor);

        this.bones = new UIModelBoneList((bone) ->
        {
            this.selectedBone = bone;
            this.updateLabels();
        });
        this.bones.context(() -> new UIDataContextMenu(ModelIKManager.INSTANCE, this.bones.getPresetGroup(), this::toPresetData, this::applyPresetData).tooltips("_CopyModelIK",
            UIKeys.FORMS_EDITORS_MODEL_IK_CONTEXT_COPY,
            UIKeys.FORMS_EDITORS_MODEL_IK_CONTEXT_PASTE,
            UIKeys.FORMS_EDITORS_MODEL_IK_CONTEXT_RESET,
            UIKeys.FORMS_EDITORS_MODEL_IK_CONTEXT_SAVE,
            UIKeys.FORMS_EDITORS_MODEL_IK_CONTEXT_NAME
        ));

        this.debug = new UIToggle(UIKeys.FORMS_EDITORS_MODEL_IK_DEBUG, (b) -> ModelIKDebug.enabled = b.getValue());
        this.debug.setValue(ModelIKDebug.enabled);

        this.boneController = new UIToggle(UIKeys.FORMS_EDITORS_MODEL_IK_BONE_CONTROLLER, (b) ->
        {
            if (this.syncingUI || this.selectedBone.isEmpty())
            {
                return;
            }

            this.getOrCreateData(this.selectedBone).controller = b.getValue();
            this.commitChanges();
        });
        this.boneController.tooltip(UIKeys.FORMS_EDITORS_MODEL_IK_BONE_CONTROLLER_TOOLTIP);

        this.enabled = new UIToggle(UIKeys.FORMS_EDITORS_MODEL_IK_ENABLED, (b) ->
        {
            if (this.syncingUI || this.selectedBone.isEmpty())
            {
                return;
            }

            IKData data = this.getOrCreateData(this.selectedBone);
            data.enabled = b.getValue();
            this.updateLabels();
            this.commitChanges();
        });

        this.color = new UIColor((c) ->
        {
            if (this.syncingUI || this.selectedBone.isEmpty())
            {
                return;
            }

            this.getOrCreateData(this.selectedBone).color = c & Colors.RGB;
            this.commitChanges();
        });

        this.target = new UIButton(IKey.EMPTY, (b) ->
        {
            if (this.selectedBone.isEmpty()) return;

            IKData data = this.getOrCreateData(this.selectedBone);
            this.bones.openPickMenu(data.target, (bone) ->
            {
                data.target = bone;
                this.updateLabels();
                this.commitChanges();
            });
        });

        this.chainLength = new UITrackpad((v) ->
        {
            if (this.syncingUI || this.selectedBone.isEmpty())
            {
                return;
            }

            IKData data = this.getOrCreateData(this.selectedBone);
            data.chainLength = Math.max(0, (int) v.floatValue());
            this.commitChanges();
        });
        this.chainLength.limit(0).integer();
        this.chainLength.tooltip(UIKeys.FORMS_EDITORS_MODEL_IK_CHAIN_LENGTH);

        this.pole = new UIToggle(UIKeys.FORMS_EDITORS_MODEL_IK_POLE, (b) ->
        {
            if (this.syncingUI || this.selectedBone.isEmpty())
            {
                return;
            }

            IKData data = this.getOrCreateData(this.selectedBone);
            data.pole = b.getValue();
            this.updateLabels();
            this.commitChanges();
        });

        this.poleTarget = new UIButton(IKey.EMPTY, (b) ->
        {
            if (this.selectedBone.isEmpty()) return;

            IKData data = this.getOrCreateData(this.selectedBone);
            this.bones.openPickMenu(data.poleTarget, (bone) ->
            {
                data.poleTarget = bone;
                this.updateLabels();
                this.commitChanges();
            });
        });

        this.poleAngle = new UITrackpad((v) ->
        {
            if (this.syncingUI || this.selectedBone.isEmpty())
            {
                return;
            }

            IKData data = this.getOrCreateData(this.selectedBone);
            data.poleAngle = v.floatValue();
            this.commitChanges();
        });
        this.poleAngle.limit(-180D, 180D).increment(5D).values(1D, 0.5D, 5D);
        this.poleAngle.tooltip(UIKeys.FORMS_EDITORS_MODEL_IK_POLE_ANGLE);

        this.softness = new UITrackpad((v) ->
        {
            if (this.syncingUI || this.selectedBone.isEmpty())
            {
                return;
            }

            IKData data = this.getOrCreateData(this.selectedBone);
            data.softness = v.floatValue();
            this.commitChanges();
        });
        this.softness.limit(0D, 1D).increment(0.05D).values(0.05D, 0.01D, 0.1D);
        this.softness.tooltip(UIKeys.FORMS_EDITORS_MODEL_IK_SOFTNESS);

        this.weight = new UITrackpad((v) ->
        {
            if (this.syncingUI || this.selectedBone.isEmpty())
            {
                return;
            }

            IKData data = this.getOrCreateData(this.selectedBone);
            data.weight = v.floatValue();
            this.commitChanges();
        });
        this.weight.limit(0D, 1D).increment(1D).values(0.1D, 0.05D, 0.2D);
        this.weight.tooltip(UIKeys.FORMS_EDITORS_MODEL_IK_WEIGHT);

        this.tipRotation = new UIToggle(UIKeys.FORMS_EDITORS_MODEL_IK_TIP_ROTATION, (b) ->
        {
            if (this.syncingUI || this.selectedBone.isEmpty())
            {
                return;
            }

            IKData data = this.getOrCreateData(this.selectedBone);
            data.tipRotation = b.getValue();
            this.commitChanges();
        });

        this.depenetrate = new UIToggle(UIKeys.FORMS_EDITORS_MODEL_IK_DEPENETRATE, (b) ->
        {
            if (this.syncingUI || this.selectedBone.isEmpty())
            {
                return;
            }

            IKData data = this.getOrCreateData(this.selectedBone);
            data.depenetrate = b.getValue();
            this.commitChanges();
        });
        this.depenetrate.tooltip(UIKeys.FORMS_EDITORS_MODEL_IK_DEPENETRATE_TOOLTIP);

        /* The settings below "Enable IK" only mean anything for a bone that has IK switched on, and
         * the pole pair only while the pole is used. They are grouped so those states can drop the
         * whole group out of the layout instead of leaving a stack of dead fields behind. */
        this.colorFields = UI.column(
            UI.label(UIKeys.FORMS_EDITORS_MODEL_IK_COLOR).marginTop(UIConstants.SECTION_GAP),
            this.color
        );
        this.chainFields = UI.column(
            this.target,
            UI.label(UIKeys.FORMS_EDITORS_MODEL_IK_CHAIN_LENGTH).marginTop(UIConstants.SECTION_GAP),
            this.chainLength,
            this.pole
        );
        this.poleFields = UI.column(
            this.poleTarget,
            UI.label(UIKeys.FORMS_EDITORS_MODEL_IK_POLE_ANGLE).marginTop(UIConstants.SECTION_GAP),
            this.poleAngle
        );
        this.tuningFields = UI.column(
            UI.label(UIKeys.FORMS_EDITORS_MODEL_IK_SOFTNESS).marginTop(UIConstants.SECTION_GAP),
            this.softness,
            UI.label(UIKeys.FORMS_EDITORS_MODEL_IK_WEIGHT).marginTop(UIConstants.SECTION_GAP),
            this.weight,
            this.tipRotation,
            this.depenetrate
        );

        this.settings = new UISection(UIKeys.FORMS_EDITORS_MODEL_IK_SETTINGS);
        this.settings.rememberAs("form_model_ik_settings");

        this.options.add(
            this.debug,
            this.bones,
            this.settings
        );
        this.bones.expandUntil(this.options);
    }

    /**
     * Rebuild the settings section for the current state, so an inactive group leaves the layout
     * rather than sitting there greyed out. "Enable IK" always stays as the section's anchor.
     */
    private void updateSettingsFields(boolean active, boolean poleOn, boolean colored)
    {
        this.settings.fields.removeAll();
        this.settings.fields.add(this.boneController);
        this.settings.fields.add(this.enabled);

        if (colored)
        {
            this.settings.fields.add(this.colorFields);
        }

        if (active)
        {
            this.settings.fields.add(this.chainFields);

            if (poleOn)
            {
                this.settings.fields.add(this.poleFields);
            }

            this.settings.fields.add(this.tuningFields);
        }

        this.options.resize();
    }

    @Override
    public void startEdit(ModelForm form)
    {
        super.startEdit(form);

        if (this.bones.setModel(form, ModelFormRenderer.getModel(form)))
        {
            this.setElementsEnabled(true);

            this.load();
        }
        else
        {
            this.selectedBone = "";
            this.ikData.clear();

            this.setElementsEnabled(false);
        }

        this.updateLabels();
        this.options.resize();
    }

    /**
     * Only the list needs switching: every field below it is added by {@link #updateSettingsFields}
     * exactly when it applies, and "Enable IK" follows the list in {@link #updateLabels}.
     */
    private void setElementsEnabled(boolean enabled)
    {
        this.bones.setEnabled(enabled);
    }

    @Override
    public boolean pickBoneInList(String bone)
    {
        if (!this.bones.has(bone))
        {
            return false;
        }

        this.selectedBone = bone;
        this.bones.setCurrentScroll(bone);
        this.updateLabels();

        return true;
    }

    @Override
    public boolean isAdvancedFormPanel()
    {
        return true;
    }

    private void updateLabels()
    {
        if (this.target == null || this.enabled == null)
        {
            return;
        }

        IKData data = this.ikData.get(this.selectedBone);

        String targetLabel = data == null ? "" : data.target;
        boolean active = data != null && data.enabled;
        boolean poleOn = data != null && data.pole;
        boolean canEdit = !this.selectedBone.isEmpty() && this.bones.isEnabled() && active;
        boolean colored = !this.selectedBone.isEmpty() && this.bones.isEnabled() && data != null && (data.enabled || data.controller);

        this.syncingUI = true;

        try
        {
            this.target.label = UIKeys.FORMS_EDITORS_MODEL_IK_TARGET.format(this.formatBone(targetLabel));
            this.chainLength.setValue(data == null ? ModelIKConfig.DEFAULT_CHAIN_LENGTH : data.chainLength);
            this.pole.setValue(poleOn);
            this.poleTarget.label = UIKeys.FORMS_EDITORS_MODEL_IK_POLE_TARGET.format(this.formatBone(data == null ? "" : data.poleTarget));
            this.poleAngle.setValue(data == null ? ModelIKConfig.DEFAULT_POLE_ANGLE : data.poleAngle);
            this.softness.setValue(data == null ? ModelIKConfig.DEFAULT_SOFTNESS : data.softness);
            this.weight.setValue(data == null ? ModelIKConfig.DEFAULT_WEIGHT : data.weight);
            this.tipRotation.setValue(data != null && data.tipRotation);
            this.depenetrate.setValue(data != null && data.depenetrate);
            this.color.setColor(data == null ? ModelIKConfig.DEFAULT_COLOR : data.color);
            this.boneController.setEnabled(this.bones.isEnabled() && !this.selectedBone.isEmpty());
            this.boneController.setValue(data != null && data.controller);
            this.enabled.setEnabled(this.bones.isEnabled() && !this.selectedBone.isEmpty());
            this.enabled.setValue(active);
        }
        finally
        {
            this.syncingUI = false;
        }

        this.updateSettingsFields(canEdit, poleOn, colored);
    }

    private IKData getOrCreateData(String bone)
    {
        return this.ikData.computeIfAbsent(bone, k -> new IKData());
    }

    private String formatBone(String bone)
    {
        return bone == null || bone.isEmpty() ? "-" : bone;
    }

    private void load()
    {
        ModelIKConfig config = null;
        if (this.form != null && this.form.ik.get() instanceof MapType map)
        {
            config = ModelIKIO.fromData(map);
        }

        this.load(config);
    }

    private void load(ModelIKConfig config)
    {
        this.ikData.clear();

        if (config == null || config.chains() == null)
        {
            return;
        }

        List<String> bones = this.bones.getBones();
        boolean filterByBones = bones != null && !bones.isEmpty();

        for (ModelIKConfig.Chain chain : config.chains())
        {
            if (chain == null || chain.tip() == null || chain.tip().isEmpty())
            {
                continue;
            }

            if (filterByBones && !bones.contains(chain.tip()))
            {
                continue;
            }

            IKData data = new IKData();
            data.target = chain.target();
            data.chainLength = chain.chainLength();
            data.pole = chain.pole();
            data.poleTarget = chain.poleTarget();
            data.poleAngle = chain.poleAngle();
            data.softness = chain.softness();
            data.weight = chain.weight();
            data.enabled = chain.enabled();
            data.tipRotation = chain.tipRotation();
            data.depenetrate = chain.depenetrate();
            this.ikData.put(chain.tip(), data);
        }

        for (String controller : config.controllers())
        {
            if (!filterByBones || bones.contains(controller))
            {
                this.getOrCreateData(controller).controller = true;
            }
        }

        for (Map.Entry<String, Integer> color : config.colors().entrySet())
        {
            IKData data = this.ikData.get(color.getKey());

            if (data != null)
            {
                data.color = color.getValue();
            }
        }
    }

    private MapType toPresetData()
    {
        List<String> bones = this.bones.getBones();
        boolean filterByBones = bones != null && !bones.isEmpty();
        List<ModelIKConfig.Chain> out = new ArrayList<>();
        List<String> controllers = new ArrayList<>();
        Map<String, Integer> colors = new HashMap<>();

        for (Map.Entry<String, IKData> entry : this.ikData.entrySet())
        {
            String tip = entry.getKey();
            IKData data = entry.getValue();

            if (tip == null || tip.isEmpty() || data == null)
            {
                continue;
            }

            if (data.controller && (!filterByBones || bones.contains(tip)))
            {
                controllers.add(tip);
            }

            if (data.color != ModelIKConfig.DEFAULT_COLOR)
            {
                colors.put(tip, data.color);
            }

            if (data.target == null || data.target.isEmpty())
            {
                continue;
            }

            if (filterByBones && (!bones.contains(tip) || !bones.contains(data.target)))
            {
                continue;
            }

            out.add(new ModelIKConfig.Chain(tip, data.target, data.chainLength, data.pole, data.poleTarget, data.poleAngle, data.softness, data.weight, data.enabled, data.tipRotation, data.depenetrate));
        }

        return ModelIKIO.toData(new ModelIKConfig(out, controllers, colors));
    }

    private void applyPresetData(MapType map)
    {
        String current = this.selectedBone;

        this.load(ModelIKIO.fromData(map));

        if (!this.bones.has(current))
        {
            current = this.bones.getFirstBone();
        }

        this.selectedBone = current;

        if (current.isEmpty())
        {
            this.bones.deselect();
        }
        else
        {
            this.bones.setCurrentScroll(current);
        }

        this.updateLabels();
        this.commitChanges();
    }

    private void commitChanges()
    {
        if (this.form == null)
        {
            return;
        }

        MapType map = this.toPresetData();
        this.form.ik.set(map.isEmpty() ? null : map);
    }
}
