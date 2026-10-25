package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.values.ValuePoint;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.FilmLegacy;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.forms.values.ValueAnchor;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueForm;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.keyframes.AnimationEvaluator;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.minecraft.entity.EntityLivingBase;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Replay extends ValueGroup
{
    public final ValueForm form = new ValueForm("form");
    public final ValueAnchor anchor = new ValueAnchor("anchor", new Anchor());
    public final ReplayProperties props = new ReplayProperties("props");
    public final KeyframeSections sections = new KeyframeSections("sections");
    public final Clips actions = new Clips("actions", BBSMod.getFactoryActionClips());

    public final ReplayKeyframes animation = new ReplayKeyframes("animation");
    public final ReplayLayers layers = new ReplayLayers("layers");
    public final ValueBoolean enabled = new ValueBoolean("enabled", true);
    public final ValueInt enabledStart = new ValueInt("enabled_start", 0, 0, Integer.MAX_VALUE);
    public final ValueInt enabledEnd = new ValueInt("enabled_end", 0, 0, Integer.MAX_VALUE);
    public final ValueString category = new ValueString("category", "");
    public final ValueString label = new ValueString("label", "");
    public final ValueString nameTag = new ValueString("name_tag", "");
    public final ValueBoolean shadow = new ValueBoolean("shadow", true);
    public final ValueFloat shadowSize = new ValueFloat("shadow_size", 0.5F);
    public final ValueBoolean shadowFollow = new ValueBoolean("shadow_follow", false);
    public final ValuePoint shadowOffset = new ValuePoint("shadow_offset", new Point(0, 0, 0));
    public final ValueInt looping = new ValueInt("looping", 0);

    public final ValueBoolean actor = new ValueBoolean("actor", false);
    public final ValueBoolean fp = new ValueBoolean("fp", false);
    public final ValueBoolean relative = new ValueBoolean("relative", false);
    public final ValuePoint relativeOffset = new ValuePoint("relativeOffset", new Point(0, 0, 0));

    public final ValueBoolean axesPreview = new ValueBoolean("axes_preview", false);
    public final ValueString axesPreviewBone = new ValueString("axes_preview_bone", "");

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

    public Replay(String id)
    {
        super(id);

        this.add(this.form);
        this.add(this.anchor);
        this.add(this.props);
        this.add(this.sections);
        this.add(this.actions);
        this.add(this.animation);
        this.add(this.layers);

        this.add(this.enabled);
        this.add(this.enabledStart);
        this.add(this.enabledEnd);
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

    public List<BaseKeyframeFactoryValue<?>> getDisplayProperties()
    {
        return Arrays.asList(this.anchor, this.nameTag, this.shadow, this.shadowSize, this.shadowOffset.x, this.shadowOffset.y, this.shadowOffset.z);
    }

    public boolean isEnabled(float tick)
    {
        int start = this.enabledStart.get();
        int end = this.enabledEnd.get();

        return this.enabled.get()
            && ((start == 0 && end == 0) || (tick >= start && tick < end));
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

        for (KeyframeSection section : this.sections.getList())
        {
            section.start.set(section.getStart() + tick);
        }
    }

    public void applyAnimation(Form form, float tick)
    {
        if (!this.isEnabled(tick))
        {
            return;
        }

        this.applyAnimationAt(form, this.getTick(tick));
    }

    /**
     * Apply the animation at a replay tick (already looped), whether or not the replay is
     * visible at that time.
     */
    public void applyAnimationAt(Form form, float tick)
    {
        for (BaseKeyframeFactoryValue<?> property : this.getDisplayProperties())
        {
            AnimationEvaluator.evaluate(property, tick);
        }

        this.animation.apply(form, tick);
        this.layers.apply(form, tick, this.animation);
    }

    public void applyActions(EntityLivingBase actor, SuperFakePlayer fakePlayer, Film film, int tick)
    {
        if (!this.isEnabled(tick))
        {
            return;
        }

        tick = this.getTick(tick);

        List<Clip> clips = this.actions.getClips(tick);

        for (Clip clip : clips)
        {
            ((ActionClip) clip).apply(actor, fakePlayer, film, this, tick);
        }
    }

    public void applyClientActions(int tick, IEntity entity, Film film)
    {
        if (!this.isEnabled(tick))
        {
            return;
        }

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

    public float getTick(float tick)
    {
        return this.looping.get() > 0 ? tick % this.looping.get() : tick;
    }

    public KeyframeChannel<?> getKeyframeChannel(String id)
    {
        KeyframeChannel<?> channel = this.animation.get(id);

        if (channel != null)
        {
            return channel;
        }

        for (ReplayLayer layer : this.layers.getList())
        {
            channel = layer.keyframes.get(id);

            if (channel != null)
            {
                return channel;
            }
        }

        BaseValue value = this.props.get(id);

        if (value instanceof BaseKeyframeFactoryValue<?> property && property.hasTrack())
        {
            return property.getTrack();
        }

        for (BaseKeyframeFactoryValue<?> property : this.getDisplayProperties())
        {
            if (property.getId().equals(id) && property.hasTrack())
            {
                return property.getTrack();
            }
        }

        return null;
    }

    @Override
    public void fromData(BaseType data)
    {
        super.fromData(data);
        FilmLegacy.migrateAnchor(this, data);
        this.migrateSections();
    }

    private boolean isReplaySectionChannel(String id)
    {
        if (this.props.get(id) instanceof BaseKeyframeFactoryValue<?>)
        {
            return true;
        }

        for (BaseKeyframeFactoryValue<?> property : this.getDisplayProperties())
        {
            if (property.getId().equals(id))
            {
                return true;
            }
        }

        return false;
    }

    private void migrateSections()
    {
        List<KeyframeSection> remove = new ArrayList<>();

        for (KeyframeSection section : new ArrayList<>(this.sections.getList()))
        {
            Set<String> cluster = new HashSet<>();
            Set<String> props = new HashSet<>();

            for (String id : section.getChannels())
            {
                if (this.isReplaySectionChannel(id))
                {
                    props.add(id);
                }
                else
                {
                    cluster.add(id);
                }
            }

            if (!cluster.isEmpty())
            {
                KeyframeSection copy = new KeyframeSection("");

                copy.copy(section);
                copy.channels.set(new HashSet<>(cluster));
                this.animation.sections.add(copy);
                this.animation.sections.sync();
            }

            if (props.isEmpty())
            {
                remove.add(section);
            }
            else
            {
                section.channels.set(new HashSet<>(props));
            }
        }

        for (KeyframeSection section : remove)
        {
            this.sections.removeSection(section);
        }
    }
}
