package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.utils.VideoRecorder;

public class ClientFrameClock
{
    private static long previousTime;
    private static float frameTicks;

    public static void update()
    {
        long time = System.nanoTime();
        VideoRecorder recorder = BBSModClient.getVideoRecorder();

        frameTicks = recorder != null && recorder.isRecording() ? 20F / BBSRendering.getVideoFrameRate() : previousTime == 0L ? 0F : (float) Math.min(1D, (time - previousTime) / 50_000_000D);
        previousTime = time;
    }

    public static float getFrameTicks()
    {
        return frameTicks;
    }
}
