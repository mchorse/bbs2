package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.forms.renderers.mob.IBBSModelPart;
import mchorse.bbs_mod.forms.renderers.mob.MobModelParts;
import mchorse.bbs_mod.forms.renderers.mob.MobRenderContext;
import mchorse.bbs_mod.forms.renderers.mob.MobRigMatrices;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.model.ModelRenderer;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Mixin(value = ModelRenderer.class, priority = 2000)
public abstract class ModelPartMixin implements IBBSModelPart
{
    @Shadow public List<ModelRenderer> childModels;
    @Unique private String bbs$name;
    @Unique private ModelRenderer bbs$parent;
    @Unique private Transform bbs$initial;
    @Unique private final Vector3f bbs$scale = new Vector3f(1F);

    @Override
    public Transform bbs$getInitialTransform()
    {
        if (this.bbs$initial == null)
        {
            ModelRenderer part = (ModelRenderer) (Object) this;

            this.bbs$initial = new Transform();
            this.bbs$initial.translate.set(part.rotationPointX, part.rotationPointY, part.rotationPointZ);
            this.bbs$initial.rotate.set(part.rotateAngleX, part.rotateAngleY, part.rotateAngleZ);
        }

        return this.bbs$initial;
    }

    @Override
    public Vector3f bbs$getScale()
    {
        return this.bbs$scale;
    }

    @Override
    public String bbs$getName()
    {
        return this.bbs$name;
    }

    @Override
    public void bbs$setName(String name)
    {
        this.bbs$name = name;
    }

    @Override
    public ModelRenderer bbs$getParent()
    {
        return this.bbs$parent;
    }

    @Override
    public void bbs$setParent(ModelRenderer parent)
    {
        this.bbs$parent = parent;
    }

    @Override
    public Map<String, ModelRenderer> bbs$children()
    {
        Map<String, ModelRenderer> children = new LinkedHashMap<>();

        if (this.childModels != null)
        {
            for (int i = 0; i < this.childModels.size(); i++)
            {
                ModelRenderer child = this.childModels.get(i);
                String name = IBBSModelPart.of(child).bbs$getName();

                children.put(name == null ? String.valueOf(i) : name, child);
            }
        }

        return children;
    }

    @Inject(method = "addChild", at = @At("RETURN"))
    private void bbs$parentChild(ModelRenderer child, CallbackInfo info)
    {
        IBBSModelPart.of(child).bbs$setParent((ModelRenderer) (Object) this);
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void bbs$renderPart(float scale, CallbackInfo info)
    {
        ModelRenderer part = (ModelRenderer) (Object) this;

        if (MobRigMatrices.capture(part))
        {
            info.cancel();
        }
        else if (MobRenderContext.current() != null)
        {
            MobModelParts.render(part, scale, false);
            info.cancel();
        }
    }

    @Inject(method = "renderWithRotation", at = @At("HEAD"), cancellable = true)
    private void bbs$renderRotatedPart(float scale, CallbackInfo info)
    {
        ModelRenderer part = (ModelRenderer) (Object) this;

        if (MobRigMatrices.capture(part))
        {
            info.cancel();
        }
        else if (MobRenderContext.current() != null)
        {
            MobModelParts.render(part, scale, true);
            info.cancel();
        }
    }
}
