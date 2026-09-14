package mchorse.bbs_mod.ui.film.controller;

import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.FilmControllerContext;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayLayer;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.states.StateProperties;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.ui.ValueOnionSkin;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.ui.film.replays.UIFilmFormEditor;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import java.util.List;
import java.util.Map;

public class FilmEditorController extends BaseFilmController
{
    public UIFilmController controller;

    private int lastTick;

    public FilmEditorController(Film film, UIFilmController controller)
    {
        super(film);

        this.controller = controller;
    }

    @Override
    public Map<String, Integer> getActors()
    {
        return this.controller.getActors();
    }

    /**
     * The editor's entities share the replay's live form instance (instead of a
     * copy) so edits to the form and its embedded animation tracks are
     * immediately visible in the viewport.
     */
    @Override
    protected Form getEntityForm(Replay replay)
    {
        return replay.form.get();
    }

    @Override
    public int getTick()
    {
        return this.controller.panel.getCursor();
    }

    @Override
    public void startRenderFrame(float transition)
    {
        super.startRenderFrame(transition);
        this.holdEditedGizmoPose();
    }

    private void holdEditedGizmoPose()
    {
        UIFilmFormEditor editor = this.controller.panel.getActiveFormEditor();

        if (editor != null)
        {
            editor.holdEditedGizmoPose();
        }
    }

    @Override
    protected void updateEntities(int ticks)
    {
        ticks = this.getTick() + (this.controller.panel.getRunner().isRunning() ? 1 : 0);

        super.updateEntities(ticks);

        this.lastTick = ticks;
    }

    @Override
    protected void updateEntityAndForm(IEntity entity, int tick)
    {
        boolean isPlaying = this.controller.isPlaying();
        boolean isControlled = entity == this.controller.getControlled();

        if (isPlaying && !isControlled)
        {
            super.updateEntityAndForm(entity, tick);
        }
    }

    @Override
    protected void applyReplay(Replay replay, int ticks, IEntity entity)
    {
        List<String> groups = this.controller.getRecordingGroups();
        boolean isPlaying = this.controller.isPlaying();
        boolean isControlled = entity == this.controller.getControlled();

        if (entity != this.controller.getControlled() || (this.controller.isRecording() && this.controller.getRecordingCountdown() <= 0 && groups != null))
        {
            replay.props.apply(replay.getTick(ticks), entity, entity == this.controller.getControlled() ? groups : null);
            replay.applyClientActions(ticks, entity, this.film);
        }

        if (entity == this.controller.getControlled() && this.controller.isRecording() && this.controller.panel.getRunner().isRunning())
        {
            replay.props.record(this.controller.panel.getCursor(), entity, groups);
        }

        ticks = this.getTick() + (this.controller.panel.getRunner().isRunning() ? 1 : 0);

        /* Special pausing logic */
        if (!isPlaying && !isControlled)
        {
            entity.setPrevX(entity.getX());
            entity.setPrevY(entity.getY());
            entity.setPrevZ(entity.getZ());
            entity.setPrevYaw(entity.getYaw());
            entity.setPrevHeadYaw(entity.getHeadYaw());
            entity.setPrevBodyYaw(entity.getBodyYaw());
            entity.setPrevPitch(entity.getPitch());

            int diff = Math.abs(this.lastTick - ticks);

            while (diff > 0)
            {
                entity.update();

                if (entity.getForm() != null)
                {
                    entity.getForm().update(entity);
                }

                diff -= 1;
            }
        }
    }

    @Override
    protected float getTransition(IEntity entity, float transition)
    {
        boolean current = this.isCurrent(entity) && this.controller.isControlling();
        float delta = !this.controller.isPlaying() && !current ? 0F : transition;

        return delta;
    }

    @Override
    protected boolean canUpdate(int i, Replay replay, IEntity entity, UpdateMode updateMode)
    {
        return super.canUpdate(i, replay, entity, updateMode)
            || this.controller.getPovMode() != UIFilmController.CAMERA_MODE_FIRST_PERSON
            || !this.isCurrent(entity)
            || !this.controller.orbit.enabled;
    }

    @Override
    protected void renderEntity(WorldRenderContext context, Replay replay, IEntity entity)
    {
        boolean current = this.isCurrent(entity);

        if (!(this.controller.getPovMode() == UIFilmController.CAMERA_MODE_FIRST_PERSON && current))
        {
            super.renderEntity(context, replay, entity);
        }

        boolean isPlaying = this.controller.isPlaying();
        int ticks = replay.getTick(this.getTick());
        ValueOnionSkin onionSkin = this.controller.getOnionSkin();
        KeyframeChannel<?> pose = this.findOnionTrack(replay, onionSkin.group.get());

        if (pose != null && entity instanceof StubEntity)
        {
            boolean canRender = onionSkin.enabled.get();

            if (!onionSkin.all.get())
            {
                canRender = canRender && current;
            }

            if (canRender)
            {
                KeyframeSegment<?> segment = pose.findSegment(ticks);

                if (segment != null)
                {
                    this.renderOnion(replay, pose.getKeyframes().indexOf(segment.a), -1, pose, onionSkin.preColor.get(), onionSkin.preFrames.get(), context, isPlaying, entity);
                    this.renderOnion(replay, pose.getKeyframes().indexOf(segment.b), 1, pose, onionSkin.postColor.get(), onionSkin.postFrames.get(), context, isPlaying, entity);

                    replay.props.apply(ticks, entity);
                    float tick = this.getTick() + this.getTransition(entity, context.tickCounter().getTickDelta(false));
                    replay.applyAnimation(entity.getForm(), tick);
                    this.holdEditedGizmoPose();

                    if (!isPlaying)
                    {
                        entity.setPrevX(entity.getX());
                        entity.setPrevY(entity.getY());
                        entity.setPrevZ(entity.getZ());
                        entity.setPrevYaw(entity.getYaw());
                        entity.setPrevHeadYaw(entity.getHeadYaw());
                        entity.setPrevBodyYaw(entity.getBodyYaw());
                        entity.setPrevPitch(entity.getPitch());
                    }
                }
            }
        }
    }

    /**
     * The track the onion skin anchors its ghost frames to: the configured
     * group is a property path within the replay's form; when it doesn't
     * resolve to an animated property, the first animated pose bone is used.
     */
    private KeyframeChannel<?> findOnionTrack(Replay replay, String group)
    {
        if (replay.form.get() == null)
        {
            return null;
        }

        KeyframeChannel<?> channel = replay.animation.get(group);

        if (channel != null && !channel.isEmpty())
        {
            return channel;
        }

        /* Fall back to the first animated pose bone in the base cluster, then the layers */
        for (Map.Entry<String, KeyframeChannel> entry : replay.animation.channels.entrySet())
        {
            if (!entry.getValue().isEmpty() && StateProperties.parseBoneKey(entry.getKey()) != null)
            {
                return entry.getValue();
            }
        }

        for (ReplayLayer layer : replay.layers.getList())
        {
            for (Map.Entry<String, KeyframeChannel> entry : layer.keyframes.channels.entrySet())
            {
                if (!entry.getValue().isEmpty() && StateProperties.parseBoneKey(entry.getKey()) != null)
                {
                    return entry.getValue();
                }
            }
        }

        return null;
    }

    private void renderOnion(Replay replay, int index, int direction, KeyframeChannel<?> pose, int color, int frames, WorldRenderContext context, boolean isPlaying, IEntity entity)
    {
        List<? extends Keyframe<?>> keyframes = pose.getKeyframes();
        float alpha = Colors.getA(color);

        for (; CollectionUtils.inRange(keyframes, index) && frames > 0; index += direction)
        {
            Keyframe<?> keyframe = keyframes.get(index);

            if (keyframe.getTick() == this.getTick())
            {
                continue;
            }

            int tick1 = (int) keyframe.getTick();
            float filmTick = this.getTick() - replay.getTick(this.getTick()) + keyframe.getTick();

            if (!replay.isEnabled(filmTick))
            {
                continue;
            }

            replay.props.apply(tick1, entity);
            replay.applyAnimation(entity.getForm(), filmTick);

            BaseFilmController.renderEntity(FilmControllerContext.instance
                .setup(this.getEntities(), entity, replay, context)
                .color(Colors.setA(color, alpha))
                .transition(0F));

            frames -= 1;
            alpha *= alpha;
        }
    }

    @Override
    protected FilmControllerContext getFilmControllerContext(WorldRenderContext context, Replay replay, IEntity entity)
    {
        Pair<String, TransformSpace> bone = this.isCurrent(entity) && !this.controller.panel.recorder.isRecording() ? this.controller.getBone() : null;
        String aBone = bone == null ? null : bone.a;
        TransformSpace space = bone == null ? TransformSpace.PARENT : bone.b;
        String aBone2 = null;
        TransformSpace space2 = TransformSpace.PARENT;

        if (replay.axesPreview.get())
        {
            aBone2 = replay.axesPreviewBone.get();
            space2 = TransformSpace.LOCAL;
        }

        if (this.controller.panel.recorder.isRecording())
        {
            aBone = null;
            space = TransformSpace.PARENT;
            aBone2 = null;
        }

        boolean anchorGizmo = this.isCurrent(entity)
            && !this.controller.panel.recorder.isRecording()
            && this.controller.isAnchorGizmo();

        boolean entityGizmo = this.isCurrent(entity)
            && !this.controller.panel.recorder.isRecording()
            && this.controller.isEntityGizmo();

        return super.getFilmControllerContext(context, replay, entity)
            .transition(this.getTransition(entity, context.tickCounter().getTickDelta(false)))
            .bone(aBone, space)
            .bone2(aBone2, space2)
            .anchorGizmo(anchorGizmo, this.controller.getAnchorSpace())
            .entityGizmo(entityGizmo);
    }

    private boolean isCurrent(IEntity entity)
    {
        return entity == this.controller.getCurrentEntity();
    }
}
