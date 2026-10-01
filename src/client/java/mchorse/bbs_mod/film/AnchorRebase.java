package mchorse.bbs_mod.film;

import io.netty.util.collection.IntObjectMap;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.utils.Pair;
import org.joml.Matrix4f;
import org.joml.Vector3d;

public class AnchorRebase
{
    public static Anchor detach(IntObjectMap<IEntity> entities, IEntity entity, Replay replay, float transition, Anchor from, Vector3d position)
    {
        if (entity == null || replay == null || replay.relative.get())
        {
            return null;
        }

        double x = entity.getX();
        double y = entity.getY();
        double z = entity.getZ();
        Matrix4f basis = BaseFilmController.getMatrixForRenderWithRotation(entity, x, y, z, transition);
        Matrix4f fallback = new Matrix4f(basis);
        Pair<Matrix4f, Float> result = BaseFilmController.getTotalMatrix(entities, from, fallback, x, y, z, transition, 0);
        Matrix4f world = result.a == null ? fallback : result.a;

        if (!world.isFinite())
        {
            return null;
        }

        position.set(x + world.m30(), y + world.m31(), z + world.m32());
        basis.setTranslation(world.m30(), world.m31(), world.m32()).invert().mul(world);

        Anchor anchor = from.copy();

        anchor.replay = Anchor.NO_ATTACHMENT;
        anchor.attachment = "";
        anchor.transform.fromMatrix(basis);
        anchor.transform.translate.zero();

        return anchor;
    }

    public static boolean keepWorldTransform(IntObjectMap<IEntity> entities, IEntity entity, Replay replay, float transition, Anchor from, Anchor to)
    {
        if (entity == null || (replay != null && replay.relative.get()))
        {
            return false;
        }

        Anchor parent = to.copy();

        parent.transform.identity();

        Matrix4f world = getAnchorMatrix(entities, entity, transition, from.copy());
        Matrix4f target = getAnchorMatrix(entities, entity, transition, parent);

        if (!world.isFinite() || !target.isFinite() || Math.abs(target.determinant()) < 1E-9F)
        {
            return false;
        }

        Matrix4f transform = target.invert().mul(world);

        if (!transform.isFinite())
        {
            return false;
        }

        to.transform.fromMatrix(transform);

        return true;
    }

    private static Matrix4f getAnchorMatrix(IntObjectMap<IEntity> entities, IEntity entity, float transition, Anchor anchor)
    {
        Matrix4f defaultMatrix = BaseFilmController.getMatrixForRenderWithRotation(entity, 0D, 0D, 0D, transition);
        Pair<Matrix4f, Float> matrix = BaseFilmController.getTotalMatrix(entities, anchor, defaultMatrix, 0D, 0D, 0D, transition, 0);

        return matrix.a == null ? defaultMatrix : matrix.a;
    }
}
