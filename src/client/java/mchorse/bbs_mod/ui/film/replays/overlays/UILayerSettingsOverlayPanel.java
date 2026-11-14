package mchorse.bbs_mod.ui.film.replays.overlays;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayLayer;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.utils.AutoKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;

import java.util.List;

/**
 * Settings of one animation layer: name, weight, mute and override mode. An
 * animated weight gets a keyframe at the tick the panel was opened at.
 */
public class UILayerSettingsOverlayPanel extends UIOverlayPanel
{
    public UITextbox name;
    public UITrackpad weight;
    public UIToggle mute;
    public UIToggle override;

    private final Replay replay;
    private final ReplayLayer layer;
    private final int tick;
    private final Runnable tracksChanged;

    private static boolean containsSame(List<?> list, Object object)
    {
        for (Object element : list)
        {
            if (element == object)
            {
                return true;
            }
        }

        return false;
    }

    public UILayerSettingsOverlayPanel(Replay replay, ReplayLayer layer, int tick, Runnable tracksChanged)
    {
        super(UIKeys.FILM_LAYERS_SETTINGS_TITLE);

        this.replay = replay;
        this.layer = layer;
        this.tick = tick;
        this.tracksChanged = tracksChanged;

        this.name = new UITextbox(100, (s) -> this.layer.name.set(s));
        this.name.setText(layer.name.get());
        this.weight = new UITrackpad((v) -> this.setWeight(v.floatValue()));
        this.mute = new UIToggle(UIKeys.FILM_LAYERS_MUTE, layer.isMuted(), (b) -> this.layer.mute.set(b.getValue()));
        this.override = new UIToggle(UIKeys.FILM_LAYERS_OVERRIDE, layer.isOverride(), (b) -> this.setOverride(b.getValue()));
        this.override.tooltip(UIKeys.FILM_LAYERS_OVERRIDE_TOOLTIP);

        this.updateWeightLimit();
        this.weight.setValue(this.layer.weight.evaluateAt(this.tick));

        this.content.column(UIConstants.MARGIN).vertical().stretch().padding(UIConstants.SCROLL_PADDING);
        this.content.add(UI.label(UIKeys.FILM_LAYERS_NAME), this.name);
        this.content.add(UI.label(UIKeys.FILM_LAYERS_WEIGHT_TRACK).marginTop(UIConstants.SECTION_GAP), this.weight);
        this.content.add(this.mute.marginTop(UIConstants.SECTION_GAP), this.override);
    }

    public boolean isLayerAttached()
    {
        Film film = Film.getFilm(this.replay);

        return film != null && containsSame(film.replays.getList(), this.replay) && containsSame(this.replay.layers.getList(), this.layer);
    }

    private void setWeight(float weight)
    {
        if (this.layer.weight.isAnimated())
        {
            BaseValue.edit(this.layer.weight.getTrack(), (track) -> AutoKey.ensureKeyframe(track, this.tick).setValue(weight));
        }
        else
        {
            this.layer.weight.set(weight);
        }
    }

    private void setOverride(boolean override)
    {
        this.replay.layers.setOverride(this.layer, override, this.replay.form.get(), this.replay.animation);
        this.updateWeightLimit();
        this.tracksChanged.run();
    }

    private void updateWeightLimit()
    {
        if (this.layer.isOverride())
        {
            this.weight.limit(0D, 1D);
        }
        else
        {
            this.weight.limit(Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY);
        }
    }

    @Override
    public void applyDefaultSize()
    {
        this.w(200).h(20 + this.content.getFlex().getH());
    }

    @Override
    public void render(UIContext context)
    {
        /* Follow outside changes (undo/redo, weight keys edited in the dope sheet) while idle */
        if (!this.name.textbox.isFocused())
        {
            this.name.setText(this.layer.name.get());
        }

        if (!this.weight.isDragging() && !this.weight.textbox.isFocused())
        {
            this.weight.setValue(this.layer.weight.evaluateAt(this.tick));
        }

        this.mute.setValue(this.layer.isMuted());
        this.override.setValue(this.layer.isOverride());

        super.render(context);
    }
}
