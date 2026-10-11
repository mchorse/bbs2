package mchorse.bbs_mod.client.hooks;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.utils.ChunkRecordingSync;
import mchorse.bbs_mod.utils.VanillaAccess;
import mchorse.bbs_mod.utils.VideoRecorder;
import net.minecraft.client.Minecraft;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.Timer;

/**
 * Called from bytecode that {@link mchorse.bbs_mod.core.ClientPatches} inserts. Names
 * and signatures must match the descriptors there.
 */
public final class RecordingHooks
{
    private static int heldFrames;
    private static long lastFrameTime;
    private static boolean recording;

    /**
     * @return whether the vanilla timer update must be skipped
     */
    public static boolean updateTimer(Timer timer)
    {
        VideoRecorder recorder = BBSModClient.getVideoRecorder();

        if (recorder == null || !recorder.isRecording())
        {
            heldFrames = 0;
            lastFrameTime = 0L;
            recording = false;

            return false;
        }

        if (!recording)
        {
            recording = true;
            timer.renderPartialTicks = 0F;
        }

        long time = Minecraft.getSystemTime();

        VanillaAccess.setLastSyncSysClock(timer, time);
        timer.elapsedTicks = 0;
        timer.elapsedPartialTicks = 0F;
        BBSRendering.canRender = false;

        if (heldFrames == 0)
        {
            if (BBSSettings.videoLimitFrameRate.get() && time - lastFrameTime < 1000D / BBSRendering.getVideoFrameRate())
            {
                return true;
            }

            lastFrameTime = time;
            timer.elapsedPartialTicks = 20F / BBSRendering.getVideoFrameRate();
            timer.renderPartialTicks += timer.elapsedPartialTicks;
            timer.elapsedTicks = (int) timer.renderPartialTicks;
            timer.renderPartialTicks -= timer.elapsedTicks;
            recorder.serverTicks += timer.elapsedTicks;

            if (timer.elapsedTicks > 0)
            {
                ChunkRecordingSync.awaitServerChunks(recorder);
            }

            BBSRendering.canRender = true;
        }

        heldFrames++;

        if (heldFrames >= Math.max(1, BBSSettings.videoHeldFrames.get()))
        {
            heldFrames = 0;
        }

        return true;
    }

    public static void tickServer(IntegratedServer server)
    {
        IServerTicker ticker = (IServerTicker) server;
        VideoRecorder recorder = BBSModClient.getVideoRecorder();

        if (recorder == null || !recorder.isRecording())
        {
            ticker.bbs$tickServer();

            return;
        }

        boolean ticked = false;

        while (recorder.isRecording() && recorder.lastServerTicks < recorder.serverTicks)
        {
            ticker.bbs$tickServer();
            recorder.lastServerTicks++;
            ticked = true;
        }

        if (ticked)
        {
            ChunkRecordingSync.forceLoadAroundPlayers(server);
            recorder.serverReadyTicks = recorder.lastServerTicks;
        }
    }

    private RecordingHooks()
    {}
}
