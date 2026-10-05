package mchorse.bbs_mod.cubic.constraints;

import com.github.bsideup.jabel.Desugar;

import java.util.Map;

@Desugar
public record ModelConstraintsConfig(Map<String, BoneConstraint> bones)
{
    @Desugar
    public record BoneConstraint(boolean enabled, float minX, float minY, float minZ, float maxX, float maxY, float maxZ)
    {

        @Override
        public boolean equals(Object object)
        {
            if (this == object)
            {
                return true;
            }

            if (!(object instanceof BoneConstraint))
            {
                return false;
            }

            BoneConstraint other = (BoneConstraint) object;

            return this.enabled == other.enabled
                && Float.compare(this.minX, other.minX) == 0
                && Float.compare(this.minY, other.minY) == 0
                && Float.compare(this.minZ, other.minZ) == 0
                && Float.compare(this.maxX, other.maxX) == 0
                && Float.compare(this.maxY, other.maxY) == 0
                && Float.compare(this.maxZ, other.maxZ) == 0;
        }
    }
}
