package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.util.math.MathHelper;

import java.util.Map;

public class MobPoseApplier
{
    public static void save(MobRig rig, Map<ModelPart, Transform> saved)
    {
        for (ModelPart part : rig.ordered())
        {
            SavedTransform transform = new SavedTransform();

            transform.translate.set(part.pivotX, part.pivotY, part.pivotZ);
            transform.rotate.set(part.pitch, part.yaw, part.roll);
            transform.scale.set(part.xScale, part.yScale, part.zScale);
            transform.visible = part.visible;
            transform.hidden = part.hidden;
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

            ModelTransform initial = part.getDefaultTransform();
            float fix = transform.fix;

            part.pivotX = MathHelper.lerp(fix, part.pivotX, initial.pivotX) + transform.translate.x;
            part.pivotY = MathHelper.lerp(fix, part.pivotY, initial.pivotY) + transform.translate.y;
            part.pivotZ = MathHelper.lerp(fix, part.pivotZ, initial.pivotZ) + transform.translate.z;
            part.pitch = MathHelper.lerp(fix, part.pitch, initial.pitch) + transform.rotate.x;
            part.yaw = MathHelper.lerp(fix, part.yaw, initial.yaw) + transform.rotate.y;
            part.roll = MathHelper.lerp(fix, part.roll, initial.roll) + transform.rotate.z;
            part.xScale = MathHelper.lerp(fix, part.xScale, 1F) + transform.scale.x - 1F;
            part.yScale = MathHelper.lerp(fix, part.yScale, 1F) + transform.scale.y - 1F;
            part.zScale = MathHelper.lerp(fix, part.zScale, 1F) + transform.scale.z - 1F;
        }
    }

    public static void restore(Map<ModelPart, Transform> saved)
    {
        for (Map.Entry<ModelPart, Transform> entry : saved.entrySet())
        {
            ModelPart part = entry.getKey();
            Transform transform = entry.getValue();

            part.pivotX = transform.translate.x;
            part.pivotY = transform.translate.y;
            part.pivotZ = transform.translate.z;
            part.pitch = transform.rotate.x;
            part.yaw = transform.rotate.y;
            part.roll = transform.rotate.z;
            part.xScale = transform.scale.x;
            part.yScale = transform.scale.y;
            part.zScale = transform.scale.z;

            if (transform instanceof SavedTransform original)
            {
                part.visible = original.visible;
                part.hidden = original.hidden;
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
