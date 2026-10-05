package mchorse.bbs_mod.forms.renderers.mob;

import net.minecraft.client.model.ModelRenderer;

import java.util.Map;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Vector3f;

public interface IBBSModelPart
{
    public static IBBSModelPart of(ModelRenderer part)
    {
        return (IBBSModelPart) (Object) part;
    }

    public Transform bbs$getInitialTransform();

    public Vector3f bbs$getScale();

    public String bbs$getName();

    public void bbs$setName(String name);

    public ModelRenderer bbs$getParent();

    public void bbs$setParent(ModelRenderer parent);

    public Map<String, ModelRenderer> bbs$children();
}
