package mchorse.bbs_mod.camera.clips.misc;

import org.joml.Vector2f;

public class OverlayBox
{
    public float x;
    public float y;
    public float w;
    public float h;

    public float unitWidth;
    public float pivotX;
    public float pivotY;
    public float rotation;

    public void set(float x, float y, float w, float h, float unitWidth, float pivotX, float pivotY, float rotation)
    {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.unitWidth = unitWidth;
        this.pivotX = pivotX;
        this.pivotY = pivotY;
        this.rotation = rotation;
    }

    public void set(OverlayBox box)
    {
        this.set(box.x, box.y, box.w, box.h, box.unitWidth, box.pivotX, box.pivotY, box.rotation);
    }

    public Vector2f toWorld(float x, float y, Vector2f result)
    {
        double angle = Math.toRadians(this.rotation);
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        float dx = this.x + x - this.pivotX;
        float dy = this.y + y - this.pivotY;

        return result.set(this.pivotX + dx * cos - dy * sin, this.pivotY + dx * sin + dy * cos);
    }

    public Vector2f toLocal(float x, float y, Vector2f result)
    {
        double angle = Math.toRadians(this.rotation);
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        float dx = x - this.pivotX;
        float dy = y - this.pivotY;

        return result.set(this.pivotX - this.x + dx * cos + dy * sin, this.pivotY - this.y - dx * sin + dy * cos);
    }
}
