package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.utils.MathUtils;

import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.util.math.MathHelper;

import java.util.Map;

public class MobPoseApplier
{
    public static void save(MobRig rig, Map<ModelRenderer, Transform> saved)
    {
        for (ModelRenderer part : rig.ordered())
        {
            SavedTransform transform = new SavedTransform();

            transform.translate.set(part.rotationPointX, part.rotationPointY, part.rotationPointZ);
            transform.rotate.set(part.rotateAngleX, part.rotateAngleY, part.rotateAngleZ);
            transform.scale.set(IBBSModelPart.of(part).bbs$getScale().x, IBBSModelPart.of(part).bbs$getScale().y, IBBSModelPart.of(part).bbs$getScale().z);
            transform.visible = part.showModel;
            transform.hidden = part.isHidden;
            saved.putIfAbsent(part, transform);
        }
    }

    public static void apply(MobRig rig, Pose pose, Map<ModelRenderer, Transform> saved)
    {
        if (rig == null || pose == null)
        {
            return;
        }

        save(rig, saved);

        for (ModelRenderer part : rig.ordered())
        {
            PoseTransform transform = rig.resolve(pose, rig.name(part));

            if (transform == null)
            {
                continue;
            }

            Transform initial = IBBSModelPart.of(part).bbs$getInitialTransform();
            float fix = transform.fix;

            part.rotationPointX = MathUtils.lerp(fix, part.rotationPointX, initial.translate.x) + transform.translate.x;
            part.rotationPointY = MathUtils.lerp(fix, part.rotationPointY, initial.translate.y) + transform.translate.y;
            part.rotationPointZ = MathUtils.lerp(fix, part.rotationPointZ, initial.translate.z) + transform.translate.z;
            part.rotateAngleX = MathUtils.lerp(fix, part.rotateAngleX, initial.rotate.x) + transform.rotate.x;
            part.rotateAngleY = MathUtils.lerp(fix, part.rotateAngleY, initial.rotate.y) + transform.rotate.y;
            part.rotateAngleZ = MathUtils.lerp(fix, part.rotateAngleZ, initial.rotate.z) + transform.rotate.z;
            IBBSModelPart.of(part).bbs$getScale().x = MathUtils.lerp(fix, IBBSModelPart.of(part).bbs$getScale().x, 1F) + transform.scale.x - 1F;
            IBBSModelPart.of(part).bbs$getScale().y = MathUtils.lerp(fix, IBBSModelPart.of(part).bbs$getScale().y, 1F) + transform.scale.y - 1F;
            IBBSModelPart.of(part).bbs$getScale().z = MathUtils.lerp(fix, IBBSModelPart.of(part).bbs$getScale().z, 1F) + transform.scale.z - 1F;
        }
    }

    public static void restore(Map<ModelRenderer, Transform> saved)
    {
        for (Map.Entry<ModelRenderer, Transform> entry : saved.entrySet())
        {
            ModelRenderer part = entry.getKey();
            Transform transform = entry.getValue();

            part.rotationPointX = transform.translate.x;
            part.rotationPointY = transform.translate.y;
            part.rotationPointZ = transform.translate.z;
            part.rotateAngleX = transform.rotate.x;
            part.rotateAngleY = transform.rotate.y;
            part.rotateAngleZ = transform.rotate.z;
            IBBSModelPart.of(part).bbs$getScale().x = transform.scale.x;
            IBBSModelPart.of(part).bbs$getScale().y = transform.scale.y;
            IBBSModelPart.of(part).bbs$getScale().z = transform.scale.z;

            if (transform instanceof SavedTransform original)
            {
                part.showModel = original.visible;
                part.isHidden = original.hidden;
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
