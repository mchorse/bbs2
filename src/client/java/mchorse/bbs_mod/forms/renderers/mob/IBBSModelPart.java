package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.model.ModelRenderer;
import org.joml.Vector3f;

import java.util.Map;

/**
 * Implemented by {@link ModelRenderer} through the BBS coremod.
 */
public interface IBBSModelPart
{
    public static IBBSModelPart of(ModelRenderer part)
    {
        return (IBBSModelPart) part;
    }

    public ModelPartData bbs$getPart();

    public default Transform bbs$getInitialTransform()
    {
        return this.bbs$getPart().getInitialTransform();
    }

    public default Vector3f bbs$getScale()
    {
        return this.bbs$getPart().getScale();
    }

    public default String bbs$getName()
    {
        return this.bbs$getPart().getName();
    }

    public default void bbs$setName(String name)
    {
        this.bbs$getPart().setName(name);
    }

    public default ModelRenderer bbs$getParent()
    {
        return this.bbs$getPart().getParent();
    }

    public default void bbs$setParent(ModelRenderer parent)
    {
        this.bbs$getPart().setParent(parent);
    }

    public default Map<String, ModelRenderer> bbs$children()
    {
        return this.bbs$getPart().getChildren();
    }
}
