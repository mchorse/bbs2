package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.forms.renderers.mob.IBBSModelPart;
import mchorse.bbs_mod.forms.renderers.mob.MobRenderContext;
import mchorse.bbs_mod.forms.renderers.mob.MobRigMatrices;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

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

    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;IIFFFF)V", at = @At("HEAD"), cancellable = true)
    private void bbs$captureMatrices(MatrixStack stack, VertexConsumer consumer, int light, int overlay, float red, float green, float blue, float alpha, CallbackInfo info)
    {
        if (MobRigMatrices.capture((ModelPart) (Object) this, stack))
        {
            info.cancel();
        }
    }

    @ModifyVariable(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;IIFFFF)V", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private int bbs$pickingLight(int light)
    {
        MobRenderContext context = MobRenderContext.current();

        return context == null || !context.isPicking() ? light : context.partLight((ModelPart) (Object) this);
    }

    @ModifyArgs(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;IIFFFF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/ModelPart;renderCuboids(Lnet/minecraft/client/util/math/MatrixStack$Entry;Lnet/minecraft/client/render/VertexConsumer;IIFFFF)V"))
    private void bbs$poseColor(Args args)
    {
        MobRenderContext context = MobRenderContext.current();
        PoseTransform transform = context == null ? null : context.getTransform((ModelPart) (Object) this);

        if (transform != null)
        {
            args.set(4, (float) args.get(4) * transform.color.r);
            args.set(5, (float) args.get(5) * transform.color.g);
            args.set(6, (float) args.get(6) * transform.color.b);
            args.set(7, (float) args.get(7) * transform.color.a);

            if (!context.isPicking() && transform.lighting != 0F)
            {
                int light = args.get(2);
                int blockLight = (int) MathHelper.lerp(MathHelper.clamp(transform.lighting, 0F, 1F), light & 65535, LightmapTextureManager.MAX_BLOCK_LIGHT_COORDINATE);

                args.set(2, blockLight | (light & -65536));
            }
        }
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void bbs$nameChildren(List<ModelPart.Cuboid> cuboids, Map<String, ModelPart> children, CallbackInfo info)
    {
        for (Map.Entry<String, ModelPart> entry : children.entrySet())
        {
            IBBSModelPart child = (IBBSModelPart) (Object) entry.getValue();

            child.bbs$setName(entry.getKey());
            child.bbs$setParent((ModelPart) (Object) this);
        }
    }
}
