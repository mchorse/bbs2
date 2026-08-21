package mchorse.bbs_mod.film;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.values.ValuePoint;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.replays.Inventory;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.Replays;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.settings.values.numeric.ValueLong;
import mchorse.bbs_mod.settings.values.ui.ValueStringKeys;
import mchorse.bbs_mod.utils.clips.Clips;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;

public class Film extends ValueGroup
{
    public static final int FORMAT = 2;

    public final ValueInt format = new ValueInt("bbs_format", FORMAT);
    public final Clips camera = new Clips("camera", BBSMod.getFactoryCameraClips());
    public final Replays replays = new Replays("replays");
    public final Markers markers = new Markers("markers");
    public final ValueStringKeys replayCategoryNames = new ValueStringKeys("replay_categories");

    public final Inventory inventory = new Inventory("inventory");
    public final ValueFloat hp = new ValueFloat("hp", 20F);
    public final ValueFloat hunger = new ValueFloat("hunger", 20F);
    public final ValueInt xpLevel = new ValueInt("xp_level", 0);
    public final ValueFloat xpProgress = new ValueFloat("xp_progress", 0F);
    public final ValueFloat mobRecordingRadius = new ValueFloat("mob_recording_radius", 0F);
    public final ValuePoint relativeCoordinates = new ValuePoint("relative_coordinates", new Point(0, 0, 0));

    public final ValueString description = new ValueString("description", "");
    /* UTC instant as ISO-8601 ({@link Instant#toString()}) */
    public final ValueString createdAt = new ValueString("created_at", "");
    public final ValueLong timeSpentActive = new ValueLong("time_spent_active", 0L);

    public static void validateFormat(String id, BaseType data) throws UnsupportedFilmFormatException
    {
        if (!(data instanceof MapType map))
        {
            return;
        }

        int format = map.getInt("bbs_format", 0);

        if (format > FORMAT)
        {
            throw new UnsupportedFilmFormatException("Film \"" + id + "\" was saved by a newer version of BBS (format " + format + ", supported up to " + FORMAT + ")!", false);
        }

        if (format <= 0)
        {
            for (BaseType replay : map.getList("replays"))
            {
                if (replay.isMap() && (replay.asMap().has("keyframes") || replay.asMap().has("properties")))
                {
                    throw new UnsupportedFilmFormatException("Film \"" + id + "\" uses the legacy channel-based keyframe format (pre bbs_format " + FORMAT + "), which can't be migrated automatically!", true);
                }
            }
        }
    }

    public static Film getFilm(BaseValue value)
    {
        return value != null && value.getRoot() instanceof Film film ? film : null;
    }

    public static Point getRelativeCoordinates(BaseValue value)
    {
        Film film = getFilm(value);

        return film == null ? Point.ZERO : film.relativeCoordinates.get();
    }

    public static String formatCreatedAtForDisplay(String isoUtc)
    {
        if (isoUtc == null || isoUtc.isEmpty())
        {
            return null;
        }

        try
        {
            return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                    .withLocale(Locale.getDefault())
                    .format(Instant.parse(isoUtc).atZone(ZoneId.systemDefault()));
        }
        catch (DateTimeException e)
        {
            return isoUtc;
        }
    }

    public Film()
    {
        super("");

        this.format.invisible();
        this.add(this.format);
        this.add(this.camera);
        this.add(this.replays);
        this.add(this.markers);
        this.add(this.replayCategoryNames);

        this.add(this.inventory);
        this.add(this.hp);
        this.add(this.hunger);
        this.add(this.xpLevel);
        this.add(this.xpProgress);
        this.add(this.mobRecordingRadius);
        this.add(this.relativeCoordinates);

        this.add(this.description);
        this.add(this.createdAt);
        this.add(this.timeSpentActive);
    }

    public void stampCreationTimeNow()
    {
        this.createdAt.set(Instant.now().toString());
    }

    public Replay getFirstPersonReplay()
    {
        for (Replay replay : this.replays.getList())
        {
            if (replay.fp.get())
            {
                return replay;
            }
        }

        return null;
    }

    public boolean hasFirstPerson()
    {
        return this.getFirstPersonReplay() != null;
    }

    @Override
    public void fromData(BaseType data)
    {
        validateFormat(this.getId(), data);

        super.fromData(data);
    }
}