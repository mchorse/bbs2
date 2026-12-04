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
import mchorse.bbs_mod.settings.values.core.ValueStringList;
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
import java.util.UUID;

public class Replay extends ValueGroup
{
    /**
     * The replay's identity, which unlike its id (its index in the film) survives the
     * replays being reordered or removed. Replays of films saved before it get a new
     * one when the film is loaded, which sticks once the film is saved.
     */
    public final ValueString uuid = new ValueString("uuid", UUID.randomUUID().toString());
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
    public final ValueStringList cameraClips = new ValueStringList("camera_clips");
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
    public final ValueBoolean renderLate = new ValueBoolean("render_late", false);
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

        this.uuid.invisible();

        this.add(this.uuid);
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
        this.add(this.cameraClips);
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
        this.add(this.renderLate);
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
        if (!this.enabled.get())
        {
            return false;
        }

        if (!this.cameraClips.get().isEmpty())
        {
            return this.isInsideCameraClips(tick);
        }

        int start = this.enabledStart.get();
        int end = this.enabledEnd.get();

        return (start == 0 && end == 0) || (tick >= start && tick < end);
    }

    private boolean isInsideCameraClips(float tick)
    {
        Film film = Film.getFilm(this);

        if (film == null)
        {
            return true;
        }

        for (String uuid : this.cameraClips.get())
        {
            Clip clip = film.camera.getClip(uuid);

            if (clip != null && (clip.isInside(tick) || (clip == film.heldCameraClip && tick == clip.tick.get() + clip.duration.get())))
            {
                return true;
            }
        }

        return false;
    }

    public boolean isShownInCameraClip(Clip clip)
    {
        return this.cameraClips.get().contains(clip.uuid.get());
    }

    public void showInCameraClips(List<Clip> clips)
    {
        List<String> uuids = new ArrayList<>();

        for (Clip clip : clips)
        {
            uuids.add(clip.uuid.get());
        }

        this.setCameraClips(uuids);
    }

    public void hideFromCameraClips(List<Clip> clips)
    {
        List<String> uuids = new ArrayList<>(this.cameraClips.get());

        for (Clip clip : clips)
        {
            uuids.remove(clip.uuid.get());
        }

        this.setCameraClips(uuids);
    }

    public void inheritCameraClip(Clip original, Clip part)
    {
        if (this.isShownInCameraClip(original) && !this.isShownInCameraClip(part))
        {
            List<String> uuids = new ArrayList<>(this.cameraClips.get());

            uuids.add(part.uuid.get());
            this.setCameraClips(uuids);
        }
    }

    public void retainCameraClips(Clips camera)
    {
        List<String> uuids = new ArrayList<>(this.cameraClips.get());

        if (uuids.removeIf((uuid) -> camera.getClip(uuid) == null))
        {
            this.setCameraClips(uuids);
        }
    }

    private void setCameraClips(List<String> uuids)
    {
        /* Camera clip links replace the legacy visible range */
        this.enabledStart.set(0);
        this.enabledEnd.set(0);
        this.cameraClips.set(uuids);
    }

    /** Give this replay an identity of its own, e.g. after it was copied from another replay */
    public void regenerateUuid()
    {
        this.uuid.set(UUID.randomUUID().toString());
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
            layer.shift(tick);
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
