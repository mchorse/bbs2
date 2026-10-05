package mchorse.bbs_mod.graphics;

import org.joml.Quaternionf;

public enum RotationAxis
{
    POSITIVE_X(1F, 0F, 0F),
    POSITIVE_Y(0F, 1F, 0F),
    POSITIVE_Z(0F, 0F, 1F),
    NEGATIVE_X(-1F, 0F, 0F),
    NEGATIVE_Y(0F, -1F, 0F),
    NEGATIVE_Z(0F, 0F, -1F);

    private final float x;
    private final float y;
    private final float z;

    RotationAxis(float x, float y, float z)
    {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public Quaternionf rotation(float radians)
    {
        return new Quaternionf().rotationAxis(radians, this.x, this.y, this.z);
    }

    public Quaternionf rotationDegrees(float degrees)
    {
        return this.rotation((float) Math.toRadians(degrees));
    }
}
