package mchorse.bbs_mod.utils.presets.converters;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.presets.PresetManager;

/**
 * A conversion layer for presets.
 *
 * Presets are saved by whatever version of the mod was running at the time, so
 * their data can be shaped for a format the current code no longer reads.
 * Converters registered on a {@link PresetManager} get a chance to bring that
 * data up to date on the way in, leaving the file on disk as it was saved.
 *
 * Presets carry no version stamp (the ones that need converting were written
 * long before this layer existed), so a converter recognizes its input by the
 * data's own shape — the same approach {@code Film.validateFormat} takes with
 * stampless films.
 */
public interface IPresetConverter
{
    /**
     * Whether the given preset data was saved in the older format this
     * converter handles, so that data which is already current is left alone.
     */
    public boolean isOld(MapType data);

    /**
     * Convert data that {@link #isOld(MapType)} accepted into the shape the
     * current code reads. Anything the converter doesn't recognize must be
     * carried over untouched — a preset can mix old and current entries — and
     * converting twice must give the same result as converting once.
     */
    public MapType convert(MapType data);
}
