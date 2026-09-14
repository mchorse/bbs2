package mchorse.bbs_mod.camera.values;

import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;

public class ValuePosition extends BaseValueBasic<Position>
{
    private static BaseType staticData(BaseType data)
    {
        return BaseType.isMap(data) && data.asMap().has("$anim") ? data.asMap().getMap("$anim").get("v") : data;
    }

    public ValuePosition(String id)
    {
        this(id, new Position());
    }

    public ValuePosition(String id, Position position)
    {
        super(id, position.copy());
    }

    @Override
    public void set(Position value, int flag)
    {
        super.set(value.copy(), flag);
    }

    @Override
    public BaseType toData()
    {
        return this.value.toData();
    }

    @Override
    public void fromData(BaseType data)
    {
        if (data.isMap())
        {
            MapType map = new MapType();

            map.put("point", staticData(data.asMap().get("point")));
            map.put("angle", staticData(data.asMap().get("angle")));

            this.value = new Position();
            this.value.fromData(map);
        }
    }
}
