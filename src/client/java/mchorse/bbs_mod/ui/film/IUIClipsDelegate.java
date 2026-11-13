package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.client.WorldCamera;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;

import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

public interface IUIClipsDelegate extends ICursor
{
    public CameraClipContext getClipContext();

    public Film getFilm();

    public Camera getCamera();

    public Camera getWorldCamera();

    public boolean isCameraView();

    public Clip getClip();

    public default String getClipDisplayName(Clip clip)
    {
        return clip != null ? clip.title.get() : "";
    }

    public void pickClip(Clip clip);

    public default boolean isClipHighlighted(Clip clip)
    {
        return false;
    }

    public default List<Replay> getSelectedReplays()
    {
        return Collections.emptyList();
    }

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