package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSFirstPersonRendering;
import mchorse.bbs_mod.client.BBSWorldRendering;
import mchorse.bbs_mod.client.BBSWorldEnvironment;
import mchorse.bbs_mod.utils.ChunkRecordingSync;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
public class LevelExtractorMixin
{
    @Shadow @Final private LevelRenderer levelRenderer;
    @Shadow @Final private LevelRenderState levelRenderState;
    @Shadow private SectionUpdateTracker sectionUpdateTracker;

    @Inject(method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractVisibleEntities(Lnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/culling/Frustum;Lnet/minecraft/client/DeltaTracker;Lnet/minecraft/client/renderer/state/level/LevelRenderState;)V"))
    private void bbs$prepareWorld(CallbackInfo info)
    {
        BBSWorldEnvironment.extract(this.levelRenderState);
        ChunkRecordingSync.forceBakeVisibleChunks(this.levelRenderer, this.sectionUpdateTracker, this.levelRenderState);
    }

    @WrapMethod(method = "extract")
    private void bbs$extract(DeltaTracker delta, Camera camera, float transition, Operation<Void> original)
    {
        boolean previous = BBSWorldRendering.isExtracting();

        BBSWorldRendering.setExtracting(true);

        try
        {
            ChunkRecordingSync.prepareExtraction();
            original.call(delta, camera, transition);
            BBSFirstPersonRendering.extract();
            BBSRendering.onWorldExtractEnd();
        }
        finally
        {
            BBSWorldRendering.setExtracting(previous);
        }
    }
}
