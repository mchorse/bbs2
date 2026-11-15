package mchorse.bbs_mod.ui.film.utils;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.forms.editors.UIFormUndoHandler;
import mchorse.bbs_mod.utils.Timer;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

public class UIFilmUndoHandler extends UIFormUndoHandler
{
    private Timer actionsTimer = new Timer(100);
    private Set<BaseValue> syncData = new HashSet<>();

    public UIFilmUndoHandler(UIFilmPanel panel)
    {
        super(panel);
    }

    @Override
    public void handlePreValues(BaseValue baseValue, int flag)
    {
        /* time_spent_active is a passive counter updated every second; it should not
         * pollute undo history with dozens of entries per minute */
        if (baseValue.getPath().getLast().equals("time_spent_active"))
        {
            return;
        }

        super.handlePreValues(baseValue, flag);
    }

    @Override
    public void submitUndo()
    {
        boolean changed = !this.cachedValues.isEmpty();

        super.submitUndo();

        if (changed && this.uiElement instanceof UIFilmPanel panel)
        {
            panel.markDirty();
        }
    }

    @Override
    protected void handleValue(BaseValue value)
    {
        super.handleValue(value);

        if (this.isReplayActions(value))
        {
            this.syncData.add(value);
            this.actionsTimer.mark();
        }
    }

    @Override
    protected void handleTimers()
    {
        super.handleTimers();

        if (this.actionsTimer.checkReset())
        {
            for (BaseValue syncData : this.syncData)
            {
                ClientNetwork.sendSyncData(((UIFilmPanel) this.uiElement).getData().getId(), syncData);
            }

            this.syncData.clear();
        }
    }

    private boolean isReplayActions(BaseValue value)
    {
        String path = value.getPath().toString();

        if (
            path.endsWith("/replays") ||
            path.contains("/props/") ||
            path.endsWith("/props") ||
            path.contains("/form/") ||
            path.endsWith("/actor") ||
            path.endsWith("/enabled") ||
            path.endsWith("/camera_clips") ||
            path.endsWith("/relative_coordinates") ||
            path.endsWith("/form")
        ) {
            return true;
        }

        /* Replay-level display properties and their embedded tracks (scoped to
         * replays so e.g. a subtitle clip's own "shadow" doesn't match) */
        if (path.contains("/replays/"))
        {
            for (String segment : new String[]{"name_tag", "shadow", "shadow_size", "shadow_offset"})
            {
                if (path.endsWith("/" + segment) || path.contains("/" + segment + "/"))
                {
                    return true;
                }
            }
        }

        /* Specifically for overwriting full replay like what's done when recording
         * data in the world! */
        if (value.getParent() != null && value.getParent().getId().equals("replays"))
        {
            return true;
        }

        /* Replay visibility depends on camera clip timing (see Replay.cameraClips) */
        if (this.isCameraClipTiming(value))
        {
            return true;
        }

        while (value != null)
        {
            if (value instanceof Clips clips && clips.getFactory() == BBSMod.getFactoryActionClips())
            {
                return true;
            }

            value = value.getParent();
        }

        return false;
    }

    private boolean isCameraClipTiming(BaseValue value)
    {
        if (value instanceof Clips clips)
        {
            return clips.getFactory() == BBSMod.getFactoryCameraClips();
        }

        return value.getParent() instanceof Clip clip
            && (value == clip.tick || value == clip.duration)
            && clip.getParent() instanceof Clips clips
            && clips.getFactory() == BBSMod.getFactoryCameraClips();
    }
}