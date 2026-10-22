package mchorse.bbs_mod.cubic.ik;

import com.github.bsideup.jabel.Desugar;
import java.util.Objects;

import java.util.List;
import java.util.Map;

/**
 * IK chains keyed by their tip bone, plus controller bones: selectable debug markers
 * independent of any chain. Colors are keyed by the same bone, so a chain and a
 * controller on one bone share a color.
 */
@Desugar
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

    @Desugar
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

        @Override
        public boolean equals(Object object)
        {
            if (this == object)
            {
                return true;
            }

            if (!(object instanceof Chain))
            {
                return false;
            }

            Chain other = (Chain) object;

            return Objects.equals(this.tip, other.tip)
                && Objects.equals(this.target, other.target)
                && this.chainLength == other.chainLength
                && this.pole == other.pole
                && Objects.equals(this.poleTarget, other.poleTarget)
                && Float.compare(this.poleAngle, other.poleAngle) == 0
                && Float.compare(this.softness, other.softness) == 0
                && Float.compare(this.weight, other.weight) == 0
                && this.enabled == other.enabled
                && this.tipRotation == other.tipRotation
                && this.depenetrate == other.depenetrate;
        }
    }
}
