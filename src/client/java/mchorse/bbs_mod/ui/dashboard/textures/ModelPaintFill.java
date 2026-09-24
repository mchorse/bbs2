package mchorse.bbs_mod.ui.dashboard.textures;

import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelQuad;
import mchorse.bbs_mod.cubic.data.model.ModelVertex;

import java.util.BitSet;
import java.util.List;

public class ModelPaintFill
{
    public static ModelQuad getFace(ModelCube cube, int primitive)
    {
        if (primitive < 0)
        {
            return null;
        }

        for (ModelQuad quad : cube.quads)
        {
            if (quad.vertices.size() == 4)
            {
                if (primitive < 2)
                {
                    return quad;
                }

                primitive -= 2;
            }
        }

        return null;
    }

    public static BitSet createMask(List<ModelQuad> faces, int width, int height)
    {
        BitSet mask = new BitSet();

        if (width <= 0 || height <= 0)
        {
            return mask;
        }

        for (ModelQuad face : faces)
        {
            if (face.vertices.size() != 4)
            {
                continue;
            }

            float minU = Float.POSITIVE_INFINITY;
            float minV = Float.POSITIVE_INFINITY;
            float maxU = Float.NEGATIVE_INFINITY;
            float maxV = Float.NEGATIVE_INFINITY;

            for (ModelVertex vertex : face.vertices)
            {
                minU = Math.min(minU, vertex.uv.x);
                minV = Math.min(minV, vertex.uv.y);
                maxU = Math.max(maxU, vertex.uv.x);
                maxV = Math.max(maxV, vertex.uv.y);
            }

            if (!Float.isFinite(minU) || !Float.isFinite(minV) || !Float.isFinite(maxU) || !Float.isFinite(maxV) || minU >= maxU || minV >= maxV)
            {
                continue;
            }

            int minX = (int) Math.floor(snapPixelEdge(minU, width));
            int minY = (int) Math.floor(snapPixelEdge(minV, height));
            int columns = (int) Math.min(width, Math.ceil(snapPixelEdge(maxU, width)) - minX);
            int rows = (int) Math.min(height, Math.ceil(snapPixelEdge(maxV, height)) - minY);
            int startX = Math.floorMod(minX, width);
            int startY = Math.floorMod(minY, height);
            int endX = Math.min(width, startX + columns);

            for (int y = 0; y < rows; y++)
            {
                int row = ((startY + y) % height) * width;

                mask.set(row + startX, row + endX);

                if (startX + columns > width)
                {
                    mask.set(row, row + startX + columns - width);
                }
            }
        }

        return mask;
    }

    private static double snapPixelEdge(float uv, int size)
    {
        float pixel = uv * size;
        double rounded = Math.rint(pixel);

        return Math.abs(pixel - rounded) <= Math.ulp(pixel) * 2D ? rounded : pixel;
    }
}
