package mchorse.bbs_mod.ui.framework.elements.input.keyframes;

import mchorse.bbs_mod.data.types.MapType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
public class KeyframeState
{
    /**
     * Selected keyframe indices per sheet id. Keyed rather than positional: the row
     * list is rebuilt as tracks come and go, and the curve editor's own list holds
     * only the track it edits, so a position means nothing across those.
     */
    public Map<String, List<Integer>> selected = new LinkedHashMap<>();

    /** View state: the axes, the open track and whatever the active graph adds. */
    public MapType extra = new MapType();
}
