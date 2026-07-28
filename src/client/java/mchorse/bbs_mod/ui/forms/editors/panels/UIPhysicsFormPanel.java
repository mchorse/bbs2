package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.physics.ModelPhysicsConfig;
import mchorse.bbs_mod.cubic.physics.ModelPhysicsDebug;
import mchorse.bbs_mod.cubic.physics.ModelPhysicsIO;
import mchorse.bbs_mod.cubic.physics.PhysicsControl;
import mchorse.bbs_mod.cubic.physics.PhysicsControls;
import mchorse.bbs_mod.cubic.physics.WindControl;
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
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * Film-only editor for a model form's animatable physics: it keyframes the per-chain
 * scalars (influence, gravity, damping, stiffness, enabled) of {@code form.physicsControls}
 * and the global wind ({@code form.windControl}) at the playhead, and rebinds the chain's
 * physics target to another replay's attachment ({@code form.physicsTargets}). Mimics the
 * removed physics keyframe value panel, driving every field through the
 * {@link mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding} auto-key choke point.
 *
 * <p>The chain structure (root/end bones, radius, collisions…) is not keyframable and stays
 * in the standalone form editor; this tab lists the configured chains (by root bone) and only
 * animates/rebinds them. Wind is one value for the whole form, so its section doesn't depend
 * on the selected chain. Registered on the film's inline editor for every model form (see
 * {@link UIForm#registerFilmPhysicsPanel()}), never on the standalone editor.</p>
 */
public class UIPhysicsFormPanel extends UIModelAnimationFormPanel
{
    public UIToggle debug;
    public UIStringList chains;
    public UITrackpad weight;
    public UITrackpad gravity;
    public UITrackpad damping;
    public UITrackpad stiffness;
    public UIToggle enabled;
    public TargetSection physicsTarget;

    public UITrackpad windStrength;
    public UITrackpad windX;
    public UITrackpad windY;
    public UITrackpad windZ;
    public UITrackpad windTurbulence;
    public UITrackpad windTurbulenceSpeed;
    public UITrackpad windTurbulenceScale;

    private String selectedRoot = "";

    /**
     * The form's physics config, parsed once per {@link #startEdit} rather than on
     * every frame — the per-field display sync reads it constantly, and the config
     * (chain structure + configured wind) isn't keyframable, so it only changes when
     * the form is switched or re-edited.
     */
    private ModelPhysicsConfig config;

    public UIPhysicsFormPanel(UIForm editor)
    {
        super(editor);

        this.debug = new UIToggle(UIKeys.FORMS_EDITORS_MODEL_PHYSICS_DEBUG, (b) -> ModelPhysicsDebug.enabled = b.getValue());
        this.debug.setValue(ModelPhysicsDebug.enabled);

        this.chains = new UIStringList((l) ->
        {
            this.selectedRoot = l.isEmpty() ? "" : l.get(0);
            this.refresh();
        });
        this.chains.background().cancelScrolling().h(UIConstants.LIST_ITEM_HEIGHT * 6);

        this.weight = new UITrackpad((v) -> this.editControl((c) -> c.weight = v.floatValue()));
        this.weight.limit(0D, 1D).increment(0.1D).values(0.1D, 0.05D, 0.2D);
        this.animate(this.weight, this::physicsControls, () -> this.weight.isDragging() || this.weight.textbox.isFocused(), (PhysicsControls c) -> this.weight.setValue(this.displayControl(c).weight));

        this.gravity = new UITrackpad((v) -> this.editControl((c) -> c.gravity = v.floatValue()));
        this.gravity.increment(0.1D).values(0.1D, 0.05D, 0.2D);
        this.animate(this.gravity, this::physicsControls, () -> this.gravity.isDragging() || this.gravity.textbox.isFocused(), (PhysicsControls c) -> this.gravity.setValue(this.displayControl(c).gravity));

        this.damping = new UITrackpad((v) -> this.editControl((c) -> c.damping = v.floatValue()));
        this.damping.limit(0D, 1D).increment(0.05D).values(0.05D, 0.01D, 0.1D);
        this.animate(this.damping, this::physicsControls, () -> this.damping.isDragging() || this.damping.textbox.isFocused(), (PhysicsControls c) -> this.damping.setValue(this.displayControl(c).damping));

        this.stiffness = new UITrackpad((v) -> this.editControl((c) -> c.stiffness = v.floatValue()));
        this.stiffness.limit(0D, 1D).increment(0.05D).values(0.05D, 0.01D, 0.1D);
        this.animate(this.stiffness, this::physicsControls, () -> this.stiffness.isDragging() || this.stiffness.textbox.isFocused(), (PhysicsControls c) -> this.stiffness.setValue(this.displayControl(c).stiffness));

        this.enabled = new UIToggle(UIKeys.FORMS_EDITORS_MODEL_PHYSICS_ENABLED, (b) -> this.editControl((c) -> c.enabled = b.getValue()));
        this.animate(this.enabled, this::physicsControls, () -> false, (PhysicsControls c) -> this.enabled.setValue(this.displayControl(c).enabled));

        this.physicsTarget = new TargetSection(UIKeys.FILM_PROPERTIES_PHYSICS_TARGET, "form_physics_target", this::physicsTargetAnchor);

        this.buildWindFields();

        UISection settings = new UISection(UIKeys.FORMS_EDITORS_MODEL_PHYSICS_SETTINGS);

        settings.fields.add(
            this.enabled,
            UI.label(UIKeys.FORMS_EDITORS_MODEL_IK_WEIGHT).marginTop(UIConstants.SECTION_GAP),
            this.weight,
            UI.label(UIKeys.FORMS_EDITORS_MODEL_PHYSICS_GRAVITY).marginTop(UIConstants.SECTION_GAP),
            this.gravity,
            UI.label(UIKeys.FORMS_EDITORS_MODEL_PHYSICS_DAMPING).marginTop(UIConstants.SECTION_GAP),
            this.damping,
            UI.label(UIKeys.FORMS_EDITORS_MODEL_PHYSICS_STIFFNESS).marginTop(UIConstants.SECTION_GAP),
            this.stiffness
        );
        settings.rememberAs("form_physics_controls");

        UISection wind = new UISection(UIKeys.FORMS_EDITORS_MODEL_PHYSICS_WIND);

        wind.fields.add(
            UI.label(UIKeys.FORMS_EDITORS_MODEL_PHYSICS_WIND_STRENGTH),
            this.windStrength,
            UI.label(UIKeys.FORMS_EDITORS_MODEL_PHYSICS_WIND_DIRECTION),
            UI.row(this.windX, this.windY, this.windZ),
            UI.label(UIKeys.FORMS_EDITORS_MODEL_PHYSICS_WIND_TURBULENCE),
            this.windTurbulence,
            UI.label(UIKeys.FORMS_EDITORS_MODEL_PHYSICS_WIND_TURBULENCE_SPEED),
            this.windTurbulenceSpeed,
            UI.label(UIKeys.FORMS_EDITORS_MODEL_PHYSICS_WIND_TURBULENCE_SCALE),
            this.windTurbulenceScale
        );
        wind.rememberAs("form_physics_wind");

        this.options.add(this.debug, this.chains, settings, this.physicsTarget.section, wind);
        this.chains.expandUntil(this.options);
    }

    private void buildWindFields()
    {
        this.windStrength = new UITrackpad((v) -> this.editWind((w) -> w.strength = v.floatValue()));
        this.windStrength.onlyNumbers().values(0.1D, 0.01D, 0.5D).increment(0.25D).limit(0D, 10D);
        this.animate(this.windStrength, this::windControl, () -> this.windStrength.isDragging() || this.windStrength.textbox.isFocused(), (WindControl w) -> this.windStrength.setValue(this.displayWind(w).strength));

        this.windX = this.windAxis(Colors.RED, (w, v) -> w.x = v, (w) -> w.x);
        this.windY = this.windAxis(Colors.GREEN, (w, v) -> w.y = v, (w) -> w.y);
        this.windZ = this.windAxis(Colors.BLUE, (w, v) -> w.z = v, (w) -> w.z);

        this.windTurbulence = new UITrackpad((v) -> this.editWind((w) -> w.turbulence = v.floatValue()));
        this.windTurbulence.onlyNumbers().values(0.05D, 0.01D, 0.2D).increment(0.05D).limit(0D, 1D);
        this.animate(this.windTurbulence, this::windControl, () -> this.windTurbulence.isDragging() || this.windTurbulence.textbox.isFocused(), (WindControl w) -> this.windTurbulence.setValue(this.displayWind(w).turbulence));

        this.windTurbulenceSpeed = new UITrackpad((v) -> this.editWind((w) -> w.turbulenceSpeed = v.floatValue()));
        this.windTurbulenceSpeed.onlyNumbers().values(0.1D, 0.05D, 0.5D).increment(0.1D).limit(0D, 10D);
        this.animate(this.windTurbulenceSpeed, this::windControl, () -> this.windTurbulenceSpeed.isDragging() || this.windTurbulenceSpeed.textbox.isFocused(), (WindControl w) -> this.windTurbulenceSpeed.setValue(this.displayWind(w).turbulenceSpeed));

        this.windTurbulenceScale = new UITrackpad((v) -> this.editWind((w) -> w.turbulenceScale = v.floatValue()));
        this.windTurbulenceScale.onlyNumbers().values(0.1D, 0.05D, 0.5D).increment(0.1D).limit(0D, 10D);
        this.animate(this.windTurbulenceScale, this::windControl, () -> this.windTurbulenceScale.isDragging() || this.windTurbulenceScale.textbox.isFocused(), (WindControl w) -> this.windTurbulenceScale.setValue(this.displayWind(w).turbulenceScale));
    }

    private UITrackpad windAxis(int color, WindAxisSetter setter, WindAxisGetter getter)
    {
        UITrackpad trackpad = new UITrackpad((v) -> this.editWind((w) -> setter.set(w, v.floatValue())));

        trackpad.onlyNumbers().values(0.1D, 0.5D, 1D).increment(0.1D);
        trackpad.textbox.setColor(color);
        this.animate(trackpad, this::windControl, () -> trackpad.isDragging() || trackpad.textbox.isFocused(), (WindControl w) -> trackpad.setValue(getter.get(this.displayWind(w))));

        return trackpad;
    }

    private interface WindAxisSetter
    {
        void set(WindControl wind, float value);
    }

    private interface WindAxisGetter
    {
        float get(WindControl wind);
    }

    @Override
    public void startEdit(ModelForm form)
    {
        super.startEdit(form);

        ModelInstance model = ModelFormRenderer.getModel(form);
        boolean available = model != null && model.model != null;

        this.fillChains();

        List<String> roots = this.chains.getList();
        String preferred = this.selectedRoot;

        if (preferred.isEmpty() || !roots.contains(preferred))
        {
            preferred = roots.isEmpty() ? "" : roots.get(0);
        }

        this.chains.setEnabled(available && !roots.isEmpty());
        this.debug.setValue(ModelPhysicsDebug.enabled);
        this.setWindEnabled(available);

        if (preferred.isEmpty())
        {
            this.selectedRoot = "";
            this.chains.deselect();
        }
        else
        {
            this.selectedRoot = preferred;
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

        this.selectedRoot = bone;
        this.chains.setCurrentScroll(bone);
        this.refresh();

        return true;
    }

    private void refresh()
    {
        boolean has = !this.selectedRoot.isEmpty() && this.chains.isEnabled();

        this.weight.setEnabled(has);
        this.gravity.setEnabled(has);
        this.damping.setEnabled(has);
        this.stiffness.setEnabled(has);
        this.enabled.setEnabled(has);

        this.physicsTarget.setSectionEnabled(has);
    }

    private void setWindEnabled(boolean enabled)
    {
        this.windStrength.setEnabled(enabled);
        this.windX.setEnabled(enabled);
        this.windY.setEnabled(enabled);
        this.windZ.setEnabled(enabled);
        this.windTurbulence.setEnabled(enabled);
        this.windTurbulenceSpeed.setEnabled(enabled);
        this.windTurbulenceScale.setEnabled(enabled);
    }

    private void fillChains()
    {
        this.config = this.form != null && this.form.physics.get() instanceof MapType map ? ModelPhysicsIO.fromData(map) : null;

        List<String> roots = new ArrayList<>();

        if (this.config != null && this.config.bones() != null)
        {
            roots.addAll(this.config.bones().keySet());
            Collections.sort(roots);
        }

        this.chains.setList(roots);
    }

    private BaseKeyframeFactoryValue<PhysicsControls> physicsControls()
    {
        return this.form == null ? null : this.form.physicsControls;
    }

    private BaseKeyframeFactoryValue<WindControl> windControl()
    {
        return this.form == null ? null : this.form.windControl;
    }

    private ValueAnchor physicsTargetAnchor()
    {
        if (this.form == null || this.selectedRoot.isEmpty())
        {
            return null;
        }

        return this.form.physicsTargets.getOrCreateQuiet(this.selectedRoot);
    }

    /**
     * Edit the selected chain's control at the playhead, seeding it from the form's
     * physics config the first time it is touched (so changing one field doesn't snap
     * the others to defaults) — mirrors the removed physics keyframe value panel.
     */
    private void editControl(Consumer<PhysicsControl> consumer)
    {
        if (this.selectedRoot.isEmpty())
        {
            return;
        }

        String root = this.selectedRoot;

        this.editValue(this.form.physicsControls, (controls) ->
        {
            boolean fresh = !controls.controls.containsKey(root);
            PhysicsControl control = controls.get(root);

            if (fresh)
            {
                control.copy(this.configControl(root));
            }

            consumer.accept(control);
        });
    }

    private PhysicsControl displayControl(PhysicsControls controls)
    {
        if (this.selectedRoot.isEmpty())
        {
            return PhysicsControl.DEFAULT;
        }

        if (controls != null && controls.controls.containsKey(this.selectedRoot))
        {
            return controls.controls.get(this.selectedRoot);
        }

        return this.configControl(this.selectedRoot);
    }

    private PhysicsControl configControl(String root)
    {
        PhysicsControl control = new PhysicsControl();

        if (this.config != null && this.config.bones() != null)
        {
            ModelPhysicsConfig.Bone bone = this.config.bones().get(root);

            if (bone != null)
            {
                control.weight = bone.weight();
                control.gravity = bone.gravity();
                control.damping = bone.damping();
                control.stiffness = bone.stiffness();
            }
        }

        return control;
    }

    /**
     * Edit the global wind at the playhead, seeding it from the form's physics wind
     * config the first time it is animated (so it starts at the configured wind, not
     * an empty gust) — mirrors the wind sheet's seed.
     */
    private void editWind(Consumer<WindControl> consumer)
    {
        if (this.form == null)
        {
            return;
        }

        boolean seed = !this.isAnimated(this.form.windControl);

        this.editValue(this.form.windControl, (wind) ->
        {
            if (seed && wind.isDefault())
            {
                wind.copy(this.configWind());
            }

            consumer.accept(wind);
        });
    }

    /** The wind to show: the evaluated track value when animated, otherwise the form's wind config (so fields don't jump to defaults before the first edit). */
    private WindControl displayWind(WindControl evaluated)
    {
        if (this.form != null && this.isAnimated(this.form.windControl))
        {
            return evaluated;
        }

        return this.configWind();
    }

    private WindControl configWind()
    {
        WindControl control = new WindControl();

        if (this.config != null)
        {
            ModelPhysicsConfig.Wind wind = this.config.wind();

            control.strength = wind.strength();
            control.x = wind.x();
            control.y = wind.y();
            control.z = wind.z();
            control.turbulence = wind.turbulence();
            control.turbulenceSpeed = wind.turbulenceSpeed();
            control.turbulenceScale = wind.turbulenceScale();
        }

        return control;
    }
}
