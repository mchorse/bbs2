package mchorse.bbs_mod.ui.dashboard.textures;

import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelQuad;
import mchorse.bbs_mod.cubic.data.model.ModelVertex;
import mchorse.bbs_mod.utils.pose.Pose;
import org.joml.Matrix3x2d;
import org.joml.Vector2d;
import org.joml.Vector2f;

import java.util.IdentityHashMap;
import java.util.Map;

public class ModelPaintMirror
{
    private final Map<ModelCube, ModelCube> cubes = new IdentityHashMap<>();
    private final Map<ModelQuad, Face> faces = new IdentityHashMap<>();

    private static ModelCube findCube(ModelGroup group, ModelCube source, ModelGroup opposite)
    {
        ModelCube result = null;
        float closest = Float.POSITIVE_INFINITY;

        for (ModelCube candidate : opposite.cubes)
        {
            if (!source.size.equals(candidate.size, 0.0001F))
            {
                continue;
            }

            float x = source.origin.x + source.size.x / 2F - group.initial.translate.x + candidate.origin.x + candidate.size.x / 2F - opposite.initial.translate.x;
            float y = source.origin.y + source.size.y / 2F - group.initial.translate.y - candidate.origin.y - candidate.size.y / 2F + opposite.initial.translate.y;
            float z = source.origin.z + source.size.z / 2F - group.initial.translate.z - candidate.origin.z - candidate.size.z / 2F + opposite.initial.translate.z;
            float inflate = source.inflate - candidate.inflate;
            float distance = x * x + y * y + z * z + inflate * inflate;

            if (distance < closest)
            {
                closest = distance;
                result = candidate;
            }
        }

        return result;
    }

    private static Matrix3x2d uvMatrix(ModelQuad face, boolean mirrored)
    {
        Vector2f origin = face.vertices.get(mirrored ? 1 : 0).uv;
        Vector2f horizontal = face.vertices.get(mirrored ? 0 : 1).uv;
        Vector2f vertical = face.vertices.get(mirrored ? 2 : 3).uv;

        return new Matrix3x2d(horizontal.x - origin.x, horizontal.y - origin.y, vertical.x - origin.x, vertical.y - origin.y, origin.x, origin.y);
    }

    private static double pixelEdge(double uv, int size)
    {
        double pixel = uv * size;
        double rounded = Math.rint(pixel);

        return Math.abs(pixel - rounded) <= Math.ulp((float) pixel) * 4D ? rounded : pixel;
    }

    public ModelPaintMirror(Model model, Map<String, String> flippedParts)
    {
        for (ModelGroup group : model.getOrderedGroups())
        {
            String partner = Pose.getFlipPartner(flippedParts, group.id);
            ModelGroup opposite = partner == null ? group : model.getGroup(partner);

            if (opposite == null)
            {
                continue;
            }

            for (ModelCube cube : group.cubes)
            {
                ModelCube target = findCube(group, cube, opposite);

                if (target != null)
                {
                    this.cubes.put(cube, target);
                }
            }
        }
    }

    public Face getFace(Object part, int primitive)
    {
        if (!(part instanceof ModelCube cube))
        {
            return null;
        }

        ModelCube target = this.cubes.get(cube);
        ModelQuad source = ModelPaintFill.getFace(cube, primitive);

        if (source == null || target == null)
        {
            return null;
        }

        if (!this.faces.containsKey(source))
        {
            Face result = null;

            for (ModelQuad face : target.quads)
            {
                if (face.vertices.size() == 4 && face.normal.x == -source.normal.x && face.normal.y == source.normal.y && face.normal.z == source.normal.z)
                {
                    Matrix3x2d from = uvMatrix(source, false);
                    Matrix3x2d to = uvMatrix(face, true);

                    if (from.determinant() != 0D && to.determinant() != 0D)
                    {
                        result = new Face(source, from, to);
                    }

                    break;
                }
            }

            this.faces.put(source, result);
        }

        return this.faces.get(source);
    }

    public static class Face
    {
        private final Matrix3x2d forward;
        private final Matrix3x2d inverse;
        private double minU = Double.POSITIVE_INFINITY;
        private double minV = Double.POSITIVE_INFINITY;
        private double maxU = Double.NEGATIVE_INFINITY;
        private double maxV = Double.NEGATIVE_INFINITY;

        private Face(ModelQuad source, Matrix3x2d from, Matrix3x2d to)
        {
            this.forward = new Matrix3x2d(to).mul(new Matrix3x2d(from).invert());
            this.inverse = new Matrix3x2d(from).mul(new Matrix3x2d(to).invert());

            for (ModelVertex vertex : source.vertices)
            {
                this.minU = Math.min(this.minU, vertex.uv.x);
                this.minV = Math.min(this.minV, vertex.uv.y);
                this.maxU = Math.max(this.maxU, vertex.uv.x);
                this.maxV = Math.max(this.maxV, vertex.uv.y);
            }
        }

        public void visitBrush(int x, int y, int tileX, int tileY, int size, int width, int height, MirroredPixel consumer)
        {
            int left = (size - 1) / 2;
            int right = size / 2;
            double minU = Math.max(this.minU, tileX + (x - left) / (double) width);
            double minV = Math.max(this.minV, tileY + (y - left) / (double) height);
            double maxU = Math.min(this.maxU, tileX + (x + right + 1) / (double) width);
            double maxV = Math.min(this.maxV, tileY + (y + right + 1) / (double) height);

            if (minU >= maxU || minV >= maxV)
            {
                return;
            }

            Vector2d first = this.forward.transformPosition(minU, minV, new Vector2d());
            Vector2d last = this.forward.transformPosition(maxU, maxV, new Vector2d());
            int startX = (int) Math.floor(pixelEdge(Math.min(first.x, last.x), width));
            int startY = (int) Math.floor(pixelEdge(Math.min(first.y, last.y), height));
            int endX = (int) Math.ceil(pixelEdge(Math.max(first.x, last.x), width));
            int endY = (int) Math.ceil(pixelEdge(Math.max(first.y, last.y), height));
            Vector2d source = new Vector2d();

            for (int py = startY; py < endY; py++)
            {
                for (int px = startX; px < endX; px++)
                {
                    this.inverse.transformPosition((px + 0.5D) / width, (py + 0.5D) / height, source);

                    if (source.x < minU || source.y < minV || source.x >= maxU || source.y >= maxV)
                    {
                        continue;
                    }

                    int sx = (int) Math.floor(pixelEdge(source.x - tileX, width));
                    int sy = (int) Math.floor(pixelEdge(source.y - tileY, height));

                    consumer.accept(Math.floorMod(px, width), Math.floorMod(py, height), sx, sy);
                }
            }
        }
    }

    @FunctionalInterface
    public interface MirroredPixel
    {
        void accept(int x, int y, int sourceX, int sourceY);
    }
}
