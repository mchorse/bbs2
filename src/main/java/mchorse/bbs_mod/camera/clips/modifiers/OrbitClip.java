package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.joml.Matrices;
import org.joml.Vector3f;

import java.util.List;

public class OrbitClip extends EntityClip
{
    public final ValueBoolean copy = new ValueBoolean("copy");
    public final ValueFloat distance = new ValueFloat("distance", 0F);
    public final ValueFloat yaw = new ValueFloat("yaw", 0F);
    public final ValueFloat pitch = new ValueFloat("pitch", 0F);

    public OrbitClip()
    {
        super();

        this.add(this.copy);
        this.add(this.distance);
        this.add(this.yaw);
        this.add(this.pitch);
    }

    @Override
    public void applyClip(ClipContext context, Position position)
    {
        List<IEntity> entities = this.getEntities(context);

        if (entities.isEmpty())
        {
            return;
        }

        float yaw = this.yaw.get();
        float pitch = this.pitch.get();
        float distance = this.distance.get();

        IEntity entity = entities.get(0);
        Vector3f direction = Matrices.rotation(MathUtils.toRad(pitch), MathUtils.toRad(-yaw));

        if (this.copy.get())
        {
            float entityYaw = Lerps.lerp(entity.getPrevHeadYaw(), entity.getHeadYaw(), context.transition);
            float entityPitch = -Lerps.lerp(entity.getPrevPitch(), entity.getPitch(), context.transition);

            Matrices.rotate(direction, MathUtils.toRad(-entityPitch), MathUtils.toRad(-entityYaw));
        }

        double x = Lerps.lerp(entity.getPrevX(), entity.getX(), context.transition) + this.x.get();
        double y = Lerps.lerp(entity.getPrevY(), entity.getY(), context.transition) + this.y.get();
        double z = Lerps.lerp(entity.getPrevZ(), entity.getZ(), context.transition) + this.z.get();

        /* The entity is in world space while the pipeline position is in film space */
        Point filmRelative = Film.getRelativeCoordinates(context.clips);

        x -= filmRelative.x;
        y -= filmRelative.y;
        z -= filmRelative.z;

        direction.mul(distance);

        double fX = x + direction.x;
        double fY = y + direction.y;
        double fZ = z + direction.z;
        Angle angle = Angle.angle(x - fX, y - fY, z - fZ);

        position.point.set(fX, fY, fZ);
        position.angle.set(angle.yaw, angle.pitch);
    }

    @Override
    public Clip create()
    {
        return new OrbitClip();
    }
}