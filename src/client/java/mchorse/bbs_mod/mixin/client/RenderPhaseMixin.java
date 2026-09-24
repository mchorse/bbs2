package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.utils.VideoRecorder;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Recording advances the world by fixed ticks per frame, so wall-clock glint animation drifts.
 * Anchor the recording clock to wall time when the glint first renders during recording.
 */
@Mixin(RenderPhase.class)
public abstract class RenderPhaseMixin
{
    @Unique
    private static boolean recordingGlint;

    @Unique
    private static long recordingGlintAnchor;

    @ModifyExpressionValue(method = "setupGlintTexturing", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Util;getMeasuringTimeMs()J"))
    private static long onSetupGlintTexturing(long timeMs)
    {
        VideoRecorder videoRecorder = BBSModClient.getVideoRecorder();

        if (!videoRecorder.isRecording())
        {
            recordingGlint = false;

            return timeMs;
        }

        if (!recordingGlint)
        {
            recordingGlint = true;
            recordingGlintAnchor = timeMs;
        }

        double ticks = videoRecorder.serverTicks + MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(false);

        return recordingGlintAnchor + (long) (ticks * 50D);
    }
}
