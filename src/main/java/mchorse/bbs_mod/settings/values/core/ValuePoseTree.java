package mchorse.bbs_mod.settings.values.core;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A model form's pose as a value tree: one {@link ValuePoseTransform} child per
 * posed bone, keyed by the bone's name. Each bone is a real property — statically
 * editable and individually animatable via its embedded keyframe track.
 *
 * {@link Pose} stays the runtime aggregate: consumers that need the whole pose
 * (renderers, procedural animation, copy/paste) assemble one via {@link #get()},
 * which prefers each bone's runtime (animated) value the same way a plain leaf
 * property does.
 */
public class ValuePoseTree extends ValueGroup
{
    /**
     * Transient whole-pose override layered by animation states: while set, it
     * replaces the per-bone aggregate the same way state channels used to
     * override the old whole-pose property. Cleared by the states' reset pass.
     */
    private transient Pose statePose;

    public ValuePoseTree(String id)
    {
        super(id);
    }

    public Pose getStatePose()
    {
        return this.statePose;
    }

    public void setStatePose(Pose pose)
    {
        this.statePose = pose;
    }

    public ValuePoseTransform getBone(String name)
    {
        return this.get(name) instanceof ValuePoseTransform bone ? bone : null;
    }

    /**
     * The bone's property, created on first access. Creation is a structural
     * change and goes through pre/post notifications.
     */
    public ValuePoseTransform getOrCreateBone(String name)
    {
        ValuePoseTransform bone = this.getBone(name);

        if (bone == null)
        {
            this.preNotify();
            bone = new ValuePoseTransform(name);
            this.add(bone);
            this.postNotify();
        }

        return bone;
    }

    public List<ValuePoseTransform> getBones()
    {
        List<ValuePoseTransform> bones = new ArrayList<>();

        for (BaseValue child : this.getAll())
        {
            if (child instanceof ValuePoseTransform bone)
            {
                bones.add(bone);
            }
        }

        return bones;
    }

    /**
     * Assemble the runtime-aware aggregate pose: every bone contributes its
     * current value (the evaluated runtime one when animated, the static one
     * otherwise). The result is a fresh copy — mutating it does not write back.
     */
    public Pose get()
    {
        if (this.statePose != null)
        {
            return this.statePose.copy();
        }

        return this.assemble(false);
    }

    /**
     * The runtime-aware aggregate ignoring the states' whole-pose override —
     * what states themselves layer on top of.
     */
    public Pose getUnderlying()
    {
        return this.assemble(false);
    }

    /**
     * Assemble the aggregate of the static bone values only, ignoring any
     * runtime (animated) overrides.
     */
    public Pose buildStaticPose()
    {
        return this.assemble(true);
    }

    private Pose assemble(boolean staticValues)
    {
        Pose pose = new Pose();

        for (ValuePoseTransform bone : this.getBones())
        {
            PoseTransform transform = staticValues ? bone.getOriginalValue() : bone.get();

            if (transform != null && !transform.isDefault())
            {
                pose.transforms.put(bone.getId(), (PoseTransform) transform.copy());
            }
        }

        return pose;
    }

    /**
     * Replace the static bone values with the given aggregate pose (used by
     * whole-pose operations like paste and flip). Bones missing from the pose
     * are reset to identity; embedded tracks are left untouched.
     */
    public void copyStatic(Pose pose)
    {
        this.preNotify();

        Set<String> remaining = new HashSet<>();

        for (ValuePoseTransform bone : this.getBones())
        {
            remaining.add(bone.getId());
        }

        for (Map.Entry<String, PoseTransform> entry : pose.transforms.entrySet())
        {
            ValuePoseTransform bone = this.getBone(entry.getKey());

            if (bone == null)
            {
                bone = new ValuePoseTransform(entry.getKey());
                this.add(bone);
            }

            bone.getOriginalValue().copy(entry.getValue());
            remaining.remove(entry.getKey());
        }

        for (String name : remaining)
        {
            this.getBone(name).getOriginalValue().identity();
        }

        this.postNotify();
    }

    @Override
    protected boolean canPersist(BaseValue value)
    {
        if (value instanceof ValuePoseTransform bone)
        {
            return bone.isAnimated() || !bone.getOriginalValue().isDefault();
        }

        return super.canPersist(value);
    }

    @Override
    public void fromData(BaseType data)
    {
        this.removeAll();

        if (!data.isMap())
        {
            return;
        }

        MapType map = data.asMap();

        /* Bones are data-driven (the model may not even be loaded yet), so
         * children are recreated from scratch instead of filled in place */
        for (String key : map.keys())
        {
            ValuePoseTransform bone = new ValuePoseTransform(key);

            bone.fromData(map.get(key));
            this.add(bone);
        }
    }
}
