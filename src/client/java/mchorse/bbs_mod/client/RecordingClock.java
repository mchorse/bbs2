package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.utils.VideoRecorder;
import net.minecraft.client.Minecraft;

public class RecordingClock
{
    private static boolean recording;
    private static long anchor;

    public static long getTime()
    {
        long time = Minecraft.getSystemTime();
        VideoRecorder recorder = BBSModClient.getVideoRecorder();

        if (recorder == null || !recorder.isRecording())
        {
            recording = false;

            return time;
        }

        if (!recording)
        {
            recording = true;
            anchor = time;
        }

        return anchor + (long) ((recorder.serverTicks + Minecraft.getMinecraft().getRenderPartialTicks()) * 50D);
    }
}
