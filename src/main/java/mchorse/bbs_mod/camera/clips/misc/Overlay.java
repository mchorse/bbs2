package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.utils.clips.ClipContext;

import java.util.ArrayList;
import java.util.List;

public interface Overlay
{
    public static List<Overlay> get(ClipContext context)
    {
        return context.clipData.get("overlays", ArrayList::new);
    }
}
