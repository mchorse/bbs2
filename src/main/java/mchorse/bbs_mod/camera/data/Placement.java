package mchorse.bbs_mod.camera.data;

import mchorse.bbs_mod.data.IDataSerializable;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;

import java.util.Objects;

public class Placement implements IDataSerializable<BaseType>
{
    public static final float HEIGHT = 1080F;

    public float windowX = 0.5F;
    public float windowY = 0.5F;
    public float anchorX = 0.5F;
    public float anchorY = 0.5F;
    public float offsetX;
    public float offsetY;
    public float scaleX = 1F;
    public float scaleY = 1F;
    public float rotation;

    public Placement()
    {}

    public Placement(float scale)
    {
        this.scaleX = scale;
        this.scaleY = scale;
    }

    public Placement copy()
    {
        Placement placement = new Placement();

        placement.set(this);

        return placement;
    }

    public void set(Placement placement)
    {
        this.windowX = placement.windowX;
        this.windowY = placement.windowY;
        this.anchorX = placement.anchorX;
        this.anchorY = placement.anchorY;
        this.offsetX = placement.offsetX;
        this.offsetY = placement.offsetY;
        this.scaleX = placement.scaleX;
        this.scaleY = placement.scaleY;
        this.rotation = placement.rotation;
    }

    @Override
    public boolean equals(Object obj)
    {
        if (obj instanceof Placement placement)
        {
            return this.windowX == placement.windowX
                && this.windowY == placement.windowY
                && this.anchorX == placement.anchorX
                && this.anchorY == placement.anchorY
                && this.offsetX == placement.offsetX
                && this.offsetY == placement.offsetY
                && this.scaleX == placement.scaleX
                && this.scaleY == placement.scaleY
                && this.rotation == placement.rotation;
        }

        return super.equals(obj);
    }

    @Override
    public int hashCode()
    {
        return Objects.hash(this.windowX, this.windowY, this.anchorX, this.anchorY, this.offsetX, this.offsetY, this.scaleX, this.scaleY, this.rotation);
    }

    @Override
    public BaseType toData()
    {
        MapType data = new MapType();

        data.putFloat("windowX", this.windowX);
        data.putFloat("windowY", this.windowY);
        data.putFloat("anchorX", this.anchorX);
        data.putFloat("anchorY", this.anchorY);
        data.putFloat("offsetX", this.offsetX);
        data.putFloat("offsetY", this.offsetY);
        data.putFloat("scaleX", this.scaleX);
        data.putFloat("scaleY", this.scaleY);
        data.putFloat("rotation", this.rotation);

        return data;
    }

    @Override
    public void fromData(BaseType data)
    {
        if (!data.isMap())
        {
            return;
        }

        MapType map = data.asMap();

        this.windowX = map.getFloat("windowX", 0.5F);
        this.windowY = map.getFloat("windowY", 0.5F);
        this.anchorX = map.getFloat("anchorX", 0.5F);
        this.anchorY = map.getFloat("anchorY", 0.5F);
        this.offsetX = map.getFloat("offsetX", 0F);
        this.offsetY = map.getFloat("offsetY", 0F);
        float scale = map.getFloat("scale", 1F);

        this.scaleX = map.getFloat("scaleX", scale);
        this.scaleY = map.getFloat("scaleY", scale);
        this.rotation = map.getFloat("rotation", 0F);
    }
}
