package mchorse.bbs_mod.ui.dashboard.textures;

public class ProjectedBrush
{
    public static int texturePixel(float uv, int size)
    {
        if (!Float.isFinite(uv) || size <= 0)
        {
            return -1;
        }

        return Math.min(size - 1, (int) Math.floor((uv - Math.floor(uv)) * size));
    }
}
