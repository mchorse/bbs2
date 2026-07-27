package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.ik.IKControl;
import mchorse.bbs_mod.cubic.ik.IKControls;
import mchorse.bbs_mod.cubic.ik.ModelIKConfig;
import mchorse.bbs_mod.cubic.ik.ModelIKDebug;
import mchorse.bbs_mod.cubic.ik.ModelIKIO;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.forms.values.ValueAnchor;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Film-only editor for a model form's animatable IK: it keyframes the per-chain
 * scalars (influence, softness, pole angle, enabled, pole) of {@code form.ikControls}
 * at the playhead and rebinds the chain's IK and pole targets to another replay's
 * attachment (through {@code form.ikTargets}/{@code form.poleTargets}). Mimics the
 * removed IK keyframe value panel, but drives every field through the
 * {@link mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding} auto-key choke point,
 * so edits key at the playhead and carry the track menu, the keyframe accent and
 * the insert-frame ("I") key.
 *
 * <p>The chain structure (which bone is a chain, its length and base target) is not
 * keyframable and stays in the standalone form editor; this tab lists the configured
 * chains (by tip) and only animates/rebinds them. Registered on the film's inline
 * editor for every model form (see {@link UIForm#registerFilmIKPanel()}), never on
 * the standalone editor.</p>
 */
public class UIIKFormPanel extends UIModelAnimationFormPanel
{
    public UIToggle debug;
    public UIStringList chains;
    public UITrackpad weight;
    public UITrackpad softness;
    public UITrackpad poleAngle;
    public UIToggle enabled;
    public UIToggle pole;
    public TargetSection ikTarget;
    public TargetSection poleTarget;

    private String selectedTip = "";
    private final List<ModelIKConfig.Chain> configChains = new ArrayList<>();

    public UIIKFormPanel(UIForm editor)
    {
        super(editor);

        this.debug = new UIToggle(UIKeys.FORMS_EDITORS_MODEL_IK_DEBUG, (b) ->
        {
            ModelIKDebug.enabled = b.getValue();
            ModelIKDebug.editing = b.getValue();
        });
        this.debug.setValue(ModelIKDebug.enabled);

        this.chains = new UIStringList((l) ->
        {
            this.selectedTip = l.isEmpty() ? "" : l.get(0);
            this.refresh();
        });
        this.chains.background().h(UIConstants.LIST_ITEM_HEIGHT * 6);

        this.weight = new UITrackpad((v) -> this.editControl((c) -> c.weight = v.floatValue()));
        this.weight.limit(0D, 1D).increment(0.1D).values(0.1D, 0.05D, 0.2D);
        this.animate(this.weight, this::ikControls, () -> this.weight.isDragging() || this.weight.textbox.isFocused(), (IKControls c) -> this.weight.setValue(this.displayControl(c).weight));

        this.softness = new UITrackpad((v) -> this.editControl((c) -> c.softness = v.floatValue()));
        this.softness.limit(0D, 1D).increment(0.05D).values(0.05D, 0.01D, 0.1D);
        this.animate(this.softness, this::ikControls, () -> this.softness.isDragging() || this.softness.textbox.isFocused(), (IKControls c) -> this.softness.setValue(this.displayControl(c).softness));

        this.poleAngle = new UITrackpad((v) -> this.editControl((c) -> c.poleAngle = v.floatValue()));
        this.poleAngle.limit(-180D, 180D).increment(5D).values(1D, 0.5D, 5D);
        this.animate(this.poleAngle, this::ikControls, () -> this.poleAngle.isDragging() || this.poleAngle.textbox.isFocused(), (IKControls c) -> this.poleAngle.setValue(this.displayControl(c).poleAngle));

        this.enabled = new UIToggle(UIKeys.FORMS_EDITORS_MODEL_IK_ENABLED, (b) -> this.editControl((c) -> c.enabled = b.getValue()));
        this.animate(this.enabled, this::ikControls, () -> false, (IKControls c) -> this.enabled.setValue(this.displayControl(c).enabled));

        this.pole = new UIToggle(UIKeys.FORMS_EDITORS_MODEL_IK_POLE, (b) -> this.editControl((c) -> c.pole = b.getValue()));
        this.animate(this.pole, this::ikControls, () -> false, (IKControls c) -> this.pole.setValue(this.displayControl(c).pole));

        this.ikTarget = new TargetSection(UIKeys.FILM_PROPERTIES_IK_TARGET, "form_ik_target", this::ikTargetAnchor);
        this.poleTarget = new TargetSection(UIKeys.FILM_PROPERTIES_POLE_TARGET, "form_ik_pole_target", this::poleTargetAnchor);

        UISection settings = new UISection(UIKeys.FORMS_EDITORS_MODEL_IK_SETTINGS);

        settings.fields.add(
            this.enabled,
            UI.label(UIKeys.FORMS_EDITORS_MODEL_IK_WEIGHT).marginTop(UIConstants.SECTION_GAP),
            this.weight,
            UI.label(UIKeys.FORMS_EDITORS_MODEL_IK_SOFTNESS).marginTop(UIConstants.SECTION_GAP),
            this.softness,
            this.pole,
            UI.label(UIKeys.FORMS_EDITORS_MODEL_IK_POLE_ANGLE).marginTop(UIConstants.SECTION_GAP),
            this.poleAngle
        );
        settings.rememberAs("form_ik_controls");

        this.options.add(this.debug, this.chains, settings, this.ikTarget.section, this.poleTarget.section);
        this.chains.expandUntil(this.options);
    }

    @Override
    public void startEdit(ModelForm form)
    {
        super.startEdit(form);

        ModelInstance model = ModelFormRenderer.getModel(form);
        boolean available = model != null && model.model != null;

        this.fillChains();

        List<String> tips = this.chains.getList();
        String preferred = this.selectedTip;

        if (preferred.isEmpty() || !tips.contains(preferred))
        {
            preferred = tips.isEmpty() ? "" : tips.get(0);
        }

        this.chains.setEnabled(available && !tips.isEmpty());
        this.debug.setValue(ModelIKDebug.enabled);

        if (preferred.isEmpty())
        {
            this.selectedTip = "";
            this.chains.deselect();
        }
        else
        {
            this.selectedTip = preferred;
            this.chains.setCurrentScroll(preferred);
        }

        this.refresh();
        this.options.resize();
    }

    @Override
    public boolean pickBoneInList(String bone)
    {
        if (bone == null || bone.isEmpty() || !this.chains.getList().contains(bone))
        {
            return false;
        }

        this.selectedTip = bone;
        this.chains.setCurrentScroll(bone);
        this.refresh();

        return true;
    }

    /** Update per-field enablement for the current selection (values self-sync from the tracks). */
    private void refresh()
    {
        boolean has = !this.selectedTip.isEmpty() && this.chains.isEnabled();
        ModelIKConfig.Chain chain = this.findChain(this.selectedTip);
        boolean hasTarget = has && chain != null && chain.target() != null && !chain.target().isEmpty();
        boolean hasPole = has && chain != null && chain.pole() && chain.poleTarget() != null && !chain.poleTarget().isEmpty();

        this.weight.setEnabled(has);
        this.softness.setEnabled(has);
        this.poleAngle.setEnabled(has);
        this.enabled.setEnabled(has);
        this.pole.setEnabled(has);

        this.ikTarget.setSectionEnabled(hasTarget);
        this.poleTarget.setSectionEnabled(hasPole);
    }

    private void fillChains()
    {
        this.configChains.clear();

        List<String> tips = new ArrayList<>();

        if (this.form != null && this.form.ik.get() instanceof MapType map)
        {
            ModelIKConfig config = ModelIKIO.fromData(map);

            if (config != null && config.chains() != null)
            {
                for (ModelIKConfig.Chain chain : config.chains())
                {
                    if (chain == null || chain.tip() == null || chain.tip().isEmpty())
                    {
                        continue;
                    }

                    this.configChains.add(chain);

                    if (chain.enabled())
                    {
                        tips.add(chain.tip());
                    }
                }
            }
        }

        this.chains.setList(tips);
    }

    private ModelIKConfig.Chain findChain(String tip)
    {
        if (tip == null || tip.isEmpty())
        {
            return null;
        }

        for (ModelIKConfig.Chain chain : this.configChains)
        {
            if (tip.equals(chain.tip()))
            {
                return chain;
            }
        }

        return null;
    }

    private BaseKeyframeFactoryValue<IKControls> ikControls()
    {
        return this.form == null ? null : this.form.ikControls;
    }

    private ValueAnchor ikTargetAnchor()
    {
        ModelIKConfig.Chain chain = this.findChain(this.selectedTip);

        if (this.form == null || chain == null || chain.target() == null || chain.target().isEmpty())
        {
            return null;
        }

        return this.form.ikTargets.getOrCreateQuiet(chain.target());
    }

    private ValueAnchor poleTargetAnchor()
    {
        ModelIKConfig.Chain chain = this.findChain(this.selectedTip);

        if (this.form == null || chain == null || !chain.pole() || chain.poleTarget() == null || chain.poleTarget().isEmpty())
        {
            return null;
        }

        return this.form.poleTargets.getOrCreateQuiet(chain.poleTarget());
    }

    /**
     * Edit the selected chain's control at the playhead. Seeds a chain's control
     * from the form's IK config the first time it is touched, so changing one field
     * doesn't snap the others to defaults (the override replaces the config's chain
     * wholesale at playback) — mirrors the removed IK keyframe value panel.
     */
    private void editControl(Consumer<IKControl> consumer)
    {
        if (this.selectedTip.isEmpty())
        {
            return;
        }

        String tip = this.selectedTip;

        this.editValue(this.form.ikControls, (controls) ->
        {
            boolean fresh = !controls.controls.containsKey(tip);
            IKControl control = controls.get(tip);

            if (fresh)
            {
                control.copy(this.configControl(tip));
            }

            consumer.accept(control);
        });
    }

    /** The control values to show: the keyframe's own entry when present, otherwise the config's chain (so fields don't jump to defaults before the first edit). */
    private IKControl displayControl(IKControls controls)
    {
        if (this.selectedTip.isEmpty())
        {
            return IKControl.DEFAULT;
        }

        if (controls != null && controls.controls.containsKey(this.selectedTip))
        {
            return controls.controls.get(this.selectedTip);
        }

        return this.configControl(this.selectedTip);
    }

    private IKControl configControl(String tip)
    {
        IKControl control = new IKControl();
        ModelIKConfig.Chain chain = this.findChain(tip);

        if (chain != null)
        {
            control.weight = chain.weight();
            control.softness = chain.softness();
            control.poleAngle = chain.poleAngle();
            control.pole = chain.pole();
            control.enabled = chain.enabled();
        }

        return control;
    }
}
