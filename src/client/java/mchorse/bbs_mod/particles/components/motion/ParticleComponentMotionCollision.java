package mchorse.bbs_mod.particles.components.motion;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.math.Operation;
import mchorse.bbs_mod.math.molang.MolangException;
import mchorse.bbs_mod.math.molang.MolangParser;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.particles.components.IComponentParticleUpdate;
import mchorse.bbs_mod.particles.components.ParticleComponentBase;
import mchorse.bbs_mod.particles.emitter.Particle;
import mchorse.bbs_mod.particles.emitter.ParticleEmitter;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3d;

import java.util.Collections;
import java.util.List;
import net.minecraft.world.World;

public class ParticleComponentMotionCollision extends ParticleComponentBase implements IComponentParticleUpdate
{
    public MolangExpression enabled = MolangParser.ONE;
    public float collisionDrag = 0;
    public float bounciness = 1;
    public float radius = 0.01F;
    public boolean expireOnImpact;

    /* Runtime options */
    private Vector3d previous = new Vector3d();
    private Vector3d current = new Vector3d();

    private static Vec3d clipMovement(World world, AxisAlignedBB box, double x, double y, double z)
    {
        List<AxisAlignedBB> collisions = world.getCollisionBoxes(null, box.expand(x, y, z));

        for (AxisAlignedBB obstacle : collisions)
        {
            y = obstacle.calculateYOffset(box, y);
        }

        box = box.offset(0D, y, 0D);

        for (AxisAlignedBB obstacle : collisions)
        {
            x = obstacle.calculateXOffset(box, x);
        }

        box = box.offset(x, 0D, 0D);

        for (AxisAlignedBB obstacle : collisions)
        {
            z = obstacle.calculateZOffset(box, z);
        }

        return new Vec3d(x, y, z);
    }

    @Override
    public BaseType toData()
    {
        MapType object = new MapType();

        if (MolangExpression.isZero(this.enabled))
        {
            return object;
        }

        if (!MolangExpression.isOne(this.enabled)) object.put("enabled", this.enabled.toData());
        if (this.collisionDrag != 0) object.putFloat("collision_drag", this.collisionDrag);
        if (this.bounciness != 1) object.putFloat("coefficient_of_restitution", this.bounciness);
        if (this.radius != 0.01F) object.putFloat("collision_radius", this.radius);
        if (this.expireOnImpact) object.putBool("expire_on_contact", true);

        return object;
    }

    @Override
    public ParticleComponentBase fromData(BaseType data, MolangParser parser) throws MolangException
    {
        if (!data.isMap())
        {
            return super.fromData(data, parser);
        }

        MapType map = data.asMap();

        if (map.has("enabled")) this.enabled = parser.parseDataSilently(map.get("enabled"));
        if (map.has("collision_drag")) this.collisionDrag = map.getFloat("collision_drag");
        if (map.has("coefficient_of_restitution")) this.bounciness = map.getFloat("coefficient_of_restitution");
        if (map.has("collision_radius")) this.radius = map.getFloat("collision_radius");
        if (map.has("expire_on_contact")) this.expireOnImpact = map.getBool("expire_on_contact");

        return super.fromData(map, parser);
    }

    @Override
    public void update(ParticleEmitter emitter, Particle particle)
    {
        if (emitter.world == null)
        {
            return;
        }

        if (!particle.manualPosition && Operation.equals(this.enabled.get(), 1))
        {
            float r = this.radius;

            this.previous.set(particle.getGlobalPosition(emitter, particle.prevPosition));
            this.current.set(particle.getGlobalPosition(emitter));

            Vector3d prev = this.previous;
            Vector3d now = this.current;

            double x = now.x - prev.x;
            double y = now.y - prev.y;
            double z = now.z - prev.z;
            boolean veryBig = Math.abs(x) > 10 || Math.abs(y) > 10 || Math.abs(z) > 10;

            if (veryBig)
            {
                return;
            }

            AxisAlignedBB box = new AxisAlignedBB(prev.x - r, prev.y - r, prev.z - r, prev.x + r, prev.y + r, prev.z + r);
            Vec3d vec = clipMovement(emitter.world, box, x, y, z);

            if (vec.x != x || vec.y != y || vec.z != z)
            {
                if (this.expireOnImpact)
                {
                    particle.setDead();

                    return;
                }

                if (particle.relativePosition)
                {
                    particle.relativePosition = false;
                    particle.prevPosition.set(prev);
                }

                now.set(prev).add(vec.x, vec.y, vec.z);

                if (vec.y != y)
                {
                    particle.accelerationFactor.y *= -this.bounciness;
                }

                if (vec.x != x)
                {
                    particle.accelerationFactor.x *= -this.bounciness;
                }

                if (vec.z != z)
                {
                    particle.accelerationFactor.z *= -this.bounciness;
                }

                particle.position.set(now);
                particle.dragFactor += this.collisionDrag;
            }
        }
    }

    @Override
    public int getSortingIndex()
    {
        return 50;
    }
}