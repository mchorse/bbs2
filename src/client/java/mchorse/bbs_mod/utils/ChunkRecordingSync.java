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

/**
 * Forced chunk synchronization for video recording.
 *
 * <p>While recording a film the world advances in a deterministic lockstep (see
 * {@link mchorse.bbs_mod.mixin.client.RenderTickCounterMixin} and
 * {@link mchorse.bbs_mod.mixin.client.IntegratedServerMixin}), which is faster than the
 * asynchronous chunk pipeline can keep up with, so terrain visibly pops in as it streams and
 * bakes. This helper closes that gap end to end:</p>
 *
 * <ul>
 *     <li>{@link #forceLoadAroundPlayers(MinecraftServer)} runs on the integrated server thread
 *     and force-generates any missing chunks within view distance of each player, pushing each one
 *     to the player in the same tick so the server always has the terrain ready.</li>
 *     <li>{@link #awaitServerChunks} blocks the render thread until the server has finished
 *     simulating the frame's ticks, so the client never renders ahead of the server's streaming.</li>
 *     <li>{@link #forceBakeVisibleChunks} runs the client's chunk pipeline to a fixpoint within
 *     the frame: it drains the world's budgeted chunk-update queue, waits out the asynchronous
 *     occlusion graph rebuild, and re-runs terrain setup + synchronous section baking until the
 *     visible set stops growing, so the captured frame never shows half-streamed terrain.</li>
 * </ul>
 *
 * <p>The fixpoint loop is what makes the synchronous baking work: the occlusion graph only lets a
 * section's neighbors become visible after that section's mesh has been compiled, so the visible
 * set can grow by at most one ring of sections per terrain-setup pass. Baking alone (without
 * re-running terrain setup in a loop) leaves the outer rings undiscovered until later frames,
 * which is exactly the pop-in this is meant to remove.</p>
 */
public class ChunkRecordingSync
{
    /**
     * Hard ceiling on how many terrain setup + bake passes a single frame may run. Each pass can
     * grow the visible set by at least one ring of sections, so this comfortably covers the
     * largest view distances; the loop exits much earlier once it stops making progress.
     */
    private static final int MAX_PASSES = 64;

    /**
     * Hard ceiling on a single frame's bake fixpoint, so a section that can never finish (e.g. a
     * perpetual rebuild request) can't freeze the recording forever. Generous because the very
     * first recorded frame may have to bake the entire view distance in one go.
     */
    private static final long MAX_BAKE_WAIT_NANOS = 30_000_000_000L;

    /**
     * Hard ceiling on waiting for the server to catch up. Generating brand-new terrain can take a
     * while, so this is generous; it only exists so a stalled or paused server can't hang the
     * recording forever.
     */
    private static final long MAX_SERVER_WAIT_NANOS = 30_000_000_000L;

    private static final long PARK_NANOS = 500_000L;

    /**
     * Whether the recording chunk synchronization is active for the frame being rendered. Also
     * consulted by {@link mchorse.bbs_mod.mixin.client.WorldRendererMixin} to turn vanilla's
     * asynchronous section rebuild scheduling into immediate synchronous baking.
     */
    public static boolean isSynchronizing()
    {
        return BBSModClient.getVideoRecorder().isRecording() && BBSSettings.videoWaitChunks.get() && BBSRendering.canRender;
    }

    /**
     * Force-generate every chunk within view distance of each player that the server doesn't
     * already have, blocking the server thread until they're ready, and push each freshly built
     * chunk to the player in this very tick. Called from the integrated server tick after the
     * recording lockstep ticks have run.
     */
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

                    /* Skip chunks the server already has. Re-requesting the whole square every
                     * frame would add a chunk-loading ticket to every chunk each time, churning
                     * level propagation across an ever-growing loaded region — which is what made
                     * recording slower and slower the further it went. The cheap create=false
                     * query adds no ticket. */
                    if (world.getChunk(chunkX, chunkZ, ChunkStatus.FULL, false) != null)
                    {
                        continue;
                    }

                    /* Force-generate the missing chunk and push it to the player in this very
                     * tick. Leaving it to the normal chunk-tracking pass would send it a tick
                     * later, which shows as a thin band of un-loaded terrain at the leading edge
                     * of a moving camera. We reuse vanilla's own chunk-data packet so lighting
                     * stays correct. */
                    WorldChunk chunk = world.getChunk(chunkX, chunkZ);

                    player.networkHandler.sendPacket(new ChunkDataS2CPacket(chunk, world.getLightingProvider(), null, null));
                }
            }
        }
    }

    /**
     * Block the render thread until the integrated server has simulated and force-loaded the
     * chunks for every tick the recording has asked for. Called right after the render thread
     * advances {@link VideoRecorder#serverTicks} and before the client ticks (which then receive
     * the freshly sent chunks) and renders the frame.
     */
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

    /**
     * Run the client chunk pipeline to a fixpoint for this frame, so every section the camera can
     * see is received, part of the visible set, baked and uploaded before the frame is captured.
     * Called right after the world renderer's own terrain setup and chunk update pass.
     */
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
            /* Apply every deferred chunk update (light data + render scheduling) right away.
             * Vanilla drains this queue with a small per-frame budget, which by itself makes
             * freshly received chunks trickle into the render pipeline over many frames. */
            int applied = drainQueuedChunkUpdates(client.world);

            /* The full occlusion graph rebuild runs on a background worker and the visible set
             * stays stale until it lands, so wait it out instead of rendering without it. */
            Future<?> update = preparer.bbs$getFullUpdateFuture();
            boolean joined = joinFullGraphUpdate(update);

            int visibleBefore = worldRenderer.bbs$getVisibleChunks().size();

            /* Re-run terrain setup so the graph propagates through sections baked in the
             * previous pass and pulls their neighbors into the visible set. */
            worldRenderer.bbs$setupTerrain(camera, frustum, forcedFrustum, spectator);

            int built = buildDirtyVisibleChunks(worldRenderer, builder, client.world);

            /* Running the uploads completes each section's rebuild, which also fires the graph
             * propagation events the next pass expands from. */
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

    /**
     * Drain the client world's deferred chunk update queue completely, and report how many
     * updates were applied.
     */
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

    /**
     * Wait for a pending full occlusion graph rebuild to finish, and report whether there was
     * anything to wait for. The rebuild runs on the main worker executor and doesn't need the
     * render thread, so blocking here can't deadlock.
     */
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

    /**
     * Synchronously bake every visible section that is flagged for a rebuild, using the same
     * immediate build path vanilla reserves for important nearby sections, and report how many
     * sections were built.
     */
    private static int buildDirtyVisibleChunks(WorldRendererAccessor worldRenderer, ChunkBuilder builder, ClientWorld world)
    {
        LightingProvider lightingProvider = world.getLightingProvider();
        ChunkRendererRegionBuilder regionBuilder = new ChunkRendererRegionBuilder();
        int built = 0;

        for (ChunkBuilder.BuiltChunk chunk : worldRenderer.bbs$getVisibleChunks())
        {
            /* shouldBuild() keeps sections whose neighbor chunks haven't arrived yet out of the
             * build, exactly like vanilla — building them now would bake an empty mesh and leave
             * a hole that nothing would ever re-flag. */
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
