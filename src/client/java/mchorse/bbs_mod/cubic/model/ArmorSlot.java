package mchorse.bbs_mod.cubic.model;

import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.IDataSerializable;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.data.types.StringType;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Vector3f;

public class ArmorSlot implements IDataSerializable
{
    public String group = "";
    public final Transform transform = new Transform();

    @Override
    public BaseType toData()
    {
        /* fromData accepts a bare group name shorthand, so an untransformed slot writes back as one */
        if (this.transform.isDefault())
        {
            return new StringType(this.group);
        }

        MapType map = new MapType();
        Transform degrees = this.transform.copy();

        /* the file stores rotation in degrees, fromData converts to radians */
        degrees.rotate.x = MathUtils.toDeg(degrees.rotate.x);
        degrees.rotate.y = MathUtils.toDeg(degrees.rotate.y);
        degrees.rotate.z = MathUtils.toDeg(degrees.rotate.z);

        map.putString("group", this.group);
        map.put("transform", degrees.toData());

        return map;
    }

    @Override
    public void fromData(BaseType data)
    {
        if (data.isString())
        {
            this.transform.identity();
            this.group = data.asString();
        }
        else if (data.isMap())
        {
            MapType map = data.asMap();

            /* the file stores rotation in degrees; converted on a copy BEFORE
             * fromData, whose legacy r2 fold is matrix math and needs radians */
            MapType transformData = map.getMap("transform").copy().asMap();

            toRad(transformData, "r");
            toRad(transformData, "r2");

            this.transform.fromData(transformData);
            this.group = map.getString("group");
        }
    }

    private static void toRad(MapType transformData, String key)
    {
        if (transformData.has(key))
        {
            Vector3f rotation = DataStorageUtils.vector3fFromData(transformData.getList(key));

            rotation.set(MathUtils.toRad(rotation.x), MathUtils.toRad(rotation.y), MathUtils.toRad(rotation.z));
            transformData.put(key, DataStorageUtils.vector3fToData(rotation));
        }
    }
}
