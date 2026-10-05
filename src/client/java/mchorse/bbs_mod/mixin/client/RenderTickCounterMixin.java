package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.utils.ChunkRecordingSync;
import mchorse.bbs_mod.utils.VideoRecorder;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Timer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Timer.class)
public class RenderTickCounterMixin
{
    @Shadow public int elapsedTicks;
    @Shadow public float renderPartialTicks;
    @Shadow public float elapsedPartialTicks;
    @Shadow private long lastSyncSysClock;

    @Unique private int bbs$heldFrames;
    @Unique private long bbs$lastFrameTime;
    @Unique private boolean bbs$recording;

    @Inject(method = "updateTimer", at = @At("HEAD"), cancellable = true)
    private void bbs$recordingTimer(CallbackInfo info)
    {
        VideoRecorder recorder = BBSModClient.getVideoRecorder();

        if (recorder == null || !recorder.isRecording())
        {
            this.bbs$heldFrames = 0;
            this.bbs$lastFrameTime = 0L;
            this.bbs$recording = false;

            return;
        }

        if (!this.bbs$recording)
        {
            this.bbs$recording = true;
            this.renderPartialTicks = 0F;
        }

        long time = Minecraft.getSystemTime();

        this.lastSyncSysClock = time;
        this.elapsedTicks = 0;
        this.elapsedPartialTicks = 0F;
        BBSRendering.canRender = false;
        info.cancel();

        if (this.bbs$heldFrames == 0)
        {
            if (BBSSettings.videoLimitFrameRate.get() && time - this.bbs$lastFrameTime < 1000D / BBSRendering.getVideoFrameRate())
            {
                return;
            }

            this.bbs$lastFrameTime = time;
            this.elapsedPartialTicks = 20F / BBSRendering.getVideoFrameRate();
            this.renderPartialTicks += this.elapsedPartialTicks;
            this.elapsedTicks = (int) this.renderPartialTicks;
            this.renderPartialTicks -= this.elapsedTicks;
            recorder.serverTicks += this.elapsedTicks;

            if (this.elapsedTicks > 0)
            {
                ChunkRecordingSync.awaitServerChunks(recorder);
            }

            BBSRendering.canRender = true;
        }

        this.bbs$heldFrames++;

        if (this.bbs$heldFrames >= Math.max(1, BBSSettings.videoHeldFrames.get()))
        {
            this.bbs$heldFrames = 0;
        }
    }
}
