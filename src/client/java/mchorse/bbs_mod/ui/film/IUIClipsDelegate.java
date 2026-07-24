package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.clips.Clip;

import java.util.function.Consumer;

public interface IUIClipsDelegate extends ICursor
{
    public Film getFilm();

    public Camera getCamera();

    /**
     * The actual rendered view camera — the free-fly camera in Free mode — as opposed to the
     * camera-work {@link #getCamera()}. Use this for view-relative ray traces so they cast from
     * where the user is actually looking regardless of the current camera mode.
     */
    public Camera getWorldCamera();

    /**
     * Whether the camera work is what's being rendered, as opposed to the free-fly or orbit
     * editor cameras. Only then does what the clips compute to the camera — a dolly zoom's
     * displacement, say — describe the view the user is actually looking at.
     */
    public boolean isCameraView();

    public Clip getClip();

    public default String getClipDisplayName(Clip clip)
    {
        return clip != null ? clip.title.get() : "";
    }

    public void pickClip(Clip clip);

    public void setFlight(boolean flight);

    public boolean isFlying();

    public boolean isRunning();

    public void togglePlayback();

    public boolean canUseKeybinds();

    public void fillData();

    /* Undo/redo */

    public void markLastUndoNoMerging();

    public void editMultiple(ValueInt property, int value);

    public <T extends BaseValue> void editMultiple(T property, Consumer<T> consumer);
}