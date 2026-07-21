package mchorse.bbs_mod.cubic.model.config;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValuePose;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.core.ValueStringList;
import mchorse.bbs_mod.settings.values.core.ValueStringMap;
import mchorse.bbs_mod.settings.values.misc.ValueVector3f;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.Pose;
import org.joml.Vector3f;

/**
 * A model's {@code config.json} as a typed value tree. This is the single
 * source of truth for the config format: ModelInstance applies it at load
 * time, and the model editor edits and saves it back.
 *
 * <p>Child ids match the config.json keys exactly. Serialization is minimal:
 * keys whose value is at its default are omitted, so per-model dynamic
 * defaults (pose group = model id, texture = model.png) stay in effect
 * for models that never configured them.</p>
 */
public class ValueModelConfig extends ValueGroup
{
    public final ValueBoolean procedural = new ValueBoolean("procedural", false);
    public final ValueBoolean culling = new ValueBoolean("culling", true);
    public final ValueBoolean onCpu = new ValueBoolean("on_cpu", false);
    public final ValueString poseGroup = new ValueString("pose_group", "");
    public final ValueLink texture = new ValueLink("texture", null);
    public final ValueArmorSlots itemsMain = new ValueArmorSlots("items_main");
    public final ValueArmorSlots itemsOff = new ValueArmorSlots("items_off");
    public final ValueFloat uiScale = new ValueFloat("ui_scale", 1F);
    public final ValueVector3f scale = new ValueVector3f("scale", new Vector3f(1F), KeyframeFactories.VECTOR3F_SCALE);
    public final ValuePose sneakingPose = new ValuePose("sneaking_pose", new Pose());
    public final ValueString anchor = new ValueString("anchor", "");
    public final ValueStringList disabledBones = new ValueStringList("disabledBones");

    /* Selection-proxy groups for hard-to-click controls, mapped to their overlay color
     * (hex RRGGBB; empty = the IK overlay's controller green). Their geometry renders —
     * as solid unlit color, outside the texture pipeline — and is pickable ONLY while
     * the IK debug view is active; it is hidden from every normal render. Pair with
     * pickingOverrides to redirect the click to the actual bone. */
    public final ValueStringMap phantomGroups = new ValueStringMap("phantom_groups");
    public final ValueStringMap flippedParts = new ValueStringMap("flipped_parts");
    public final ValueStringMap pickingOverrides = new ValueStringMap("picking_overrides");
    public final ValueArmorSlotMap armorSlots = new ValueArmorSlotMap("armor_slots");
    public final ValueArmorSlot fpMain = new ValueArmorSlot("fp_main");
    public final ValueArmorSlot fpOffhand = new ValueArmorSlot("fp_offhand");
    public final ValueView lookAt = new ValueView("look_at");
    public final ValueStringList animations = new ValueStringList("animations");

    public ValueModelConfig(String id)
    {
        super(id);

        this.add(this.procedural);
        this.add(this.culling);
        this.add(this.onCpu);
        this.add(this.poseGroup);
        this.add(this.texture);
        this.add(this.itemsMain);
        this.add(this.itemsOff);
        this.add(this.uiScale);
        this.add(this.scale);
        this.add(this.sneakingPose);
        this.add(this.anchor);
        this.add(this.disabledBones);
        this.add(this.phantomGroups);
        this.add(this.flippedParts);
        this.add(this.pickingOverrides);
        this.add(this.armorSlots);
        this.add(this.fpMain);
        this.add(this.fpOffhand);
        this.add(this.lookAt);
        this.add(this.animations);
    }

    @Override
    protected boolean canPersist(BaseValue value)
    {
        if (value == this.procedural) return this.procedural.get();
        if (value == this.culling) return !this.culling.get();
        if (value == this.onCpu) return this.onCpu.get();
        if (value == this.poseGroup) return !this.poseGroup.get().isEmpty();
        if (value == this.texture) return this.texture.get() != null;
        if (value == this.itemsMain) return !this.itemsMain.getList().isEmpty();
        if (value == this.itemsOff) return !this.itemsOff.getList().isEmpty();
        if (value == this.uiScale) return this.uiScale.get() != 1F;
        if (value == this.scale) return !this.scale.get().equals(1F, 1F, 1F);
        if (value == this.sneakingPose) return !this.sneakingPose.get().isEmpty();
        if (value == this.anchor) return !this.anchor.get().isEmpty();
        if (value == this.disabledBones) return !this.disabledBones.get().isEmpty();
        if (value == this.phantomGroups) return !this.phantomGroups.get().isEmpty();
        if (value == this.flippedParts) return !this.flippedParts.get().isEmpty();
        if (value == this.pickingOverrides) return !this.pickingOverrides.get().isEmpty();
        if (value == this.armorSlots) return this.armorSlots.hasAny();
        if (value == this.fpMain) return this.fpMain.get() != null;
        if (value == this.fpOffhand) return this.fpOffhand.get() != null;
        if (value == this.lookAt) return this.lookAt.get() != null;
        if (value == this.animations) return !this.animations.get().isEmpty();

        return true;
    }

    @Override
    public void fromData(BaseType data)
    {
        /* serialization omits default-valued keys, so absent keys must
         * reset to their defaults instead of keeping stale values */
        this.procedural.resetToDefault();
        this.culling.resetToDefault();
        this.onCpu.resetToDefault();
        this.poseGroup.resetToDefault();
        this.texture.resetToDefault();
        this.itemsMain.resetToDefault();
        this.itemsOff.resetToDefault();
        this.uiScale.resetToDefault();
        this.scale.resetToDefault();
        this.sneakingPose.resetToDefault();
        this.anchor.resetToDefault();
        this.disabledBones.resetToDefault();
        this.phantomGroups.resetToDefault();
        this.flippedParts.resetToDefault();
        this.pickingOverrides.resetToDefault();
        this.armorSlots.resetToDefault();
        this.fpMain.resetToDefault();
        this.fpOffhand.resetToDefault();
        this.lookAt.resetToDefault();
        this.animations.resetToDefault();

        super.fromData(data);
    }
}