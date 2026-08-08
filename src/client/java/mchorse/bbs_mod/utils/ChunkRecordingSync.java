package mchorse.bbs_mod.utils;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.mixin.client.ChunkRenderingDataPreparerAccessor;
import mchorse.bbs_mod.mixin.client.ClientWorldAccessor;
import mchorse.bbs_mod.mixin.client.WorldRendererAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.client.render.chunk.ChunkRendererRegionBuilder;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.LightingProvider;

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

        int viewDistance = server.getPlayerManager().getViewDistance();

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList())
        {
            ServerWorld world = player.getServerWorld();
            ChunkPos center = player.getChunkPos();

            for (int x = -viewDistance; x <= viewDistance; x++)
            {
                for (int z = -viewDistance; z <= viewDistance; z++)
                {
                    int chunkX = center.x + x;
                    int chunkZ = center.z + z;
                    if (world.getChunk(chunkX, chunkZ, ChunkStatus.FULL, false) != null)
                    {
                        continue;
                    }

                    WorldChunk chunk = world.getChunk(chunkX, chunkZ);

                    player.networkHandler.sendPacket(new ChunkDataS2CPacket(chunk, world.getLightingProvider(), null, null));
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

    public static void forceBakeVisibleChunks(WorldRenderer renderer, Camera camera)
    {
        MinecraftClient client = MinecraftClient.getInstance();

        if (!isSynchronizing() || client.world == null || client.player == null)
        {
            return;
        }

        WorldRendererAccessor worldRenderer = (WorldRendererAccessor) renderer;
        ChunkRenderingDataPreparerAccessor preparer = (ChunkRenderingDataPreparerAccessor) worldRenderer.bbs$getChunkDataPreparer();
        ChunkBuilder builder = renderer.getChunkBuilder();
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
            int applied = drainQueuedChunkUpdates(client.world);
            Future<?> update = preparer.bbs$getFullUpdateFuture();
            boolean joined = joinFullGraphUpdate(update);
            int visibleBefore = worldRenderer.bbs$getVisibleChunks().size();

            worldRenderer.bbs$setupTerrain(camera, frustum, forcedFrustum, spectator);

            int built = buildDirtyVisibleChunks(worldRenderer, builder, client.world);

            builder.upload();

            boolean graphChanged = joined
                || preparer.bbs$getFullUpdateFuture() != update
                || worldRenderer.bbs$getVisibleChunks().size() != visibleBefore;

            if (applied == 0 && built == 0 && !graphChanged)
            {
                break;
            }
        }
    }

    private static int drainQueuedChunkUpdates(ClientWorld world)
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

    private static int buildDirtyVisibleChunks(WorldRendererAccessor worldRenderer, ChunkBuilder builder, ClientWorld world)
    {
        LightingProvider lightingProvider = world.getLightingProvider();
        ChunkRendererRegionBuilder regionBuilder = new ChunkRendererRegionBuilder();
        int built = 0;

        for (ChunkBuilder.BuiltChunk chunk : worldRenderer.bbs$getVisibleChunks())
        {
            if (!chunk.needsRebuild() || !chunk.shouldBuild())
            {
                continue;
            }

            if (!lightingProvider.isLightingEnabled(ChunkSectionPos.from(chunk.getOrigin())))
            {
                continue;
            }

            builder.rebuild(chunk, regionBuilder);
            chunk.cancelRebuild();

            built += 1;
        }

        return built;
    }
}
