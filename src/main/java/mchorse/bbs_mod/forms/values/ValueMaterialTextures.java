package mchorse.bbs_mod.forms.values;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueLink;

/**
 * A model form's per-material textures as a value tree: one {@link ValueLink}
 * child per material, keyed by the material's name. Each material's texture is
 * a real property — statically pickable in the editor and animatable via its
 * embedded keyframe track (the renderer reads {@link #getLink(String)}, which
 * yields the evaluated runtime value during playback).
 */
public class ValueMaterialTextures extends ValueGroup
{
    public ValueMaterialTextures(String id)
    {
        super(id);
    }

    public ValueLink getTexture(String material)
    {
        return this.get(material) instanceof ValueLink link ? link : null;
    }

    /**
     * The material's texture property, created on first access. Creation is a
     * structural change and goes through pre/post notifications.
     */
    public ValueLink getOrCreate(String material)
    {
        ValueLink link = this.getTexture(material);

        if (link == null)
        {
            this.preNotify();
            link = new ValueLink(material, null);
            this.add(link);
            this.postNotify();
        }

        return link;
    }

    /**
     * Materialize a material's texture leaf without structural notifications — the
     * runtime binding path (mirrors {@link ValueTargetAnchors#getOrCreateQuiet}): a
     * replay's animation cluster drives materials by name, so a freshly switched or
     * loaded form must have the leaf before playback reads it, and creating it must
     * not dirty the film. An override-less leaf doesn't persist ({@link #canPersist}).
     */
    public ValueLink getOrCreateQuiet(String material)
    {
        ValueLink link = this.getTexture(material);

        if (link == null)
        {
            link = new ValueLink(material, null);
            this.add(link);
        }

        return link;
    }

    /**
     * The material's current texture ({@code null} = no override, use the
     * material's own default). Prefers the evaluated runtime value while the
     * material's texture is animated.
     */
    public Link getLink(String material)
    {
        ValueLink link = this.getTexture(material);

        return link == null ? null : link.get();
    }

    public void setLink(String material, Link link)
    {
        ValueLink texture = this.getTexture(material);

        if (link == null && texture != null && !texture.hasTrack())
        {
            this.preNotify();
            this.remove(texture);
            this.postNotify();
        }
        else if (link != null || texture != null)
        {
            this.getOrCreate(material).set(link);
        }
    }

    @Override
    protected boolean canPersist(BaseValue value)
    {
        if (value instanceof ValueLink link)
        {
            return link.isAnimated() || link.getOriginalValue() != null;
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

        /* Materials are data-driven (named after the model's materials), so
         * children are recreated from scratch instead of filled in place */
        for (String key : map.keys())
        {
            ValueLink link = new ValueLink(key, null);

            link.fromData(map.get(key));
            this.add(link);
        }
    }
}
