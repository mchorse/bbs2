package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.utils.RenderSectionBuildState;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SectionRenderDispatcher.RenderSection.class)
public class RenderSectionMixin implements RenderSectionBuildState
{
    @Unique
    private SectionRenderDispatcher.RenderSection.SectionTask bbs$compileTask;
    @Unique
    private boolean bbs$asynchronous;

    @Inject(method = "compileAsync", at = @At("HEAD"))
    private void bbs$beginAsync(CallbackInfo info)
    {
        this.bbs$asynchronous = true;
    }

    @Inject(method = "compileSync", at = @At("HEAD"))
    private void bbs$beginSync(CallbackInfo info)
    {
        this.bbs$asynchronous = false;
    }

    @Inject(method = "createCompileTask", at = @At("RETURN"))
    private void bbs$captureTask(CallbackInfoReturnable<SectionRenderDispatcher.RenderSection.SectionTask> info)
    {
        this.bbs$compileTask = info.getReturnValue();
    }

    @Override
    public boolean bbs$isCompiling()
    {
        return this.bbs$asynchronous && this.bbs$compileTask != null && !((SectionTaskAccessor) this.bbs$compileTask).bbs$isCompleted().get();
    }
}
