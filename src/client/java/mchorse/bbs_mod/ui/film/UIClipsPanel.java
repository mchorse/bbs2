package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.client.WorldCamera;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.ClipFactoryData;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.film.clips.UIClip;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.factory.IFactory;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIClipsPanel extends UIElement implements IUIClipsDelegate
{
    public UIClips clips;
    public UIFilmPanel filmPanel;
    private Supplier<Clips> source;
    private Supplier<Clip> getSlot;
    private Consumer<Clip> setSlot;
    private Clips currentSource;

    public UIClipsPanel(UIFilmPanel panel, IFactory<Clip, ClipFactoryData> factory)
    {
        this.filmPanel = panel;
        this.clips = new UIClips(this, factory);
        this.clips.setVisible(false);

        this.add(this.clips.full(this));
    }

    public void wire(Supplier<Clips> source, Supplier<Clip> getSlot, Consumer<Clip> setSlot)
    {
        this.source = source;
        this.getSlot = getSlot;
        this.setSlot = setSlot;
    }

    /**
     * Re-derive the clips source from the editor state. Runs every frame (cheap
     * identity compare) and eagerly where code operates on freshly loaded clips right
     * after a state change. Stale pick slots are already cleared by the state's own
     * setters (a new film/replay invalidates them).
     */
    public void reconcileSource()
    {
        Clips source = this.source == null ? null : this.source.get();

        this.clips.setVisible(source != null);

        if (this.currentSource == source)
        {
            return;
        }

        this.currentSource = source;
        this.clips.setClips(source);
    }

    /** The picked clip's fields panel, hosted by the unified properties panel's Clip tab. */
    private UIClip getActiveClipPanel()
    {
        UIClip panel = this.filmPanel.parameters.getClipPanel();

        return panel != null && panel.editor == this ? panel : null;
    }

    public void editClip(Position position)
    {
        UIClip panel = this.getActiveClipPanel();

        if (panel != null)
        {
            Map<Clip, Position> snapshots = this.filmPanel.getRunner().getContext().getSnapshots();
            Position newPosition = new Position();
            Position snapshot = snapshots.get(panel.clip);

            newPosition.copy(position);

            /* The incoming position is the world camera; clips (and the pipeline
             * snapshots below) are in film space, relative to the film's relative
             * coordinates */
            Film film = this.getFilm();

            if (film != null)
            {
                newPosition.point.subtract(film.relativeCoordinates.get());
            }

            if (snapshot != null)
            {
                Clip top = panel.clip;

                for (Clip clip : snapshots.keySet())
                {
                    if (clip.layer.get() > top.layer.get())
                    {
                        top = clip;
                    }
                }

                Position topPosition = snapshots.get(top);

                if (topPosition != null)
                {
                    newPosition.point.x -= topPosition.point.x - snapshot.point.x;
                    newPosition.point.y -= topPosition.point.y - snapshot.point.y;
                    newPosition.point.z -= topPosition.point.z - snapshot.point.z;

                    newPosition.angle.yaw -= topPosition.angle.yaw - snapshot.angle.yaw;
                    newPosition.angle.pitch-= topPosition.angle.pitch - snapshot.angle.pitch;
                    newPosition.angle.roll -= topPosition.angle.roll - snapshot.angle.roll;
                    newPosition.angle.fov -= topPosition.angle.fov - snapshot.angle.fov;
                }
            }

            panel.editClip(newPosition);
        }
    }

    @Override
    public CameraClipContext getClipContext()
    {
        return this.filmPanel.getRunner().getContext();
    }

    @Override
    public Film getFilm()
    {
        return this.filmPanel.getData();
    }

    @Override
    public Camera getCamera()
    {
        return this.filmPanel.getCamera();
    }

    @Override
    public Camera getWorldCamera()
    {
        return this.filmPanel.getWorldCamera();
    }

    @Override
    public boolean isCameraView()
    {
        return this.filmPanel.isCameraView();
    }

    @Override
    public Clip getClip()
    {
        return this.getSlot == null ? null : this.getSlot.get();
    }

    @Override
    public String getClipDisplayName(Clip clip)
    {
        return clip != null ? this.clips.getClipDisplayName(clip) : "";
    }

    @Override
    public boolean isClipHighlighted(Clip clip)
    {
        Film film = this.getFilm();
        Replay replay = this.filmPanel.getEditorState().getReplay();

        return film != null
            && replay != null
            && this.currentSource == film.camera
            && replay.isShownInCameraClip(clip);
    }

    @Override
    public List<Replay> getSelectedReplays()
    {
        return this.filmPanel.replayEditor.replaysList.replays.getSelectedReplays();
    }

    @Override
    public void pickClip(Clip clip)
    {
        if (clip == null)
        {
            this.clips.clearSelection();
        }
        else
        {
            /* Re-picking the same clip only refreshes its fields */
            if (this.getClip() == clip)
            {
                this.fillData();
            }

            if (this.filmPanel.isFlying())
            {
                this.setCursor(clip.tick.get());
            }
        }

        if (this.setSlot != null)
        {
            this.setSlot.accept(clip);
        }

        /* Only an actual camera clip pick leaves flight mode */
        if (clip != null && this == this.filmPanel.cameraEditor)
        {
            this.setFlight(false);
        }
    }

    @Override
    public void setFlight(boolean flight)
    {
        this.filmPanel.setFlight(flight);
    }

    @Override
    public boolean isFlying()
    {
        return this.filmPanel.isFlying();
    }

    @Override
    public int getCursor()
    {
        return this.filmPanel.getCursor();
    }

    @Override
    public void setCursor(int tick)
    {
        this.filmPanel.setCursor(tick);
    }

    @Override
    public boolean isAutoKey()
    {
        return this.filmPanel.isAutoKey();
    }

    @Override
    public boolean isMultiEdit()
    {
        return this.filmPanel.isMultiEdit();
    }

    @Override
    public UIKeyframeSheet findSheet(KeyframeChannel<?> channel)
    {
        return this.filmPanel.findSheet(channel);
    }

    @Override
    public void markTracksChanged()
    {
        this.filmPanel.markTracksChanged();
    }

    @Override
    public boolean isRunning()
    {
        return this.filmPanel.isRunning();
    }

    @Override
    public void togglePlayback()
    {
        this.filmPanel.togglePlayback();
    }

    @Override
    public boolean canUseKeybinds()
    {
        return this.filmPanel.canUseKeybinds();
    }

    @Override
    public void fillData()
    {
        UIClip panel = this.getActiveClipPanel();

        if (panel != null)
        {
            panel.fillData();
        }
    }

    @Override
    public void render(UIContext context)
    {
        this.reconcileSource();

        super.render(context);
    }

    @Override
    public void markLastUndoNoMerging()
    {
        this.filmPanel.getUndoHandler().getUndoManager().markLastUndoNoMerging();
    }

    @Override
    public <T extends BaseValue> void editMultiple(T property, Consumer<T> consumer)
    {
        DataPath path = property.getRelativePath(this.getClip());

        for (Clip clip : this.clips.getClipsFromSelection())
        {
            BaseValue value = clip.getRecursively(path);

            if (value != null && value.getClass() == property.getClass())
            {
                consumer.accept((T) value);
            }
        }
    }

    @Override
    public void editMultiple(ValueInt property, int value)
    {
        int difference = value - property.get();
        List<Clip> clips = this.clips.getClipsFromSelection();

        for (Clip clip : clips)
        {
            ValueInt clipValue = (ValueInt) clip.get(property.getId());
            int newValue = clipValue.get() + difference;

            if (newValue < clipValue.getMin() || newValue > clipValue.getMax())
            {
                return;
            }
        }

        for (Clip clip : clips)
        {
            ValueInt clipValue = (ValueInt) clip.get(property.getId());

            clipValue.set(clipValue.get() + difference);
        }
    }

    @Override
    public void applyUndoData(MapType data)
    {
        super.applyUndoData(data);

        List<Integer> selection = DataStorageUtils.intListFromData(data.getList("selection"));

        this.clips.scale.view(data.getDouble("x_min"), data.getDouble("x_max"));
        this.clips.vertical.setScroll(data.getDouble("scroll"));
        this.clips.vertical.updateTarget();

        this.clips.setSelection(selection);

        Clips list = this.clips.getClips();
        Clip clip = selection.isEmpty() || list == null ? null : CollectionUtils.getSafe(list.get(), selection.get(selection.size() - 1));

        this.pickClip(clip);
    }

    @Override
    public void collectUndoData(MapType data)
    {
        super.collectUndoData(data);

        data.put("selection", DataStorageUtils.intListToData(this.clips.getSelection()));
        data.putDouble("x_min", this.clips.scale.getMinValue());
        data.putDouble("x_max", this.clips.scale.getMaxValue());
        data.putDouble("scroll", this.clips.vertical.getScroll());
    }
}