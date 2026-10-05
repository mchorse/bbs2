package mchorse.bbs_mod.cubic.physics;

import com.github.bsideup.jabel.Desugar;
import java.util.Objects;

import java.util.Map;

@Desugar
public record ModelPhysicsConfig(Map<String, Bone> bones, Wind wind)
{
    public static final float DEFAULT_WEIGHT = 1F;
    public static final float DEFAULT_STIFFNESS = 0F;
    public static final float DEFAULT_TURBULENCE = 0.5F;
    public static final float DEFAULT_TURBULENCE_SPEED = 1F;
    public static final float DEFAULT_TURBULENCE_SCALE = 1F;

    public ModelPhysicsConfig
    {
        if (wind == null)
        {
            wind = Wind.NONE;
        }
    }

    @Desugar
    public record Wind(float strength, float x, float y, float z, float turbulence, float turbulenceSpeed, float turbulenceScale)
    {
        public static final Wind NONE = new Wind(0F, 1F, 0F, 0F, DEFAULT_TURBULENCE, DEFAULT_TURBULENCE_SPEED, DEFAULT_TURBULENCE_SCALE);

        public Wind
        {
            strength = Math.max(0F, strength);
            turbulence = turbulence < 0F ? 0F : Math.min(turbulence, 1F);
            turbulenceSpeed = Math.max(0F, turbulenceSpeed);
            turbulenceScale = Math.max(0F, turbulenceScale);
        }

        public boolean active()
        {
            return this.strength > 0F && (this.x != 0F || this.y != 0F || this.z != 0F);
        }

        public boolean isDefault()
        {
            return this.equals(NONE);
        }

        @Override
        public boolean equals(Object object)
        {
            if (this == object)
            {
                return true;
            }

            if (!(object instanceof Wind))
            {
                return false;
            }

            Wind other = (Wind) object;

            return Float.compare(this.strength, other.strength) == 0
                && Float.compare(this.x, other.x) == 0
                && Float.compare(this.y, other.y) == 0
                && Float.compare(this.z, other.z) == 0
                && Float.compare(this.turbulence, other.turbulence) == 0
                && Float.compare(this.turbulenceSpeed, other.turbulenceSpeed) == 0
                && Float.compare(this.turbulenceScale, other.turbulenceScale) == 0;
        }
    }

    @Desugar
    public record Bone(String end, String targetBone, float gravity, float damping, float stiffness, int iterations, boolean relativeGravity, float relativeGravityRotateX, float relativeGravityRotateY, float relativeGravityRotateZ, boolean collisions, float radius, float weight)
    {
        public Bone
        {
            targetBone = targetBone == null ? "" : targetBone;
            stiffness = clamp01(stiffness);
            iterations = Math.max(1, iterations);
            radius = Math.max(0F, radius);
            weight = clamp01(weight);
        }

        public Bone(String end, String targetBone, float gravity, float damping, int iterations, boolean collisions, float radius)
        {
            this(end, targetBone, gravity, damping, DEFAULT_STIFFNESS, iterations, false, 0F, 0F, 0F, collisions, radius, DEFAULT_WEIGHT);
        }

        public Bone(String end, String targetBone, float gravity, float damping, int iterations, boolean relativeGravity, float relativeGravityRotateX, float relativeGravityRotateY, float relativeGravityRotateZ, boolean collisions, float radius)
        {
            this(end, targetBone, gravity, damping, DEFAULT_STIFFNESS, iterations, relativeGravity, relativeGravityRotateX, relativeGravityRotateY, relativeGravityRotateZ, collisions, radius, DEFAULT_WEIGHT);
        }

        public boolean hasRelativeGravityRotation()
        {
            return this.relativeGravityRotateX != 0F || this.relativeGravityRotateY != 0F || this.relativeGravityRotateZ != 0F;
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

            if (!(object instanceof Bone))
            {
                return false;
            }

            Bone other = (Bone) object;

            return Objects.equals(this.end, other.end)
                && Objects.equals(this.targetBone, other.targetBone)
                && Float.compare(this.gravity, other.gravity) == 0
                && Float.compare(this.damping, other.damping) == 0
                && Float.compare(this.stiffness, other.stiffness) == 0
                && this.iterations == other.iterations
                && this.relativeGravity == other.relativeGravity
                && Float.compare(this.relativeGravityRotateX, other.relativeGravityRotateX) == 0
                && Float.compare(this.relativeGravityRotateY, other.relativeGravityRotateY) == 0
                && Float.compare(this.relativeGravityRotateZ, other.relativeGravityRotateZ) == 0
                && this.collisions == other.collisions
                && Float.compare(this.radius, other.radius) == 0
                && Float.compare(this.weight, other.weight) == 0;
        }
    }
}
