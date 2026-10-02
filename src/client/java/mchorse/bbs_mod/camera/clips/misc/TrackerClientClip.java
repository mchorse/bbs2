package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.modifiers.TrackerClip;
import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.utils.MatrixUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import org.joml.Matrix3d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.List;

public class TrackerClientClip extends TrackerClip
{
    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        List<IEntity> entities = this.getEntities(context);

        if (entities.isEmpty())
        {
            return;
        }

        IEntity entity = entities.get(0);
        Form form = entity == null ? null : entity.getForm();

        if (form == null)
        {
            return;
        }

        MatrixCache map = FormUtilsClient.getRenderer(form).collectMatrices(entity, context.transition);
        Vector3f relativeFormPos = new Vector3f();
        String targetGroup = this.group.get();

        if (!map.has(targetGroup))
        {
            return;
        }

        Point filmRelative = Film.getRelativeCoordinates(context.clips);
        double refX = position.point.x + filmRelative.x;
        double refY = position.point.y + filmRelative.y;
        double refZ = position.point.z + filmRelative.z;

        Matrix4f formTransform = BaseFilmController.getMatrixForRenderWithRotation(entity, refX, refY, refZ, context.transition);
        Pair<Matrix4f, Float> totalMatrix = BaseFilmController.getTotalMatrix(((CameraClipContext) context).entities, BaseFilmController.getAnchor(entity), formTransform, refX, refY, refZ, context.transition, 0);

        if (totalMatrix.a != null)
        {
            formTransform = totalMatrix.a;
        }

        formTransform.mul(map.get(targetGroup).matrix());
        formTransform.getTranslation(relativeFormPos);

        Matrix3d trackerRot = new Matrix3d(formTransform);
        /* Offset in local tracker space so rotation/scale of the tracker form apply to it */
        Vector3d relativeTrackerPos = new Vector3d(this.x.get(), this.y.get(), this.z.get());

        trackerRot.transform(relativeTrackerPos);
        relativeTrackerPos.add(relativeFormPos);

        Vector3d currentCamPos = new Vector3d(position.point.x, position.point.y, position.point.z);
        Vector3d newAngle = new Vector3d();
        Vector3d newPosition = new Vector3d();

        if (this.lookAt.get())
        {
            /* Look-at: offset is local to the tracker (like offsetting the tracker form) */
            Angle lookAtAngle = Angle.angle(relativeTrackerPos.x, relativeTrackerPos.y, relativeTrackerPos.z);

            newAngle
                .set(lookAtAngle.pitch, lookAtAngle.yaw, lookAtAngle.roll)
                .add(this.pitch.get(), this.yaw.get(), this.roll.get());
        }
        else
        {
            /* Make tracker position global, then apply angle offset in tracker space */
            relativeTrackerPos.add(currentCamPos);

            double pitch = Math.toRadians(this.pitch.get());
            double yaw = Math.toRadians(this.yaw.get());
            double roll = Math.toRadians(this.roll.get());

            trackerRot.mul(MatrixUtils.RotationOrder.YXZ.getRotationMatrix(yaw, pitch, roll));

            Vector3f globalEulerAngles = MatrixUtils.cast3dTo3f(MatrixUtils.RotationOrder.YXZ.getEulerAngles(trackerRot));

            newAngle.set(Math.toDegrees(globalEulerAngles.x), Math.toDegrees(-globalEulerAngles.y) - 180, Math.toDegrees(globalEulerAngles.z));
            newPosition.set(relativeTrackerPos);
        }

        if (!this.lookAt.get())
        {
            position.point.x = this.isActive(0) ? newPosition.x : position.point.x;
            position.point.y = this.isActive(1) ? newPosition.y : position.point.y;
            position.point.z = this.isActive(2) ? newPosition.z : position.point.z;
        }

        position.angle.yaw = this.isActive(3) ? (float) newAngle.y : position.angle.yaw;
        position.angle.pitch = this.isActive(4) ? (float) newAngle.x : position.angle.pitch;
        position.angle.roll = this.isActive(5) ? (float) newAngle.z : position.angle.roll;
        position.angle.fov = this.isActive(6) ? this.fov.get().floatValue() : position.angle.fov;
    }

    @Override
    protected Clip create()
    {
        return new TrackerClientClip();
    }
}
