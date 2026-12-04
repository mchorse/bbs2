package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.utils.ChunkRecordingSync;
import mchorse.bbs_mod.utils.VideoRecorder;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.BooleanSupplier;

@Mixin(IntegratedServer.class)
public class IntegratedServerMixin
{
    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;tickServer(Ljava/util/function/BooleanSupplier;)V"))
    private void onTick(IntegratedServer server, BooleanSupplier supplier, Operation<Void> original)
    {
        if (BBSRendering.isHoldingExportFrame())
        {
            return;
        }

        VideoRecorder videoRecorder = BBSModClient.getVideoRecorder();

        if (videoRecorder.isRecording())
        {
            boolean ticked = false;

            while (videoRecorder.lastServerTicks < videoRecorder.serverTicks)
            {
                original.call(server, supplier);

                videoRecorder.lastServerTicks += 1;
                ticked = true;
            }

            /* Once the world has advanced (and the player may have moved into new chunks),
             * make the server wait until the surrounding terrain is fully loaded, then signal
             * the render thread (which blocks on this) that the frame's terrain is ready. */
            if (ticked)
            {
                ChunkRecordingSync.forceLoadAroundPlayers(server);

                videoRecorder.serverReadyTicks = videoRecorder.lastServerTicks;
            }
        }
        else
        {
            original.call(server, supplier);
        }
    }
}
