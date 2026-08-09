package mchorse.bbs_mod.camera.controller;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.utils.clips.Clip;

import java.util.function.Consumer;

public class RunnerCameraController extends CameraWorkCameraController
{
    public int ticks;

    private Position manual;
    private UIFilmPanel panel;

    private Consumer<Boolean> callback;

    public RunnerCameraController(UIFilmPanel panel, Consumer<Boolean> callback)
    {
        super();

        this.panel = panel;
        this.callback = callback;
        this.context.playing = false;
    }

    public boolean isRunning()
    {
        return this.context.playing;
    }

    public void setPlaying(boolean playing)
    {
        this.context.playing = playing;

        if (this.callback != null)
        {
            this.callback.accept(this.context.playing);
        }
    }

    public void toggle(int ticks)
    {
        this.setPlaying(!this.context.playing);

        this.ticks = ticks;
    }

    public void setManual(Position manual)
    {
        this.manual = manual;
    }

    @Override
    public void update()
    {
        if (this.context.playing && this.manual == null)
        {
            if (this.context.clips == null)
            {
                this.setPlaying(false);
                return;
            }

            this.ticks += 1;

            if (this.ticks >= this.context.clips.calculateDuration())
            {
                this.setPlaying(false);
            }
        }
    }

    @Override
    protected void postApply(int ticks)
    {
        if (this.context.playing)
        {
            return;
        }

        Clip clip = this.panel.cameraEditor.getClip();

        if (clip != null && ticks == clip.tick.get() + clip.duration.get())
        {
            for (Clip atTick : this.context.clips.getClips(ticks - 1))
            {
                this.context.apply(atTick, this.position);
            }
        }
    }

    @Override
    public void setup(Camera camera, float transition)
    {
        if (this.manual != null)
        {
            this.manual.apply(camera);
        }
        else if (this.context.clips != null)
        {
            this.apply(camera, this.ticks, this.context.playing ? transition : 0F);
        }

        this.panel.getController().handleCamera(camera, transition);
    }
}
