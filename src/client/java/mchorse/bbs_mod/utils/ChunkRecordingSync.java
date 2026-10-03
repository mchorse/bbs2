package mchorse.bbs_mod.utils;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.mixin.client.ChunkRenderingDataPreparerAccessor;
import mchorse.bbs_mod.mixin.client.ClientWorldAccessor;
import net.minecraft.client.Minecraft;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.SectionUpdateRenderState;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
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

    public static void prepareExtraction()
    {
        Minecraft client = Minecraft.getInstance();

        if (isSynchronizing() && client.level != null)
        {
            drainQueuedChunkUpdates(client.level);
        }
    }

    public static void forceBakeVisibleChunks(LevelRenderer renderer, SectionUpdateTracker tracker, LevelRenderState state)
    {
        Minecraft client = Minecraft.getInstance();

        if (!isSynchronizing() || FabricLoader.getInstance().isModLoaded("sodium") || client.level == null || client.player == null || tracker == null || renderer.viewArea() == null)
        {
            return;
        }

        SectionRenderDispatcher builder = renderer.sectionRenderDispatcher();
        CameraRenderState camera = state.cameraRenderState;
        SectionOcclusionGraph graph = renderer.sectionOcclusionGraph();
        ChunkRenderingDataPreparerAccessor preparer = (ChunkRenderingDataPreparerAccessor) graph;
        long deadline = System.nanoTime() + MAX_BAKE_WAIT_NANOS;

        renderer.viewArea().repositionCamera(SectionPos.of(camera.pos));
        builder.setCameraPosition(camera.pos);

        for (SectionUpdateRenderState update : state.sectionUpdateRenderStates)
        {
            SectionRenderDispatcher.RenderSection section = renderer.viewArea().getRenderSectionAt(SectionPos.of(update.sectionNode()).origin());

            if (section != null)
            {
                section.compileSync(update.region());
            }
        }

        state.sectionUpdateRenderStates.clear();
        upload(builder);

        for (int pass = 0; pass < MAX_PASSES && System.nanoTime() < deadline; pass++)
        {
            graph.update(camera, client.options.fov().get(), state.chunkLoadingRenderState);
            boolean joined = joinFullGraphUpdate(preparer.bbs$getFullUpdateFuture(), deadline);

            renderer.clearVisibleSections();
            graph.addSectionsInFrustum(camera.cullFrustum, renderer.visibleSections(), renderer.nearbyVisibleSections());

            int built = buildDirtyVisibleChunks(renderer, tracker, client.level);

            upload(builder);

            if (built == 0 && !joined)
            {
                break;
            }
        }
    }

    private static void upload(SectionRenderDispatcher builder)
    {
        builder.lock();

        try
        {
            builder.uploadTerrainBuffersToGpu();
        }
        finally
        {
            builder.unlock();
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

    private static boolean joinFullGraphUpdate(Future<?> update, long deadline)
    {
        if (update == null || update.isDone())
        {
            return false;
        }

        try
        {
            update.get(Math.max(1L, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }

        return true;
    }

    private static int buildDirtyVisibleChunks(LevelRenderer renderer, SectionUpdateTracker tracker, ClientLevel world)
    {
        LevelLightEngine lightingProvider = world.getLightEngine();
        RenderRegionCache regionBuilder = new RenderRegionCache();
        int built = 0;

        for (SectionRenderDispatcher.RenderSection chunk : renderer.visibleSections())
        {
            long sectionNode = chunk.getSectionNode();
            SectionUpdateTracker.SectionDirtyState dirty = tracker.getDirtyState(sectionNode);
            boolean uncompiled = chunk.getSectionMesh() == CompiledSectionMesh.UNCOMPILED;
            boolean pending = ((RenderSectionBuildState) chunk).bbs$isCompiling();

            if (dirty == null || (!dirty.isDirty() && !uncompiled && !pending) || !tracker.hasAllNeighbors(world, sectionNode))
            {
                continue;
            }

            if (!lightingProvider.lightOnInColumn(SectionPos.getZeroNode(sectionNode)))
            {
                continue;
            }

            chunk.compileSync(regionBuilder.createRegion(world, sectionNode));
            dirty.setNotDirty();

            built += 1;
        }

        return built;
    }
}
