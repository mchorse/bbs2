package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.forms.renderers.mob.IBBSModelPart;
import mchorse.bbs_mod.forms.renderers.mob.MobRenderContext;
import mchorse.bbs_mod.forms.renderers.mob.MobRigMatrices;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import mchorse.bbs_mod.utils.colors.Color;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import java.util.Map;

@Mixin(value = ModelPart.class, priority = 2000)
public abstract class ModelPartMixin implements IBBSModelPart
{
    @Shadow @Final private Map<String, ModelPart> children;

    @Unique
    private String bbs$name;

    @Unique
    private ModelPart bbs$parent;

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
    public ModelPart bbs$getParent()
    {
        return this.bbs$parent;
    }

    @Override
    public void bbs$setParent(ModelPart parent)
    {
        this.bbs$parent = parent;
    }

    @Override
    public Map<String, ModelPart> bbs$children()
    {
        return this.children;
    }

    @WrapMethod(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V")
    private void bbs$renderPart(PoseStack stack, VertexConsumer consumer, int light, int overlay, int color, Operation<Void> original)
    {
        ModelPart part = (ModelPart) (Object) this;

        if (MobRigMatrices.capture(part, stack))
        {
            return;
        }

        MobRenderContext context = MobRenderContext.current();
        ModelPart previous = context == null ? null : context.selectPart(part);

        try
        {
            original.call(stack, consumer, light, overlay, color);
        }
        finally
        {
            if (context != null)
            {
                context.selectPart(previous);
            }
        }
    }

    @ModifyArgs(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/geom/ModelPart;compile(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void bbs$poseColor(Args args)
    {
        MobRenderContext context = MobRenderContext.current();
        PoseTransform transform = context == null ? null : context.getTransform((ModelPart) (Object) this);

        if (transform != null)
        {
            Color color = new Color().set((int) args.get(4));

            color.mul(transform.color);
            args.set(4, color.getARGBColor());

            if (!context.isPicking() && transform.lighting != 0F)
            {
                int light = args.get(2);
                int blockLight = Mth.lerpInt(Mth.clamp(transform.lighting, 0F, 1F), light & 65535, LightCoordsUtil.pack(15, 0));

                args.set(2, blockLight | (light & -65536));
            }
        }
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void bbs$nameChildren(List<ModelPart.Cube> cuboids, Map<String, ModelPart> children, CallbackInfo info)
    {
        for (Map.Entry<String, ModelPart> entry : children.entrySet())
        {
            IBBSModelPart child = (IBBSModelPart) (Object) entry.getValue();

            child.bbs$setName(entry.getKey());
            child.bbs$setParent((ModelPart) (Object) this);
        }
    }
}
