package mchorse.bbs_mod.utils;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.mixin.client.ChunkRenderingDataPreparerAccessor;
import mchorse.bbs_mod.mixin.client.ClientWorldAccessor;
import mchorse.bbs_mod.mixin.client.WorldRendererAccessor;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.lighting.LevelLightEngine;
import java.util.Deque;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

public class ChunkRecordingSync
{
    private static final int MAX_PASSES = 64;
    private static final long MAX_BAKE_WAIT_NANOS = 30_000_000_000L;
    private static final long MAX_SERVER_WAIT_NANOS = 30_000_000_000L;
    private static final long PARK_NANOS = 500_000L;

    public static boolean isSynchronizing()
    {
        return BBSModClient.getVideoRecorder().isRecording() && BBSSettings.videoWaitChunks.get() && BBSRendering.canRender;
    }

    public static void forceLoadAroundPlayers(MinecraftServer server)
    {
        if (!BBSSettings.videoWaitChunks.get())
        {
            return;
        }

        int viewDistance = server.getPlayerList().getViewDistance();

        for (ServerPlayer player : server.getPlayerList().getPlayers())
        {
            ServerLevel world = player.level();
            ChunkPos center = player.chunkPosition();

            for (int x = -viewDistance; x <= viewDistance; x++)
            {
                for (int z = -viewDistance; z <= viewDistance; z++)
                {
                    int chunkX = center.x() + x;
                    int chunkZ = center.z() + z;
                    if (world.getChunk(chunkX, chunkZ, ChunkStatus.FULL, false) != null)
                    {
                        continue;
                    }

                    LevelChunk chunk = world.getChunk(chunkX, chunkZ);

                    player.connection.send(new ClientboundLevelChunkWithLightPacket(chunk, world.getLightEngine(), null, null));
                }
            }
        }
    }

    public static void awaitServerChunks(VideoRecorder recorder)
    {
        if (!BBSSettings.videoWaitChunks.get())
        {
            return;
        }

        long deadline = System.nanoTime() + MAX_SERVER_WAIT_NANOS;

        while (recorder.serverReadyTicks < recorder.serverTicks && System.nanoTime() < deadline)
        {
            LockSupport.parkNanos(PARK_NANOS);
        }
    }

    public static void forceBakeVisibleChunks(LevelRenderer renderer, Camera camera)
    {
        Minecraft client = Minecraft.getInstance();

        if (!isSynchronizing() || client.level == null || client.player == null)
        {
            return;
        }

        WorldRendererAccessor worldRenderer = (WorldRendererAccessor) renderer;
        ChunkRenderingDataPreparerAccessor preparer = (ChunkRenderingDataPreparerAccessor) worldRenderer.bbs$getChunkDataPreparer();
        SectionRenderDispatcher builder = renderer.getSectionRenderDispatcher();
        Frustum frustum = worldRenderer.bbs$getFrustum();

        if (frustum == null)
        {
            return;
        }

        long deadline = System.nanoTime() + MAX_BAKE_WAIT_NANOS;
        boolean forcedFrustum = worldRenderer.bbs$getCapturedFrustum() != null;
        boolean spectator = client.player.isSpectator();

        for (int pass = 0; pass < MAX_PASSES && System.nanoTime() < deadline; pass++)
        {
            int applied = drainQueuedChunkUpdates(client.level);
            Future<?> update = preparer.bbs$getFullUpdateFuture();
            boolean joined = joinFullGraphUpdate(update);
            int visibleBefore = worldRenderer.bbs$getVisibleChunks().size();

            worldRenderer.bbs$setupTerrain(camera, frustum, forcedFrustum, spectator);

            int built = buildDirtyVisibleChunks(worldRenderer, builder, client.level);

            builder.uploadAllPendingUploads();

            boolean graphChanged = joined
                || preparer.bbs$getFullUpdateFuture() != update
                || worldRenderer.bbs$getVisibleChunks().size() != visibleBefore;

            if (applied == 0 && built == 0 && !graphChanged)
            {
                break;
            }
        }
    }

    private static int drainQueuedChunkUpdates(ClientLevel world)
    {
        Deque<Runnable> updates = ((ClientWorldAccessor) world).bbs$getChunkUpdaters();
        int applied = 0;
        Runnable update;

        while ((update = updates.poll()) != null)
        {
            update.run();

            applied += 1;
        }

        return applied;
    }

    private static boolean joinFullGraphUpdate(Future<?> update)
    {
        if (update == null || update.isDone())
        {
            return false;
        }

        try
        {
            update.get(MAX_BAKE_WAIT_NANOS, TimeUnit.NANOSECONDS);
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }

        return true;
    }

    private static int buildDirtyVisibleChunks(WorldRendererAccessor worldRenderer, SectionRenderDispatcher builder, ClientLevel world)
    {
        LevelLightEngine lightingProvider = world.getLightEngine();
        RenderRegionCache regionBuilder = new RenderRegionCache();
        int built = 0;

        for (SectionRenderDispatcher.RenderSection chunk : worldRenderer.bbs$getVisibleChunks())
        {
            if (!chunk.isDirty() || !chunk.hasAllNeighbors())
            {
                continue;
            }

            if (!lightingProvider.lightOnInSection(SectionPos.of(chunk.getOrigin())))
            {
                continue;
            }

            builder.rebuildSectionSync(chunk, regionBuilder);
            chunk.setNotDirty();

            built += 1;
        }

        return built;
    }
}
