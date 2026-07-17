package mchorse.bbs_mod.forms.states;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValuePoseTransform;
import mchorse.bbs_mod.settings.values.core.ValuePoseTree;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * An animation state's property channels, keyed by form property path. Unlike
 * replay/film animation (embedded per-property tracks), states keep a channel
 * cluster: several states can animate the same property simultaneously, each
 * with its own fade blending, so their keyframes can't live inside the property.
 *
 * Values are applied as transient runtime overrides each frame and reset after
 * rendering (see {@link StatePlayer}). Special paths: {@code .../pose} drives a
 * model form's whole pose (layered via {@link ValuePoseTree#setStatePose(Pose)}),
 * {@code .../pose/<bone>} adds onto a single bone, and
 * {@code .../material_textures/<material>} overrides a material's texture.
 */
public class StateProperties extends ValueGroup
{
    private static final String POSE = "pose";
    private static final String MATERIAL_TEXTURES = "material_textures";

    /* Pre-rewrite channel key grammars, migrated on load */
    private static final String LEGACY_POSE_BONES = "pose.bones.";
    private static final String LEGACY_MATERIAL_TEXTURES = "texture.materials.";

    public final Map<String, KeyframeChannel> properties = new HashMap<>();

    public StateProperties(String id)
    {
        super(id);
    }

    /* Path grammar */

    private static String normalizeKey(String key)
    {
        if (key == null)
        {
            return null;
        }

        key = key.replace(LEGACY_POSE_BONES, POSE + FormUtils.PATH_SEPARATOR);
        key = key.replace(LEGACY_MATERIAL_TEXTURES, MATERIAL_TEXTURES + FormUtils.PATH_SEPARATOR);

        return key;
    }

    /** Whether the key addresses a model form's whole pose ({@code pose} or {@code <formPath>/pose}). */
    public static boolean isWholePoseKey(String key)
    {
        return key != null && (key.equals(POSE) || key.endsWith(FormUtils.PATH_SEPARATOR + POSE));
    }

    /** A path whose second-to-last segment is the given group id ({@code [formPath/]<group>/<name>}). */
    private static ParsedPath parseGrouped(String key, String group)
    {
        if (key == null)
        {
            return null;
        }

        String[] segments = key.split(FormUtils.PATH_SEPARATOR);

        if (segments.length < 2 || !segments[segments.length - 2].equals(group))
        {
            return null;
        }

        String name = segments[segments.length - 1];
        String formPath = String.join(FormUtils.PATH_SEPARATOR, Arrays.asList(segments).subList(0, segments.length - 2));

        return new ParsedPath(formPath, name);
    }

    public static ParsedPath parseBoneKey(String key)
    {
        return parseGrouped(key, POSE);
    }

    public static ParsedPath parseMaterialKey(String key)
    {
        return parseGrouped(key, MATERIAL_TEXTURES);
    }

    public static String toBoneKey(String formPath, String bone)
    {
        String tail = POSE + FormUtils.PATH_SEPARATOR + bone;

        return formPath == null || formPath.isEmpty() ? tail : formPath + FormUtils.PATH_SEPARATOR + tail;
    }

    public static record ParsedPath(String formPath, String name)
    {}

    private static Form resolveForm(Form root, String formPath)
    {
        return formPath == null || formPath.isEmpty() ? root : FormUtils.getForm(root, formPath);
    }

    /* Channels */

    public KeyframeChannel getOrCreate(Form form, String key)
    {
        key = normalizeKey(key);

        BaseValue value = this.get(key);

        if (value instanceof KeyframeChannel channel)
        {
            return channel;
        }

        BaseValue property = FormUtils.getValue(form, key);

        if (property != null && property.isVisible() && property instanceof BaseKeyframeFactoryValue<?> keyframeFactoryValue)
        {
            return this.registerChannel(key, keyframeFactoryValue.getFactory());
        }

        /* The model form's pose is a value tree rather than a single property,
         * but states still animate it as one whole-pose channel */
        if (isWholePoseKey(key) && property instanceof ValuePoseTree)
        {
            return this.registerChannel(key, KeyframeFactories.POSE);
        }

        if (parseBoneKey(key) != null)
        {
            return this.registerChannel(key, KeyframeFactories.POSE_TRANSFORM);
        }

        if (parseMaterialKey(key) != null)
        {
            return this.registerChannel(key, KeyframeFactories.LINK);
        }

        return null;
    }

    public KeyframeChannel registerChannel(String key, IKeyframeFactory factory)
    {
        KeyframeChannel channel = this.properties.get(key);

        if (channel == null)
        {
            channel = new KeyframeChannel(key, factory);

            this.properties.put(key, channel);
            this.add(channel);
        }

        return channel;
    }

    /** The channel already driving the key, or null when it isn't registered (never creates) — the peek to {@link #getOrCreate}. */
    public KeyframeChannel getChannel(String key)
    {
        return this.properties.get(normalizeKey(key));
    }

    /** Whether a channel is registered for the key (empty or not). */
    public boolean has(String key)
    {
        return this.properties.containsKey(normalizeKey(key));
    }

    /**
     * Whether a non-empty channel drives the key — mirrors {@link mchorse.bbs_mod.film.replays.ReplayKeyframes#isAnimated}:
     * an empty channel keeps the property's static value in charge.
     */
    public boolean isAnimated(String key)
    {
        KeyframeChannel channel = this.getChannel(key);

        return channel != null && !channel.isEmpty();
    }

    /**
     * Detach a channel, reverting the property to its static value. Its transient
     * override (whole-pose, bone runtime, material) is cleared right away so the
     * preview drops the animated value — {@link #resetProperties} only visits
     * surviving channels.
     */
    public void removeChannel(Form form, String key)
    {
        key = normalizeKey(key);

        KeyframeChannel channel = this.properties.remove(key);

        if (channel != null)
        {
            this.remove(channel);
            this.resetChannel(form, key);
        }
    }

    /* Application */

    public void applyProperties(Form form, float tick)
    {
        this.applyProperties(form, tick, 1F);
    }

    public void applyProperties(Form form, float tick, float blend)
    {
        if (form == null)
        {
            return;
        }

        float clampedBlend = MathUtils.clamp(blend, 0F, 1F);

        /* Whole-pose channels must layer before per-bone additions */
        for (KeyframeChannel value : this.properties.values())
        {
            if (isWholePoseKey(value.getId()))
            {
                this.applyProperty(tick, form, value, clampedBlend);
            }
        }

        for (KeyframeChannel value : this.properties.values())
        {
            if (!isWholePoseKey(value.getId()))
            {
                this.applyProperty(tick, form, value, clampedBlend);
            }
        }
    }

    private void applyProperty(float tick, Form form, KeyframeChannel value, float blend)
    {
        String id = value.getId();

        if (isWholePoseKey(id))
        {
            String formPath = id.equals(POSE) ? "" : id.substring(0, id.length() - (FormUtils.PATH_SEPARATOR + POSE).length());

            if (resolveForm(form, formPath) instanceof ModelForm modelForm)
            {
                /* findSegment already returns a fully set-up segment */
                KeyframeSegment segment = value.findSegment(tick);

                if (segment != null)
                {
                    Pose interpolated = (Pose) this.interpolateValue(value, modelForm.pose.getUnderlying(), segment, blend);

                    modelForm.pose.setStatePose(interpolated.copy());
                }
            }

            return;
        }

        ParsedPath bonePath = parseBoneKey(id);

        if (bonePath != null)
        {
            if (resolveForm(form, bonePath.formPath()) instanceof ModelForm modelForm)
            {
                /* Bone tracks override the bone leaf's runtime value, exactly like the
                 * film's per-bone channels (see ReplayKeyframes): the preview reads the
                 * result through pose.get(), and the pose editor's gizmo can point that
                 * runtime straight at the transform it perturbs while sampling its axes.
                 * Materialize the leaf quietly so a fresh form is driven without dirtying. */
                ValuePoseTransform bone = modelForm.pose.getOrCreateQuiet(bonePath.name());
                KeyframeSegment segment = value.findSegment(tick);

                if (segment != null)
                {
                    /* Blend from the bone's current value toward the keyframed transform
                     * (fade in), landing exactly on it at full blend */
                    PoseTransform interpolated = (PoseTransform) this.interpolateValue(value, bone.get(), segment, blend);

                    bone.setRuntimeValue(interpolated);
                }
                else if (blend >= 1F)
                {
                    bone.setRuntimeValue(null);
                }
            }

            return;
        }

        ParsedPath materialPath = parseMaterialKey(id);

        if (materialPath != null)
        {
            if (resolveForm(form, materialPath.formPath()) instanceof ModelForm modelForm)
            {
                /* findSegment already returns a fully set-up segment */
                KeyframeSegment segment = value.findSegment(tick);

                if (segment != null)
                {
                    modelForm.materialTextureOverrides.put(materialPath.name(), (Link) segment.createInterpolated());
                }
                else if (blend >= 1F)
                {
                    modelForm.materialTextureOverrides.remove(materialPath.name());
                }
            }

            return;
        }

        BaseValueBasic property = FormUtils.getProperty(form, id);

        if (property == null)
        {
            return;
        }

        /* findSegment already returns a fully set-up segment */
        KeyframeSegment segment = value.findSegment(tick);

        if (segment != null)
        {
            Object interpolated = this.interpolateValue(value, property.get(), segment, blend);

            property.setRuntimeValue(interpolated);
        }
        else if (blend >= 1F)
        {
            property.setRuntimeValue(null);
        }
    }

    private Object interpolateValue(KeyframeChannel value, Object current, KeyframeSegment segment, float blend)
    {
        if (blend < 1F)
        {
            IKeyframeFactory factory = value.getFactory();
            Object v = factory.copy(current);
            Object a = factory.copy(segment.createInterpolated());
            Object interpolated = factory.interpolate(v, v, a, a, Interpolations.LINEAR, blend);

            return factory.copy(interpolated);
        }

        return segment.createInterpolated();
    }

    public void resetProperties(Form form)
    {
        if (form == null)
        {
            return;
        }

        for (KeyframeChannel value : this.properties.values())
        {
            this.resetChannel(form, value.getId());
        }
    }

    /** Clear one channel's transient override, reverting its property to the static value. */
    private void resetChannel(Form form, String id)
    {
        if (isWholePoseKey(id))
        {
            String formPath = id.equals(POSE) ? "" : id.substring(0, id.length() - (FormUtils.PATH_SEPARATOR + POSE).length());

            if (resolveForm(form, formPath) instanceof ModelForm modelForm)
            {
                modelForm.pose.setStatePose(null);
            }

            return;
        }

        ParsedPath bonePath = parseBoneKey(id);

        if (bonePath != null)
        {
            if (resolveForm(form, bonePath.formPath()) instanceof ModelForm modelForm)
            {
                ValuePoseTransform bone = modelForm.pose.getBone(bonePath.name());

                if (bone != null)
                {
                    bone.setRuntimeValue(null);
                }
            }

            return;
        }

        ParsedPath materialPath = parseMaterialKey(id);

        if (materialPath != null)
        {
            if (resolveForm(form, materialPath.formPath()) instanceof ModelForm modelForm)
            {
                modelForm.materialTextureOverrides.remove(materialPath.name());
            }

            return;
        }

        BaseValueBasic property = FormUtils.getProperty(form, id);

        if (property != null)
        {
            property.setRuntimeValue(null);
        }
    }

    public void cleanUp()
    {
        Iterator<KeyframeChannel> it = this.properties.values().iterator();

        while (it.hasNext())
        {
            KeyframeChannel next = it.next();

            if (next.isEmpty())
            {
                it.remove();
                this.remove(next);
            }
        }
    }

    @Override
    public void fromData(BaseType data)
    {
        super.fromData(data);

        this.removeAll();
        this.properties.clear();

        if (!data.isMap())
        {
            return;
        }

        MapType map = data.asMap();

        for (String key : map.keys())
        {
            MapType mapType = map.getMap(key);

            if (mapType.isEmpty())
            {
                continue;
            }

            String normalized = normalizeKey(key);
            KeyframeChannel property = new KeyframeChannel(normalized, null);

            property.fromData(mapType);

            /* Patch 1.1.1 changes to lighting property */
            if (normalized.endsWith("lighting") && property.getFactory() == KeyframeFactories.BOOLEAN)
            {
                KeyframeChannel newProperty = new KeyframeChannel(normalized, KeyframeFactories.FLOAT);

                for (Object keyframe : property.getKeyframes())
                {
                    Keyframe kf = (Keyframe) keyframe;
                    Boolean v = (Boolean) kf.getValue();

                    newProperty.insert(kf.getTick(), v ? 1F : 0F);
                }

                property = newProperty;
            }

            /* Convert transform to pose_transform for legacy pose bone channels */
            if (property.getFactory() == KeyframeFactories.TRANSFORM && parseBoneKey(normalized) != null)
            {
                KeyframeChannel newChannel = new KeyframeChannel(normalized, KeyframeFactories.POSE_TRANSFORM);

                for (Object o : property.getKeyframes())
                {
                    Keyframe kf = (Keyframe) o;
                    Object value = kf.getValue();
                    PoseTransform newValue = new PoseTransform();

                    if (value instanceof Transform)
                    {
                        newValue.copy((Transform) value);
                    }

                    Keyframe newKf = new Keyframe(kf.getId(), KeyframeFactories.POSE_TRANSFORM, kf.getTick(), newValue);

                    newKf.getInterpolation().copy(kf.getInterpolation());
                    newChannel.add(newKf);
                }

                newChannel.sort();
                property = newChannel;
            }

            if (property.getFactory() != null)
            {
                this.properties.put(normalized, property);
                this.add(property);
            }
        }
    }

    @Override
    protected boolean canPersist(BaseValue value)
    {
        if (value instanceof KeyframeChannel<?> channel)
        {
            return !channel.isEmpty();
        }

        return super.canPersist(value);
    }
}
