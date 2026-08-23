package mchorse.bbs_mod.camera;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

public class CameraUtils
{
    /**
     * Vertical scale of a projection (perspective: {@code 1/tan(fov/2)};
     * ortho: {@code 2/viewHeight}). Minecraft bakes camera roll into the
     * projection as a post-multiplied Z rotation ({@code P * Rz}), so
     * {@code m11} becomes {@code cos(roll) * yScale}. The clip-Y row length
     * is invariant under that rotation.
     */
    public static float getVerticalProjectionScale(Matrix4f projection)
    {
        float y = (float) Math.sqrt(projection.m01() * projection.m01() + projection.m11() * projection.m11());

        return Math.max(1.0E-6F, y);
    }

    public static Vector3f getMouseDirection(Matrix4f projection, Matrix4f view, int mx, int my, int vx, int vy, int vw, int vh)
    {
        mx -= vx;
        my -= vy;

        float w2 = vw / 2F;
        float h2 = vh / 2F;

        float x = (mx - w2) / w2;
        float y = (-my + h2) / h2;

        return getMouseDirection(projection, view, x, y);
    }

    public static Vector3f getMouseDirection(Matrix4f projection, Matrix4f view, float mx, float my)
    {
        Matrix4f matrix4f = new Matrix4f(projection);

        matrix4f.mul(view);
        matrix4f.invert();

        Vector4f forward = new Vector4f(mx, my, 0, 1);

        matrix4f.transform(forward);

        return new Vector3f(forward.x, forward.y, forward.z);
    }
}
