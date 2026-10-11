package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.model.ModelRenderer;
import org.joml.Vector3f;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * BBS data attached to every {@link ModelRenderer} by the coremod.
 */
public class ModelPartData
{
    private final ModelRenderer part;
    private final Vector3f scale = new Vector3f(1F);
    private String name;
    private ModelRenderer parent;
    private Transform initial;

    public ModelPartData(ModelRenderer part)
    {
        this.part = part;
    }

    public Transform getInitialTransform()
    {
        if (this.initial == null)
        {
            this.initial = new Transform();
            this.initial.translate.set(this.part.rotationPointX, this.part.rotationPointY, this.part.rotationPointZ);
            this.initial.rotate.set(this.part.rotateAngleX, this.part.rotateAngleY, this.part.rotateAngleZ);
        }

        return this.initial;
    }

    public Vector3f getScale()
    {
        return this.scale;
    }

    public String getName()
    {
        return this.name;
    }

    public void setName(String name)
    {
        this.name = name;
    }

    public ModelRenderer getParent()
    {
        return this.parent;
    }

    public void setParent(ModelRenderer parent)
    {
        this.parent = parent;
    }

    public Map<String, ModelRenderer> getChildren()
    {
        Map<String, ModelRenderer> children = new LinkedHashMap<>();
        List<ModelRenderer> childModels = this.part.childModels;

        if (childModels != null)
        {
            for (int i = 0; i < childModels.size(); i++)
            {
                ModelRenderer child = childModels.get(i);
                String name = IBBSModelPart.of(child).bbs$getName();

                children.put(name == null ? String.valueOf(i) : name, child);
            }
        }

        return children;
    }
}
