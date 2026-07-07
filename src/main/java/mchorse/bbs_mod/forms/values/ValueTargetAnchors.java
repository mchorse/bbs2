package mchorse.bbs_mod.forms.values;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;

import java.util.ArrayList;
import java.util.List;

/**
 * A model form's per-limb target overrides (IK targets, pole targets, physics
 * targets) as a value tree: one {@link ValueAnchor} child per controller/root
 * bone, keyed by its name. A target only has an effect while animated — its
 * track binds the limb to another replay's attachment at playback.
 */
public class ValueTargetAnchors extends ValueGroup
{
    public ValueTargetAnchors(String id)
    {
        super(id);
    }

    public ValueAnchor getAnchor(String name)
    {
        return this.get(name) instanceof ValueAnchor anchor ? anchor : null;
    }

    /**
     * The named target property, created on first access. Creation is a
     * structural change and goes through pre/post notifications.
     */
    public ValueAnchor getOrCreate(String name)
    {
        ValueAnchor anchor = this.getAnchor(name);

        if (anchor == null)
        {
            this.preNotify();
            anchor = new ValueAnchor(name, new Anchor());
            this.add(anchor);
            this.postNotify();
        }

        return anchor;
    }

    /**
     * Materialize the named target property without firing structural
     * notifications. The film's IK/physics panels surface a rebindable target
     * field per selected chain, so the leaf must exist before it is ever animated
     * (for the field's track menu, keyframe accent and playhead display). An
     * un-animated target anchor does not persist ({@link #canPersist}) and has no
     * playback effect, so its silent creation needs no undo entry — the edit that
     * actually animates it captures undo on its own.
     */
    public ValueAnchor getOrCreateQuiet(String name)
    {
        ValueAnchor anchor = this.getAnchor(name);

        if (anchor == null)
        {
            anchor = new ValueAnchor(name, new Anchor());
            this.add(anchor);
        }

        return anchor;
    }

    public List<ValueAnchor> getAnchors()
    {
        List<ValueAnchor> anchors = new ArrayList<>();

        for (BaseValue child : this.getAll())
        {
            if (child instanceof ValueAnchor anchor)
            {
                anchors.add(anchor);
            }
        }

        return anchors;
    }

    @Override
    protected boolean canPersist(BaseValue value)
    {
        if (value instanceof ValueAnchor anchor)
        {
            return anchor.isAnimated();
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

        /* Targets are data-driven (named after model controllers), so children
         * are recreated from scratch instead of filled in place */
        for (String key : map.keys())
        {
            ValueAnchor anchor = new ValueAnchor(key, new Anchor());

            anchor.fromData(map.get(key));
            this.add(anchor);
        }
    }
}
