package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.values.ValuePoint;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.core.ValueForm;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import net.minecraft.entity.LivingEntity;

import java.util.Arrays;
import java.util.List;

public class Replay extends ValueGroup
{
    public final ValueForm form = new ValueForm("form");
    public final ReplayProperties props = new ReplayProperties("props");
    public final Clips actions = new Clips("actions", BBSMod.getFactoryActionClips());

    /**
     * This replay's form animation, keyed by form-property path. Kept here on
     * the replay (not embedded in the form) so switching forms preserves the
     * keyframes — see {@link ReplayKeyframes}.
     */
    public final ReplayKeyframes animation = new ReplayKeyframes("animation");

    /**
     * Additive animation layers folded on top of {@link #animation} — offset
     * poses/transforms that sum onto the base, replacing the removed pose and
     * transform overlays. See {@link ReplayLayers}.
     */
    public final ReplayLayers layers = new ReplayLayers("layers");

    public final ValueBoolean enabled = new ValueBoolean("enabled", true);
    /**
     * Single-level folder name for the replay list (empty = root). No {@code /} — see {@link #normalizeCategory(String)}.
     */
    public final ValueString category = new ValueString("category", "");
    public final ValueString label = new ValueString("label", "");
    public final ValueString nameTag = new ValueString("name_tag", "");
    public final ValueBoolean shadow = new ValueBoolean("shadow", true);
    public final ValueFloat shadowSize = new ValueFloat("shadow_size", 0.5F);
    /** When enabled, the shadow follows the form's perceived position (anchor/transform motion). */
    public final ValueBoolean shadowFollow = new ValueBoolean("shadow_follow", false);
    /** Extra world-space offset added to the followed shadow position (corrects a model's shifted floor level). */
    public final ValuePoint shadowOffset = new ValuePoint("shadow_offset", new Point(0, 0, 0));
    public final ValueInt looping = new ValueInt("looping", 0);

    public final ValueBoolean actor = new ValueBoolean("actor", false);
    public final ValueBoolean fp = new ValueBoolean("fp", false);
    public final ValueBoolean relative = new ValueBoolean("relative", false);
    public final ValuePoint relativeOffset = new ValuePoint("relativeOffset", new Point(0, 0, 0));

    public final ValueBoolean axesPreview = new ValueBoolean("axes_preview", false);
    public final ValueString axesPreviewBone = new ValueString("axes_preview_bone", "");

    public Replay(String id)
    {
        super(id);

        this.add(this.form);
        this.add(this.props);
        this.add(this.actions);
        this.add(this.animation);
        this.add(this.layers);

        this.add(this.enabled);
        this.add(this.category);
        this.add(this.label);
        this.add(this.nameTag);
        this.add(this.shadow);
        this.add(this.shadowSize);
        this.add(this.shadowFollow);
        this.add(this.shadowOffset);
        this.add(this.looping);

        this.add(this.actor);
        this.add(this.fp);
        this.add(this.relative);
        this.add(this.relativeOffset);

        this.add(this.axesPreview);
        this.add(this.axesPreviewBone);
    }

    /**
     * The replay-level display properties that can carry keyframe tracks (name
     * tag, shadow toggle/size/offset). The film controller evaluates them every
     * render frame, so their tracks drive the runtime values consumers read.
     */
    public List<BaseKeyframeFactoryValue<?>> getDisplayProperties()
    {
        return Arrays.asList(this.nameTag, this.shadow, this.shadowSize, this.shadowOffset.x, this.shadowOffset.y, this.shadowOffset.z);
    }

    /**
     * Normalizes a user-supplied category: trim, single segment (no {@code /}), empty = root.
     */
    public static String normalizeCategory(String raw)
    {
        if (raw == null)
        {
            return "";
        }

        String s = raw.trim();

        if (s.isEmpty())
        {
            return "";
        }

        int slash = s.indexOf('/');

        if (slash >= 0)
        {
            s = s.substring(0, slash).trim();
        }

        return s.isEmpty() ? "" : s;
    }

    public String getName()
    {
        String label = this.label.get();

        if (!label.isEmpty())
        {
            return label;
        }

        Form form = this.form.get();

        if (form == null)
        {
            return "-";
        }

        return form.getDisplayName();
    }

    public void shift(float tick)
    {
        this.props.shift(tick);
        this.actions.shift(tick);

        for (BaseKeyframeFactoryValue<?> property : this.getDisplayProperties())
        {
            if (property.hasTrack())
            {
                for (Keyframe<?> keyframe : property.getTrack().getKeyframes())
                {
                    keyframe.setTick(keyframe.getTick() + tick);
                }
            }
        }

        /* Form animation lives in the replay's own path-keyed cluster */
        this.animation.shift(tick);

        for (ReplayLayer layer : this.layers.getList())
        {
            layer.keyframes.shift(tick);
        }
    }

    /**
     * Apply this replay's form animation onto the given form at a tick (the
     * live {@link #form} during playback, or a scratch copy the editor poses).
     * Runtime values are self-healing, so this both sets and clears as the
     * channels dictate.
     */
    public void applyAnimation(Form form, float tick)
    {
        this.animation.apply(form, tick);
        this.layers.apply(form, tick, this.animation);
    }

    public void applyActions(LivingEntity actor, SuperFakePlayer fakePlayer, Film film, int tick)
    {
        List<Clip> clips = this.actions.getClips(tick);

        for (Clip clip : clips)
        {
            ((ActionClip) clip).apply(actor, fakePlayer, film, this, tick);
        }
    }

    public void applyClientActions(int tick, IEntity entity, Film film)
    {
        tick = this.getTick(tick);

        List<Clip> clips = this.actions.getClips(tick);

        for (Clip clip : clips)
        {
            if (clip instanceof ActionClip actionClip && actionClip.isClient())
            {
                actionClip.applyClient(entity, film, this, tick);
            }
        }
    }

    public int getTick(int tick)
    {
        return this.looping.get() > 0 ? tick % this.looping.get() : tick;
    }
}