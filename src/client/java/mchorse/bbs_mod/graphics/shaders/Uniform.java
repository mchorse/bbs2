package mchorse.bbs_mod.graphics.shaders;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL20;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

public class Uniform
{
    private final int location;
    private final String type;
    private final int count;
    private final FloatBuffer floats;
    private final IntBuffer integers;

    public Uniform(int program, String name, String type, int count)
    {
        this.location = GL20.glGetUniformLocation(program, name);
        this.type = type;
        this.count = count;
        this.floats = BufferUtils.createFloatBuffer(count);
        this.integers = BufferUtils.createIntBuffer(count);
    }

    public void set(float... values)
    {
        this.floats.clear();
        this.integers.clear();

        for (int i = 0; i < this.count; i++)
        {
            float value = values[Math.min(i, values.length - 1)];

            this.floats.put(value);
            this.integers.put((int) value);
        }

        this.floats.flip();
        this.integers.flip();
    }

    public void set(int value)
    {
        this.set((float) value);
        this.integers.put(0, value);
    }

    public void set(Matrix4f matrix)
    {
        matrix.get(this.floats);
    }

    public void set(Matrix3f matrix)
    {
        matrix.get(this.floats);
    }

    public void set(Vector3f vector)
    {
        this.set(vector.x, vector.y, vector.z);
    }

    public int getInt()
    {
        return this.integers.get(0);
    }

    public void upload()
    {
        if (this.location < 0)
        {
            return;
        }

        if (this.type.equals("matrix4x4")) GL20.glUniformMatrix4(this.location, false, this.floats);
        else if (this.type.equals("matrix3x3")) GL20.glUniformMatrix3(this.location, false, this.floats);
        else if (this.type.equals("matrix2x2")) GL20.glUniformMatrix2(this.location, false, this.floats);
        else if (this.type.equals("int"))
        {
            if (this.count == 2) GL20.glUniform2(this.location, this.integers);
            else if (this.count == 3) GL20.glUniform3(this.location, this.integers);
            else if (this.count == 4) GL20.glUniform4(this.location, this.integers);
            else GL20.glUniform1(this.location, this.integers);
        }
        else
        {
            /* More than four values is a scalar array (float Parameters[8]), same as vanilla's GlUniform */
            if (this.count == 2) GL20.glUniform2(this.location, this.floats);
            else if (this.count == 3) GL20.glUniform3(this.location, this.floats);
            else if (this.count == 4) GL20.glUniform4(this.location, this.floats);
            else GL20.glUniform1(this.location, this.floats);
        }
    }
}
