package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;
import java.util.Map;

public class MobPoseApplier
{
    public static void save(MobRig rig, Map<ModelPart, Transform> saved)
    {
        for (ModelPart part : rig.ordered())
        {
            SavedTransform transform = new SavedTransform();

            transform.translate.set(part.x, part.y, part.z);
            transform.rotate.set(part.xRot, part.yRot, part.zRot);
            transform.scale.set(part.xScale, part.yScale, part.zScale);
            transform.visible = part.visible;
            transform.hidden = part.skipDraw;
            saved.putIfAbsent(part, transform);
        }
    }

    public static void apply(MobRig rig, Pose pose, Map<ModelPart, Transform> saved)
    {
        if (rig == null || pose == null)
        {
            return;
        }

        save(rig, saved);

        for (ModelPart part : rig.ordered())
        {
            PoseTransform transform = rig.resolve(pose, rig.name(part));

            if (transform == null)
            {
                continue;
            }

            PartPose initial = part.getInitialPose();
            float fix = transform.fix;

            part.x = Mth.lerp(fix, part.x, initial.x()) + transform.translate.x;
            part.y = Mth.lerp(fix, part.y, initial.y()) + transform.translate.y;
            part.z = Mth.lerp(fix, part.z, initial.z()) + transform.translate.z;
            part.xRot = Mth.lerp(fix, part.xRot, initial.xRot()) + transform.rotate.x;
            part.yRot = Mth.lerp(fix, part.yRot, initial.yRot()) + transform.rotate.y;
            part.zRot = Mth.lerp(fix, part.zRot, initial.zRot()) + transform.rotate.z;
            part.xScale = Mth.lerp(fix, part.xScale, 1F) + transform.scale.x - 1F;
            part.yScale = Mth.lerp(fix, part.yScale, 1F) + transform.scale.y - 1F;
            part.zScale = Mth.lerp(fix, part.zScale, 1F) + transform.scale.z - 1F;
        }
    }

    public static void restore(Map<ModelPart, Transform> saved)
    {
        for (Map.Entry<ModelPart, Transform> entry : saved.entrySet())
        {
            ModelPart part = entry.getKey();
            Transform transform = entry.getValue();

            part.x = transform.translate.x;
            part.y = transform.translate.y;
            part.z = transform.translate.z;
            part.xRot = transform.rotate.x;
            part.yRot = transform.rotate.y;
            part.zRot = transform.rotate.z;
            part.xScale = transform.scale.x;
            part.yScale = transform.scale.y;
            part.zScale = transform.scale.z;

            if (transform instanceof SavedTransform original)
            {
                part.visible = original.visible;
                part.skipDraw = original.hidden;
            }
        }

        saved.clear();
    }

    private static class SavedTransform extends Transform
    {
        public boolean visible;
        public boolean hidden;
    }
}
