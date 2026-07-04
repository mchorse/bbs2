package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.camera.values.ValueCurves;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;

import java.util.HashMap;
import java.util.Map;

public class CurveClip extends CameraClip
{
    public static final String SHADER_CURVES_PREFIX = "curve.";

    public static final String CHROMA_SKY_COLOR = "chroma_sky_color";

    public static boolean isColorChannelId(String id)
    {
        return CHROMA_SKY_COLOR.equals(id);
    }

    public final ValueCurves curves = new ValueCurves("curves");

    public static Map<String, Double> getValues(ClipContext context)
    {
        return context.clipData.get("curve_data", HashMap::new);
    }

    public static Map<String, Integer> getColorValues(ClipContext context)
    {
        return context.clipData.get("curve_color_data", HashMap::new);
    }

    public CurveClip()
    {
        this.add(this.curves);
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        Map<String, Double> values = getValues(context);
        Map<String, Integer> colorValues = getColorValues(context);

        /* Every present curve applies its current value (the animated one at the
         * playhead when it has a track, its static value otherwise) — the read
         * side treats a key's absence as "no override" */
        for (BaseKeyframeFactoryValue<?> curve : this.curves.getAllCurves())
        {
            if (curve instanceof ValueColor color)
            {
                colorValues.put(color.getId(), color.get().getARGBColor());
            }
            else if (curve instanceof ValueDouble number)
            {
                values.put(number.getId(), number.get());
            }
        }
    }

    @Override
    protected Clip create()
    {
        return new CurveClip();
    }
}
