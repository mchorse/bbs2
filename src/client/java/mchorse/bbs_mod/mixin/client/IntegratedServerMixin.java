package mchorse.bbs_mod.mixin.client;

import com.mojang.authlib.GameProfileRepository;
import com.mojang.authlib.minecraft.MinecraftSessionService;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.utils.ChunkRecordingSync;
import mchorse.bbs_mod.utils.VideoRecorder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.server.management.PlayerProfileCache;
import net.minecraft.util.datafix.DataFixer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import java.io.File;
import java.net.Proxy;

@Mixin(IntegratedServer.class)
public abstract class IntegratedServerMixin extends MinecraftServer
{
    protected IntegratedServerMixin(File directory, Proxy proxy, DataFixer fixer, YggdrasilAuthenticationService authentication, MinecraftSessionService session, GameProfileRepository profiles, PlayerProfileCache cache)
    {
        super(directory, proxy, fixer, authentication, session, profiles, cache);
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;tick()V"))
    private void bbs$tickRecording(MinecraftServer server)
    {
        VideoRecorder recorder = BBSModClient.getVideoRecorder();

        if (recorder != null && recorder.isRecording())
        {
            boolean ticked = false;

            while (recorder.isRecording() && recorder.lastServerTicks < recorder.serverTicks)
            {
                super.tick();
                recorder.lastServerTicks++;
                ticked = true;
            }

            if (ticked)
            {
                ChunkRecordingSync.forceLoadAroundPlayers(this);
                recorder.serverReadyTicks = recorder.lastServerTicks;
            }
        }
        else
        {
            super.tick();
        }
    }
}
