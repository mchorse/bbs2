package mchorse.bbs_mod.ui.film.controller;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import io.netty.util.collection.IntObjectMap;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.cubic.animation.ActionConfig;
import mchorse.bbs_mod.cubic.animation.ActionsConfig;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayLayer;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.states.StateProperties;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.gui.BBSGuiRenderState;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.ui.ValueMotionPath;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * The selected replay's (or selected bone's) world-space trajectory drawn into
 * the film viewport: a curve sampled over time with a dot on every tick, a
 * marker on every keyframe and a highlight on the current frame — the same idea
 * as Blender's motion paths. Every part is configured through
 * {@link ValueMotionPath} (edited from the preview's motion path button). Extra
 * tracked bones draw their own paths next to it, each in its own hue, without the
 * per-tick dots.
 *
 * <p>The root path comes straight from the replay's position channels. Bone
 * paths are the expensive ones: a bone's world position has to be simulated tick
 * by tick (pose + IK run inside {@code collectMatrices}), so all wanted bones are
 * sampled together on a scratch entity (never touching the on-screen model) into
 * cached world-point lists, recomputed only when the animation changes.
 * Procedural limb motion and physics are approximate (a discrete snapshot has no
 * history); keyframed pose and IK are exact.
 *
 * <p>It draws in the UI pass with the film viewport's projection (see {@link #render}),
 * depth disabled. The curves are 1px lines and the dots are camera-facing squares.
 */
public class MotionPath
{
    private static final float[] DOT_COLOR = new float[3];
    private static final float[] SCRATCH = new float[3];

    private static final Vector3d POINT_A = new Vector3d();
    private static final Vector3d POINT_B = new Vector3d();

    private static final Vector3f TEMP = new Vector3f();

    /* Camera right and up in world space, so the dots always face the camera */
    private static final Vector3f RIGHT = new Vector3f();
    private static final Vector3f UP = new Vector3f();

    /* The animator's action slots (mirrors Animator#setup) — emptied on the scratch form so the
     * always-applied actions don't perturb the sampled bone path. */
    private static final String[] ACTION_KEYS = {
        "idle", "running", "sprinting", "crouching", "crouching_idle", "dying", "falling",
        "swipe", "jump", "jump_alt", "hurt", "land", "shoot", "consume", "base_pre", "base_post"
    };

    /* Bone path cache (one editor at a time). The content signature serializes the whole
     * animation, so it is only rebuilt when a value edit bumped the revision, or the
     * replay/bones changed; idle frames reuse the cache for free. */
    private static String boneCacheSignature;
    private static String boneCacheKey;
    private static long boneCacheRevision = -1;
    private static Map<String, BoneTrajectory> boneCache;

    /* A scratch entity reused across recomputes (re-posed per tick), so a recompute — which
     * happens every frame while a bone is being dragged — does not pay a deep form copy each
     * time; it is only rebuilt when the form itself changes. */
    private static Form scratchForm;
    private static StubEntity scratchEntity;

    /**
     * Drop the cached bone paths and the scratch entity. They hold a replay's form (and
     * through it the film) and the world, so they must not outlive a world.
     */
    public static void reset()
    {
        boneCacheSignature = null;
        boneCacheKey = null;
        boneCacheRevision = -1;
        boneCache = null;
        scratchForm = null;
        scratchEntity = null;
    }

    /**
     * Draw the trajectory of {@code bonePath} on the replay's form (or of the replay itself
     * when {@code bonePath} is null or the bone can't be sampled), plus one path per
     * {@code trackedBones} entry.
     *
     * <p>It draws in the UI pass over {@code area}, with the projection, view and camera
     * position the film viewport was rendered with (like the gizmo). That is after the whole
     * world, translucent passes and shader composites included, so nothing covers the paths.
     */
    public static void render(UIContext context, Matrix4f projection, Matrix4f view, Vector3d camera, Area area, ValueMotionPath config, UIFilmController controller, Replay replay, String bonePath, List<String> trackedBones, float currentTick)
    {
        if (replay == null || replay.relative.get())
        {
            return;
        }

        List<String> paths = new ArrayList<>();

        if (bonePath != null)
        {
            paths.add(bonePath);
        }

        for (String bone : trackedBones)
        {
            if (!paths.contains(bone))
            {
                paths.add(bone);
            }
        }

        Map<String, BoneTrajectory> bones = paths.isEmpty() ? Collections.emptyMap() : boneTrajectories(controller, replay, paths);
        Trajectory main = bonePath == null ? null : bones.get(bonePath);

        if (main == null)
        {
            main = rootTrajectory(replay);
        }

        Map<String, Trajectory> extras = new HashMap<>();

        for (String bone : trackedBones)
        {
            BoneTrajectory trajectory = bones.get(bone);

            if (trajectory != null && !bone.equals(bonePath))
            {
                extras.put(bone, trajectory);
            }
        }

        if (main == null && extras.isEmpty())
        {
            return;
        }

        draw(context, projection, view, camera, area, config, main, extras, currentTick);
    }

    /* Drawing */

    private static void draw(UIContext context, Matrix4f projection, Matrix4f view, Vector3d camera, Area area, ValueMotionPath config, Trajectory main, Map<String, Trajectory> extras, float currentTick)
    {
        context.batcher.flush();

        try (BBSRenderContext render = new BBSRenderContext(projection, new Matrix4f(), GpuFormat.RGBA8_UNORM, false))
        {
            PoseStack stack = new PoseStack();

            MatrixStackUtils.multiply(stack, view);

            Matrix4f matrix = stack.last().pose();

            RIGHT.set(view.m00(), view.m10(), view.m20()).normalize();
            UP.set(view.m01(), view.m11(), view.m21()).normalize();

            float[] primary = new float[3];

            unpack(BBSSettings.primaryColor.get(), primary);
            render.setCull(false);

            BufferBuilder builder = render.begin(PrimitiveTopology.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);

            if (main != null)
            {
                lines(builder, matrix, camera, config, main, currentTick, primary);
            }

            for (Map.Entry<String, Trajectory> entry : extras.entrySet())
            {
                lines(builder, matrix, camera, config, entry.getValue(), currentTick, hue(entry.getKey()));
            }

            render.draw(builder, BBSShaders.getColor());

            builder = render.begin(PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

            if (main != null)
            {
                markers(builder, matrix, camera, config, main, currentTick, primary, true);
            }

            for (Map.Entry<String, Trajectory> entry : extras.entrySet())
            {
                markers(builder, matrix, camera, config, entry.getValue(), currentTick, hue(entry.getKey()), false);
            }

            render.draw(builder, BBSShaders.getColor());

            int x = context.globalX(area.x);
            int y = context.globalY(area.y);

            context.batcher.getContext().guiRenderState.addPicturesInPictureState(new BBSGuiRenderState(render.snapshot(), x, y, x + area.w, y + area.h, context.batcher.getContext().scissorStack.peek()));
        }
    }

    /**
     * The drawn part of a trajectory: all of it, or the window around the current frame
     * when that is on. Null when the window misses the trajectory.
     */
    private static float[] window(ValueMotionPath config, Trajectory trajectory, float currentTick)
    {
        float first = trajectory.first();
        float last = trajectory.last();

        if (config.aroundCurrent.get())
        {
            first = Math.max(first, currentTick - config.before.get());
            last = Math.min(last, currentTick + config.after.get());
        }

        return first > last ? null : new float[] {first, last};
    }

    /** The interpolated curve as 1px lines, sampled every tick, the exact endpoints kept. */
    private static void lines(BufferBuilder builder, Matrix4f matrix, Vector3d camera, ValueMotionPath config, Trajectory trajectory, float currentTick, float[] color)
    {
        float[] window = window(config, trajectory, currentTick);

        if (window == null)
        {
            return;
        }

        point(trajectory, window[0], camera);
        POINT_A.set(POINT_B);

        for (float tick = window[0]; tick < window[1]; )
        {
            tick = Math.min(tick + 1F, window[1]);

            point(trajectory, tick, camera);
            builder.addVertex(matrix, (float) POINT_A.x, (float) POINT_A.y, (float) POINT_A.z).setColor(color[0], color[1], color[2], 1F);
            builder.addVertex(matrix, (float) POINT_B.x, (float) POINT_B.y, (float) POINT_B.z).setColor(color[0], color[1], color[2], 1F);
            POINT_A.set(POINT_B);
        }
    }

    /** Frame dots (the spacing shows speed) when {@code frames}, keyframe markers and the current frame. */
    private static void markers(BufferBuilder builder, Matrix4f matrix, Vector3d camera, ValueMotionPath config, Trajectory trajectory, float currentTick, float[] color, boolean frames)
    {
        float[] window = window(config, trajectory, currentTick);

        if (window == null)
        {
            return;
        }

        float first = window[0];
        float last = window[1];

        if (frames && config.frames.get())
        {
            brighten(color, DOT_COLOR);

            for (float tick = first; ; tick = Math.min(tick + 1F, last))
            {
                point(trajectory, tick, camera);
                dot(builder, matrix, POINT_B, config.frameSize.get(), DOT_COLOR);

                if (tick >= last)
                {
                    break;
                }
            }
        }

        if (config.keyframes.get())
        {
            unpack(config.keyframeColor.get(), SCRATCH);

            for (float tick : trajectory.keyframeTicks())
            {
                if (tick >= first && tick <= last)
                {
                    point(trajectory, tick, camera);
                    dot(builder, matrix, POINT_B, config.keyframeSize.get(), SCRATCH);
                }
            }
        }

        if (config.current.get() && currentTick >= first && currentTick <= last)
        {
            unpack(config.currentColor.get(), SCRATCH);
            point(trajectory, currentTick, camera);
            dot(builder, matrix, POINT_B, config.currentSize.get(), SCRATCH);
        }
    }

    /** Camera-relative position at {@code tick}, written into {@link #POINT_B}. */
    private static void point(Trajectory trajectory, float tick, Vector3d camera)
    {
        trajectory.worldAt(tick, POINT_B);
        POINT_B.sub(camera);
    }

    /** A stable hue per tracked bone, so its path keeps its colour across frames and sessions. */
    private static float[] hue(String bonePath)
    {
        float[] color = new float[3];

        unpack(Colors.HSVtoRGB(Math.floorMod(bonePath.hashCode(), 360) / 360F, 1F, 1F).getRGBColor(), color);

        return color;
    }

    /** Lighten a colour towards white, so the per-frame dots read against the line they sit on. */
    private static float[] brighten(float[] src, float[] out)
    {
        out[0] = src[0] + (1F - src[0]) * 0.45F;
        out[1] = src[1] + (1F - src[1]) * 0.45F;
        out[2] = src[2] + (1F - src[2]) * 0.45F;

        return out;
    }

    /** A square around the camera-relative {@code point}, spanned by the camera's right and up axes. */
    private static void dot(BufferBuilder builder, Matrix4f matrix, Vector3d point, float radius, float[] color)
    {
        float half = radius * BBSSettings.getAxesDistanceScale((float) point.length());
        float x = (float) point.x;
        float y = (float) point.y;
        float z = (float) point.z;
        float rx = RIGHT.x * half;
        float ry = RIGHT.y * half;
        float rz = RIGHT.z * half;
        float ux = UP.x * half;
        float uy = UP.y * half;
        float uz = UP.z * half;

        vertex(builder, matrix, x - rx - ux, y - ry - uy, z - rz - uz, color);
        vertex(builder, matrix, x + rx - ux, y + ry - uy, z + rz - uz, color);
        vertex(builder, matrix, x + rx + ux, y + ry + uy, z + rz + uz, color);

        vertex(builder, matrix, x - rx - ux, y - ry - uy, z - rz - uz, color);
        vertex(builder, matrix, x + rx + ux, y + ry + uy, z + rz + uz, color);
        vertex(builder, matrix, x - rx + ux, y - ry + uy, z - rz + uz, color);
    }

    private static void vertex(BufferBuilder builder, Matrix4f matrix, float x, float y, float z, float[] color)
    {
        builder.addVertex(matrix, x, y, z).setColor(color[0], color[1], color[2], 1F);
    }

    private static void unpack(int color, float[] out)
    {
        out[0] = Colors.getR(color);
        out[1] = Colors.getG(color);
        out[2] = Colors.getB(color);
    }

    /* Root trajectory: straight from the position channels (cheap). */

    private static Trajectory rootTrajectory(Replay replay)
    {
        /* Static positions have no motion, hence no path (null tracks get skipped) */
        KeyframeChannel<Double> x = replay.props.x.getTrack();
        KeyframeChannel<Double> y = replay.props.y.getTrack();
        KeyframeChannel<Double> z = replay.props.z.getTrack();

        float[] range = range(x, y, z);

        if (range == null)
        {
            return null;
        }

        TreeSet<Float> ticks = new TreeSet<>();

        collectTicks(ticks, x);
        collectTicks(ticks, y);
        collectTicks(ticks, z);

        /* Keyframes are stored relative to the film's relative coordinates; the
         * trajectory is rebuilt every render, so the point can be resolved once
         * here instead of on each of the thousands of worldAt() samples */
        return new RootTrajectory(replay, range[0], range[1], ticks, Film.getRelativeCoordinates(replay));
    }

    /* Bone trajectories: simulated per tick on a scratch entity, cached. */

    /** The paths of {@code bonePaths} that could be sampled, keyed by bone path. */
    private static Map<String, BoneTrajectory> boneTrajectories(UIFilmController controller, Replay replay, List<String> bonePaths)
    {
        Level world = Minecraft.getInstance().level;
        Form form = replay.form.get();

        if (!ensureScratch(world, form))
        {
            return Collections.emptyMap();
        }

        IntObjectMap<IEntity> entities = controller.getEntities();

        /* Recompute only when the animation data actually changes (a content signature including
         * keyframe values). The previous per-frame "resample and compare" check was both the
         * source of the jitter — it re-posed the shared scratch entity, corrupting the IK warm-up
         * seed so each recompute drifted ~1cm — and self-triggering (a single off-sequence sample
         * never matches the in-sequence cached value). Without it the cached path is stable while
         * idle and only rebuilt on a real edit. */
        String key = replay.getId() + "|" + String.join("|", bonePaths);
        long revision = BaseValue.getRevision();

        if (boneCache == null || revision != boneCacheRevision || !key.equals(boneCacheKey))
        {
            String signature = signature(replay);

            if (boneCache == null || !key.equals(boneCacheKey) || !signature.equals(boneCacheSignature))
            {
                boneCache = computeBoneTrajectories(entities, replay, bonePaths);
                boneCacheSignature = signature;
            }

            boneCacheRevision = revision;
            boneCacheKey = key;
        }

        return boneCache;
    }

    /**
     * Rebuild the scratch entity when the form changes. Its actions (the always-applied
     * idle/walk animations) are disabled: the renderer's animator switches and rewinds them per
     * tick from the entity's movement, which made the sampled bone path jitter. The path is meant
     * to show the authored motion (keyframes + IK), so the procedural overlay is dropped.
     */
    private static boolean ensureScratch(Level world, Form form)
    {
        if (world == null || form == null)
        {
            return false;
        }

        if (scratchEntity == null || scratchForm != form)
        {
            Form copy = FormUtils.copy(form);

            if (copy == null)
            {
                scratchEntity = null;
                scratchForm = null;

                return false;
            }

            disableActions(copy);

            scratchEntity = new StubEntity(world);
            scratchEntity.setForm(copy);
            scratchForm = form;
        }

        return true;
    }

    /**
     * Sample every bone in one pass: the scratch entity is posed and its matrices collected once
     * per tick, then each bone's origin is read off the same cache. A bone that has no matrix
     * (not in this form tree) gets no path.
     */
    private static Map<String, BoneTrajectory> computeBoneTrajectories(IntObjectMap<IEntity> entities, Replay replay, List<String> bonePaths)
    {
        float[] range = range(replay);

        if (range == null)
        {
            return Collections.emptyMap();
        }

        int base = (int) Math.floor(range[0]);
        int end = (int) Math.ceil(range[1]);
        int count = end - base + 1;

        Map<String, double[]> points = new HashMap<>();

        for (String bonePath : bonePaths)
        {
            points.put(bonePath, new double[count * 3]);
        }

        StubEntity entity = scratchEntity;
        Form root = FormUtils.getRoot(entity.getForm());

        for (int i = 0; i < count; i++)
        {
            int tick = base + i;

            replay.props.apply(tick, entity);
            entity.update();
            entity.getForm().update(entity);
            replay.applyAnimationAt(entity.getForm(), tick);

            MatrixCache map = FormUtilsClient.getRenderer(root).collectMatrices(entity, 0F);
            Matrix4f target = BaseFilmController.getEntityCompositeMatrix(entities, entity, replay, 0D, 0D, 0D, 0F);

            for (String bonePath : bonePaths)
            {
                double[] array = points.get(bonePath);

                if (array == null)
                {
                    continue;
                }

                Matrix4f origin = map.get(bonePath).origin();

                if (origin == null)
                {
                    points.remove(bonePath);

                    continue;
                }

                target.transformPosition(origin.getTranslation(TEMP));

                array[i * 3] = TEMP.x;
                array[i * 3 + 1] = TEMP.y;
                array[i * 3 + 2] = TEMP.z;
            }
        }

        Map<String, BoneTrajectory> trajectories = new HashMap<>();

        for (Map.Entry<String, double[]> entry : points.entrySet())
        {
            TreeSet<Float> ticks = boneKeyframeTicks(replay, entry.getKey());

            trajectories.put(entry.getKey(), new BoneTrajectory(base, count, entry.getValue(), range[0], range[1], ticks));
        }

        return trajectories;
    }

    /** Ticks of the replay's pose keyframes (base animation and additive layers) on this bone. */
    private static TreeSet<Float> boneKeyframeTicks(Replay replay, String bonePath)
    {
        TreeSet<Float> ticks = new TreeSet<>();
        String boneName = bonePath.contains("/") ? bonePath.substring(bonePath.lastIndexOf('/') + 1) : bonePath;

        for (Map.Entry<String, KeyframeChannel> entry : replay.animation.channels.entrySet())
        {
            StateProperties.ParsedPath parsed = StateProperties.parseBoneKey(entry.getKey());

            if (parsed != null && parsed.name().equals(boneName))
            {
                collectTicks(ticks, entry.getValue());
            }
        }

        for (ReplayLayer layer : replay.layers.getList())
        {
            for (Map.Entry<String, KeyframeChannel> entry : layer.keyframes.channels.entrySet())
            {
                StateProperties.ParsedPath parsed = StateProperties.parseBoneKey(entry.getKey());

                if (parsed != null && parsed.name().equals(boneName))
                {
                    collectTicks(ticks, entry.getValue());
                }
            }
        }

        return ticks;
    }

    /** Empty every action slot on the form tree (names that match no animation) so the animator applies none. */
    private static void disableActions(Form form)
    {
        if (form instanceof ModelForm model)
        {
            ActionsConfig actions = model.actions.get();

            for (String key : ACTION_KEYS)
            {
                actions.actions.put(key, new ActionConfig(""));
            }
        }

        for (BodyPart part : form.parts.getAllTyped())
        {
            Form child = part.getForm();

            if (child != null)
            {
                disableActions(child);
            }
        }
    }

    /* Shared helpers */

    /** The full animation range over the replay's position channels and every property channel. */
    private static float[] range(Replay replay)
    {
        float first = Float.MAX_VALUE;
        float last = -Float.MAX_VALUE;

        for (KeyframeChannel<?> channel : Arrays.asList(replay.props.x.getTrack(), replay.props.y.getTrack(), replay.props.z.getTrack()))
        {
            if (channel == null)
            {
                continue;
            }

            first = Math.min(first, firstTick(channel));
            last = Math.max(last, lastTick(channel));
        }

        for (KeyframeChannel<?> channel : replay.animation.channels.values())
        {
            first = Math.min(first, firstTick(channel));
            last = Math.max(last, lastTick(channel));
        }

        for (ReplayLayer layer : replay.layers.getList())
        {
            for (KeyframeChannel<?> channel : layer.keyframes.channels.values())
            {
                first = Math.min(first, firstTick(channel));
                last = Math.max(last, lastTick(channel));
            }
        }

        return last < first ? null : new float[] {first, last};
    }

    private static float[] range(KeyframeChannel<?>... channels)
    {
        float first = Float.MAX_VALUE;
        float last = -Float.MAX_VALUE;

        for (KeyframeChannel<?> channel : channels)
        {
            if (channel == null)
            {
                continue;
            }

            first = Math.min(first, firstTick(channel));
            last = Math.max(last, lastTick(channel));
        }

        return last < first ? null : new float[] {first, last};
    }

    private static float firstTick(KeyframeChannel<?> channel)
    {
        return channel.isEmpty() ? Float.MAX_VALUE : channel.get(0).getTick();
    }

    private static float lastTick(KeyframeChannel<?> channel)
    {
        return channel.isEmpty() ? -Float.MAX_VALUE : channel.get(channel.getKeyframes().size() - 1).getTick();
    }

    private static String signature(Replay replay)
    {
        StringBuilder builder = new StringBuilder(replay.getId());

        /* The cached bone path is in world space, so it must also rebuild when the
         * film's relative coordinates change */
        Point relative = Film.getRelativeCoordinates(replay);

        builder.append('|').append(relative.x).append(',').append(relative.y).append(',').append(relative.z);

        signature(builder, replay.props.x);
        signature(builder, replay.props.y);
        signature(builder, replay.props.z);

        builder.append('#');
        signature(builder, replay.animation);
        signature(builder, replay.layers);

        for (BaseValue property : replay.getDisplayProperties())
        {
            signature(builder, property);
        }

        Form form = replay.form.get();

        if (form != null)
        {
            /* The static form (poses, transforms) also drives bone world positions */
            builder.append('#').append(FormUtils.toData(form).toString().hashCode());
        }

        return builder.toString();
    }

    private static void signature(StringBuilder builder, BaseValue value)
    {
        /* Hash the value's serialized data so the signature changes on value edits (re-posing a
         * bone), not only on add/remove/move — the path follows a gizmo drag without a per-frame
         * resample of the bone. For leaf properties this covers both the static value and the
         * embedded track. */
        builder.append(':').append(value.toData().toString().hashCode());
    }

    private static void collectTicks(TreeSet<Float> ticks, KeyframeChannel<?> channel)
    {
        if (channel == null)
        {
            return;
        }

        for (Keyframe<?> keyframe : channel.getKeyframes())
        {
            ticks.add(keyframe.getTick());
        }
    }

    private record RootTrajectory(Replay replay, float first, float last, TreeSet<Float> keyframeTicks, Point relative) implements Trajectory
    {
        @Override
        public void worldAt(float tick, Vector3d out)
        {
            out.set(
                this.replay.props.x.evaluateAt(tick) + this.relative.x,
                this.replay.props.y.evaluateAt(tick) + this.relative.y,
                this.replay.props.z.evaluateAt(tick) + this.relative.z
            );
        }
    }

    private static final class BoneTrajectory implements Trajectory
    {
        private final int base;
        private final int count;
        private final double[] points;
        private final float first;
        private final float last;
        private final TreeSet<Float> keyframeTicks;

        private BoneTrajectory(int base, int count, double[] points, float first, float last, TreeSet<Float> keyframeTicks)
        {
            this.base = base;
            this.count = count;
            this.points = points;
            this.first = first;
            this.last = last;
            this.keyframeTicks = keyframeTicks;
        }

        @Override
        public float first()
        {
            return this.first;
        }

        @Override
        public float last()
        {
            return this.last;
        }

        @Override
        public TreeSet<Float> keyframeTicks()
        {
            return this.keyframeTicks;
        }

        @Override
        public void worldAt(float tick, Vector3d out)
        {
            float local = tick - this.base;
            int i0 = (int) Math.floor(local);

            if (i0 < 0) i0 = 0;
            if (i0 > this.count - 1) i0 = this.count - 1;

            int i1 = Math.min(i0 + 1, this.count - 1);
            float frac = local - i0;

            if (frac < 0F) frac = 0F;
            if (frac > 1F) frac = 1F;

            int a = i0 * 3;
            int b = i1 * 3;

            out.set(
                this.points[a] + (this.points[b] - this.points[a]) * frac,
                this.points[a + 1] + (this.points[b + 1] - this.points[a + 1]) * frac,
                this.points[a + 2] + (this.points[b + 2] - this.points[a + 2]) * frac
            );
        }
    }

    private interface Trajectory
    {
        float first();

        float last();

        TreeSet<Float> keyframeTicks();

        /** Fill {@code out} with the WORLD position at {@code tick}. */
        void worldAt(float tick, Vector3d out);
    }
}
