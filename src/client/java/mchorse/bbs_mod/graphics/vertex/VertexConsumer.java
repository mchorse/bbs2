package mchorse.bbs_mod.graphics.vertex;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public interface VertexConsumer
{
    VertexConsumer vertex(double x, double y, double z);

    VertexConsumer color(int red, int green, int blue, int alpha);

    VertexConsumer texture(float u, float v);

    VertexConsumer overlay(int u, int v);

    VertexConsumer light(int u, int v);

    VertexConsumer normal(float x, float y, float z);

    void next();

    void fixedColor(int red, int green, int blue, int alpha);

    void unfixColor();

    default VertexConsumer vertex(Matrix4f matrix, float x, float y, float z)
    {
        return this.vertex(matrix.m00() * x + matrix.m10() * y + matrix.m20() * z + matrix.m30(), matrix.m01() * x + matrix.m11() * y + matrix.m21() * z + matrix.m31(), matrix.m02() * x + matrix.m12() * y + matrix.m22() * z + matrix.m32());
    }

    default VertexConsumer color(float red, float green, float blue, float alpha)
    {
        return this.color((int) (red * 255F), (int) (green * 255F), (int) (blue * 255F), (int) (alpha * 255F));
    }

    default VertexConsumer color(int color)
    {
        return this.color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24);
    }

    default VertexConsumer overlay(int overlay)
    {
        return this.overlay(overlay & 65535, overlay >>> 16 & 65535);
    }

    default VertexConsumer light(int light)
    {
        return this.light(light & 65535, light >>> 16 & 65535);
    }

    default VertexConsumer normal(Matrix3f matrix, float x, float y, float z)
    {
        Vector3f normal = matrix.transform(x, y, z, new Vector3f());

        return this.normal(normal.x, normal.y, normal.z);
    }

    default void vertex(float x, float y, float z, float red, float green, float blue, float alpha, float u, float v, int overlay, int light, float normalX, float normalY, float normalZ)
    {
        this.vertex(x, y, z).color(red, green, blue, alpha).texture(u, v).overlay(overlay).light(light).normal(normalX, normalY, normalZ).next();
    }
}
