package mchorse.bbs_mod.film;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.camera.values.ValuePoint;
import mchorse.bbs_mod.film.replays.Inventory;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.Replays;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.ui.ValueStringKeys;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.settings.values.numeric.ValueLong;
import mchorse.bbs_mod.utils.clips.Clips;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;

public class Film extends ValueGroup
{
    /**
     * Save format version. {@code 2} = the property-tracks format (static typed
     * properties with optional embedded keyframe tracks); the pre-2 channel
     * format ({@code replays[i].keyframes}/{@code properties}) has no stamp and
     * no automatic migration.
     */
    public static final int FORMAT = 2;

    public final ValueInt format = new ValueInt("bbs_format", FORMAT);
    public final Clips camera = new Clips("camera", BBSMod.getFactoryCameraClips());
    public final Replays replays = new Replays("replays");
    /** Timeline markers shown across the film editor's timeline views. */
    public final Markers markers = new Markers("markers");
    /**
     * Names of replay categories that exist even with no replay assigned (empty groups).
     * Union with {@link Replay#category} on each replay defines all categories in the UI.
     */
    public final ValueStringKeys replayCategoryNames = new ValueStringKeys("replay_categories");

    public final Inventory inventory = new Inventory("inventory");
    public final ValueFloat hp = new ValueFloat("hp", 20F);
    public final ValueFloat hunger = new ValueFloat("hunger", 20F);
    public final ValueInt xpLevel = new ValueInt("xp_level", 0);
    public final ValueFloat xpProgress = new ValueFloat("xp_progress", 0F);

    /**
     * Radius (in blocks) around the player within which nearby mobs are captured
     * into separate replays when recording a player replay (Right Alt). {@code 0} disables it.
     */
    public final ValueFloat mobRecordingRadius = new ValueFloat("mob_recording_radius", 0F);

    /**
     * World origin of the film. All position data inside the film (replay position
     * keyframes, recorded action coordinates and camera clip positions) is stored
     * relative to this point: world = stored + relative. Changing it moves the whole
     * film in the world. Legacy films default to (0, 0, 0) which keeps their stored
     * data effectively absolute; new films are seeded with the player's rounded position.
     */
    public final ValuePoint relativeCoordinates = new ValuePoint("relative_coordinates", new Point(0, 0, 0));

    public final ValueString description = new ValueString("description", "");
    /** UTC instant as ISO-8601 ({@link Instant#toString()}), set when the film is first created. */
    public final ValueString createdAt = new ValueString("created_at", "");
    /** Time spent editing with recent input (excludes AFK idle in the film editor). */
    public final ValueLong timeSpentActive = new ValueLong("time_spent_active", 0L);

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

    /**
     * Reject film data this version can't represent — the loud alternative to
     * silently loading a legacy film with all of its animation missing.
     *
     * <p>Pre-2 films carry no {@code bbs_format} stamp, so legacy data is
     * recognized by its channel containers ({@code replays[i].keyframes} /
     * {@code properties}). Stampless data without those markers (e.g. camera-only
     * films or in-development saves) still loads and gets stamped on save.</p>
     */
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

    @Override
    public void fromData(BaseType data)
    {
        validateFormat(this.getId(), data);

        super.fromData(data);
    }

    /**
     * Find the film a value belongs to (a film is always the root of its value
     * tree), or {@code null} for detached values (e.g. the scratch keyframes of
     * an in-progress recorder).
     */
    public static Film getFilm(BaseValue value)
    {
        return value != null && value.getRoot() instanceof Film film ? film : null;
    }

    /**
     * The {@link #relativeCoordinates} of the film the given value belongs to, or
     * {@link Point#ZERO} when the value isn't attached to a film. Never null, and
     * the returned point must not be mutated.
     */
    public static Point getRelativeCoordinates(BaseValue value)
    {
        Film film = getFilm(value);

        return film == null ? Point.ZERO : film.relativeCoordinates.get();
    }

    /**
     * @return Localized date/time for UI, or {@code null} if missing/legacy films without {@link #createdAt}.
     */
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
}