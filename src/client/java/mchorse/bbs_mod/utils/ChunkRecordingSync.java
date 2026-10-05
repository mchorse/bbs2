package mchorse.bbs_mod.utils;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.WorldCamera;
import mchorse.bbs_mod.mixin.client.GameRendererInvoker;
import mchorse.bbs_mod.mixin.client.RenderChunkInfoAccessor;
import mchorse.bbs_mod.mixin.client.WorldRendererAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.play.server.SPacketChunkData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import java.util.concurrent.locks.LockSupport;

public class ChunkRecordingSync
{
    private static final long MAX_WAIT_NANOS = 30_000_000_000L;
    private static final long PARK_NANOS = 500_000L;

    public static boolean isSynchronizing()
    {
        VideoRecorder recorder = BBSModClient.getVideoRecorder();

        return recorder != null && recorder.isRecording() && BBSSettings.videoWaitChunks.get() && BBSRendering.canRender;
    }

    public static void forceLoadAroundPlayers(MinecraftServer server)
    {
        if (!BBSSettings.videoWaitChunks.get())
        {
            return;
        }

        int distance = server.getPlayerList().getViewDistance();

        for (EntityPlayerMP player : server.getPlayerList().getPlayers())
        {
            WorldServer world = player.getServerWorld();
            int centerX = MathHelper.floor(player.posX) >> 4;
            int centerZ = MathHelper.floor(player.posZ) >> 4;

            for (int x = centerX - distance; x <= centerX + distance; x++)
            {
                for (int z = centerZ - distance; z <= centerZ + distance; z++)
                {
                    if (world.getChunkProvider().getLoadedChunk(x, z) == null)
                    {
                        Chunk chunk = world.getChunkProvider().provideChunk(x, z);

                        player.connection.sendPacket(new SPacketChunkData(chunk, 65535));
                    }
                }
            }

            world.getPlayerChunkMap().tick();
        }
    }

    public static void awaitServerChunks(VideoRecorder recorder)
    {
        if (!BBSSettings.videoWaitChunks.get() || Minecraft.getMinecraft().getIntegratedServer() == null)
        {
            return;
        }

        long deadline = System.nanoTime() + MAX_WAIT_NANOS;

        while (recorder.isRecording() && recorder.serverReadyTicks < recorder.serverTicks && System.nanoTime() < deadline)
        {
            LockSupport.parkNanos(PARK_NANOS);
        }
    }

    public static void forceBakeVisibleChunks(RenderGlobal renderer, WorldCamera camera)
    {
        Minecraft client = Minecraft.getMinecraft();

        if (!isSynchronizing() || client.world == null || client.getRenderViewEntity() == null)
        {
            return;
        }

        WorldRendererAccessor accessor = (WorldRendererAccessor) renderer;
        ChunkRenderDispatcher dispatcher = accessor.bbs$getChunkDispatcher();
        GameRendererInvoker frames = (GameRendererInvoker) client.entityRenderer;
        Entity view = client.getRenderViewEntity();
        float transition = client.getRenderPartialTicks();
        Frustum frustum = new Frustum();
        long deadline = System.nanoTime() + MAX_WAIT_NANOS;

        frustum.setPosition(view.lastTickPosX + (view.posX - view.lastTickPosX) * transition, view.lastTickPosY + (view.posY - view.lastTickPosY) * transition, view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * transition);
        renderer.setDisplayListEntitiesDirty();

        for (int pass = 0; pass < 64 && System.nanoTime() < deadline; pass++)
        {
            int frame = frames.bbs$getFrameCount();

            frames.bbs$setFrameCount(frame + 1);
            renderer.setupTerrain(view, transition, frustum, frame, true);

            for (Object info : accessor.bbs$getVisibleChunks())
            {
                RenderChunk chunk = ((RenderChunkInfoAccessor) info).bbs$getChunk();

                if (chunk.needsUpdate())
                {
                    dispatcher.updateChunkNow(chunk);
                    chunk.clearNeedsUpdate();
                }
            }

            renderer.updateChunks(Math.min(deadline, System.nanoTime() + 250_000_000L));
            dispatcher.runChunkUploads(Math.min(deadline, System.nanoTime() + 250_000_000L));

            if (renderer.hasNoChunkUpdates())
            {
                break;
            }
        }
    }
}
