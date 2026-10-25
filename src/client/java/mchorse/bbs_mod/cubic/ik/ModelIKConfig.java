package mchorse.bbs_mod.cubic.ik;

import java.util.List;
import java.util.Map;

/**
 * IK chains keyed by their tip bone, plus controller bones: selectable debug markers
 * independent of any chain. Colors are keyed by the same bone, so a chain and a
 * controller on one bone share a color.
 */
public record ModelIKConfig(List<Chain> chains, List<String> controllers, Map<String, Integer> colors)
{
    public static final int DEFAULT_COLOR = 0xFFFFFF;
    public static final float DEFAULT_WEIGHT = 1F;
    public static final String DEFAULT_POLE_TARGET = "";
    public static final float DEFAULT_POLE_ANGLE = 0F;
    public static final float DEFAULT_SOFTNESS = 0.05F;
    public static final int DEFAULT_CHAIN_LENGTH = 0;
    public static final boolean DEFAULT_TIP_ROTATION = false;
    public static final boolean DEFAULT_DEPENETRATE = false;

    public record Chain(String tip, String target, int chainLength, boolean pole, String poleTarget, float poleAngle, float softness, float weight, boolean enabled, boolean tipRotation, boolean depenetrate)
    {
        public Chain
        {
            tip = tip == null ? "" : tip;
            target = target == null ? "" : target;
            poleTarget = poleTarget == null ? "" : poleTarget;
            chainLength = Math.max(0, chainLength);
            softness = clamp01(softness);
            weight = clamp01(weight);
        }

        private static float clamp01(float value)
        {
            if (value < 0F)
            {
                return 0F;
            }

            return Math.min(value, 1F);
        }
    }
}
