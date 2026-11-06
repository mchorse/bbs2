package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.utils.clips.ClipContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Screen layers of a film frame, in clip layer order. A {@link Filter} changes
 * everything that comes before it in the list
 */
public interface Overlay
{
    public static List<Overlay> get(ClipContext context)
    {
        return context.clipData.get("overlays", ArrayList::new);
    }

    /**
     * Modifier clips apply the clips underneath once more, so an overlay can come twice in one frame
     */
    public static void add(ClipContext context, Overlay overlay)
    {
        List<Overlay> overlays = get(context);

        if (!overlays.contains(overlay))
        {
            overlays.add(overlay);
        }
    }
}
