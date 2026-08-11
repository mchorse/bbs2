package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.camera.values.ValuePoint;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.interps.Lerps;

import java.util.List;

public class LookClip extends EntityClip
{
    public final ValueBoolean atBlock = new ValueBoolean("at_block");
    public final ValuePoint block = new ValuePoint("block", new Point(0, 0, 0));

    public LookClip()
    {
        super();

        this.add(this.atBlock);
        this.add(this.block);
    }

    @Override
    public void applyClip(ClipContext context, Position position)
    {
        List<IEntity> entities = this.getEntities(context);

        boolean atBlock = this.atBlock.get();

        if (entities.isEmpty() && !atBlock)
        {
            return;
        }

        double x = 0;
        double y = 0;
        double z = 0;

        if (atBlock)
        {
            Point block = this.block.get();

            x = block.x;
            y = block.y;
            z = block.z;
        }
        else
        {
            double size = entities.size();

            for (IEntity entity : entities)
            {
                x += Lerps.lerp(entity.getPrevX(), entity.getX(), context.transition) / size;
                y += Lerps.lerp(entity.getPrevY(), entity.getY(), context.transition) / size;
                z += Lerps.lerp(entity.getPrevZ(), entity.getZ(), context.transition) / size;
            }

            /* Entities are in world space while the pipeline position is in film space */
            Point filmRelative = Film.getRelativeCoordinates(context.clips);

            x -= filmRelative.x;
            y -= filmRelative.y;
            z -= filmRelative.z;
        }

        Point point = this.offset.get();

        x += point.x;
        y += point.y;
        z += point.z;

        Angle angle = Angle.angle(x - position.point.x, y - position.point.y, z - position.point.z);

        position.angle.set(angle.yaw, angle.pitch);
    }

    @Override
    public Clip create()
    {
        return new LookClip();
    }
}
