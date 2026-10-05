package mchorse.bbs_mod.graphics;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayDeque;
import java.util.Deque;

public class MatrixStack
{
    private final Deque<Entry> stack = new ArrayDeque<>();

    public MatrixStack()
    {
        this.stack.addLast(new Entry(new Matrix4f(), new Matrix3f()));
    }

    public void translate(double x, double y, double z)
    {
        this.peek().positionMatrix.translate((float) x, (float) y, (float) z);
    }

    public void scale(float x, float y, float z)
    {
        Entry entry = this.peek();

        entry.positionMatrix.scale(x, y, z);

        if (x == y && y == z)
        {
            if (x < 0F)
            {
                entry.normalMatrix.scale(-1F);
            }

            return;
        }

        float inverseX = x == 0F ? 0F : 1F / x;
        float inverseY = y == 0F ? 0F : 1F / y;
        float inverseZ = z == 0F ? 0F : 1F / z;
        float factor = (float) Math.cbrt(Math.abs(x * y * z));

        entry.normalMatrix.scale(inverseX * factor, inverseY * factor, inverseZ * factor);
    }

    public void multiply(Quaternionf quaternion)
    {
        this.peek().positionMatrix.rotate(quaternion);
        this.peek().normalMatrix.rotate(quaternion);
    }

    public void multiply(Quaternionf quaternion, float x, float y, float z)
    {
        this.peek().positionMatrix.rotateAround(quaternion, x, y, z);
        this.peek().normalMatrix.rotate(quaternion);
    }

    public void multiplyPositionMatrix(Matrix4f matrix)
    {
        this.peek().positionMatrix.mul(matrix);
    }

    public void push()
    {
        Entry entry = this.peek();

        this.stack.addLast(new Entry(new Matrix4f(entry.positionMatrix), new Matrix3f(entry.normalMatrix)));
    }

    public void pop()
    {
        if (this.isEmpty())
        {
            throw new IllegalStateException("Cannot pop the root matrix");
        }

        this.stack.removeLast();
    }

    public Entry peek()
    {
        return this.stack.getLast();
    }

    public boolean isEmpty()
    {
        return this.stack.size() == 1;
    }

    public void loadIdentity()
    {
        this.peek().positionMatrix.identity();
        this.peek().normalMatrix.identity();
    }

    public static class Entry
    {
        private final Matrix4f positionMatrix;
        private final Matrix3f normalMatrix;

        public Entry(Matrix4f positionMatrix, Matrix3f normalMatrix)
        {
            this.positionMatrix = positionMatrix;
            this.normalMatrix = normalMatrix;
        }

        public Matrix4f getPositionMatrix()
        {
            return this.positionMatrix;
        }

        public Matrix3f getNormalMatrix()
        {
            return this.normalMatrix;
        }
    }
}
