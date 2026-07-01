package mchorse.bbs_mod.utils;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

import java.util.concurrent.locks.LockSupport;

/**
 * Forced chunk synchronization for video recording.
 *
 * <p>While recording a film the world advances in a deterministic lockstep (see
 * {@link mchorse.bbs_mod.mixin.client.RenderTickCounterMixin} and
 * {@link mchorse.bbs_mod.mixin.client.IntegratedServerMixin}), which is faster than the
 * asynchronous chunk pipeline can keep up with, so terrain visibly pops in as it streams and
 * bakes. This helper closes that gap in three coordinated steps:</p>
 *
 * <ul>
 *     <li>{@link #forceLoadAroundPlayers(MinecraftServer)} runs on the integrated server thread
 *     and force-generates any missing chunks within view distance of each player, pushing each one
 *     to the player in the same tick so the server always has the terrain ready.</li>
 *     <li>{@link #awaitServerChunks} blocks the render thread until the server has finished
 *     simulating the frame's ticks, so the client never renders ahead of the server's streaming.</li>
 *     <li>{@link #forceBakeVisibleChunks} blocks the render thread until the chunk builder has baked
 *     and uploaded every visible chunk, so the captured frame never shows half-built terrain.</li>
 * </ul>
 */
public class ChunkRecordingSync
{
    /**
     * How long the render thread keeps the chunk builder empty before it trusts that no more
     * rebuilds are coming. The builder schedules tasks through an asynchronous mailbox, so right
     * after {@code updateChunks} the queue can momentarily read empty before the scheduled tasks
     * land in it; this settle window bridges that gap.
     */
    private static final long SETTLE_NANOS = 5_000_000L;

    /**
     * Hard ceiling on a single bake wait, so a chunk that can never finish (e.g. a perpetual
     * rebuild request) can't freeze the recording forever.
     */
    private static final long MAX_WAIT_NANOS = 10_000_000_000L;

    /**
     * Hard ceiling on waiting for the server to catch up. Generating brand-new terrain can take a
     * while, so this is generous; it only exists so a stalled or paused server can't hang the
     * recording forever.
     */
    private static final long MAX_SERVER_WAIT_NANOS = 30_000_000_000L;

    private static final long PARK_NANOS = 500_000L;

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
     * Drain the world renderer's chunk builder, blocking the render thread until every queued
     * chunk mesh has been baked and uploaded. Called right after the renderer schedules its
     * rebuilds and before the terrain layers are drawn.
     */
    public static void forceBakeVisibleChunks(WorldRenderer renderer)
    {
        VideoRecorder recorder = BBSModClient.getVideoRecorder();

        if (!recorder.isRecording() || !BBSSettings.videoWaitChunks.get() || !BBSRendering.canRender)
        {
            return;
        }

        ChunkBuilder builder = renderer.getChunkBuilder();
        long deadline = System.nanoTime() + MAX_WAIT_NANOS;
        long emptySince = 0L;

        while (System.nanoTime() < deadline)
        {
            builder.upload();

            if (builder.isEmpty())
            {
                /* The builder reports empty: wait out the settle window to make sure no
                 * mailbox-scheduled rebuild is still on its way before we let the frame draw. */
                if (emptySince == 0L)
                {
                    emptySince = System.nanoTime();
                }
                else if (System.nanoTime() - emptySince >= SETTLE_NANOS)
                {
                    break;
                }
            }
            else
            {
                emptySince = 0L;
            }

            LockSupport.parkNanos(PARK_NANOS);
        }

        builder.upload();
    }
}
