package mchorse.bbs_mod.cubic.model;

import mchorse.bbs_mod.data.IDataSerializable;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.data.types.StringType;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.pose.Transform;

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

            this.transform.fromData(map.getMap("transform"));
            this.transform.toRad();
            this.group = map.getString("group");
        }
    }
}
