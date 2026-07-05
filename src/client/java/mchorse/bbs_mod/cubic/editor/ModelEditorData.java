package mchorse.bbs_mod.cubic.editor;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.AnimationPart;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.cubic.model.ArmorType;
import mchorse.bbs_mod.cubic.model.View;
import mchorse.bbs_mod.cubic.model.config.ValueModelConfig;
import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;

import java.util.List;
import java.util.Map;

/**
 * The model editor's document: one model opened for editing. It pairs the
 * typed config values with a private working-copy {@link ModelInstance}
 * (loaded outside of the model manager's cache, so edits don't leak into
 * what the rest of the game renders).
 *
 * <p>Serialization is asymmetric by design: {@link #toData()} assembles the
 * full picture ({@code config} + {@code model} + {@code animations}) for
 * {@link ModelRepository} to split into files, while {@code fromData} only
 * reads the config values back — the model instance itself is reconstructed
 * by the repository from the asset files.</p>
 */
public class ModelEditorData extends ValueGroup
{
    public final ValueModelConfig config = new ValueModelConfig("config");

    private ModelInstance model;
    private ModelFormat format = ModelFormat.BBS;

    public ModelEditorData(String id, ModelInstance model)
    {
        super(id);

        this.model = model;

        this.add(this.config);
    }

    public ModelInstance getModelInstance()
    {
        return this.model;
    }

    public ModelFormat getFormat()
    {
        return this.format;
    }

    public void setFormat(ModelFormat format)
    {
        this.format = format;
    }

    /**
     * Whether the model's geometry can be written back to a {@code .bbs.json}
     * file. BOBJ backed models can't, so they only save their config.
     */
    public boolean isModelSerializable()
    {
        return this.model != null && this.model.getModel() instanceof IMapSerializable;
    }

    /**
     * Free the working copy's render buffers. Must be called when the
     * document is discarded.
     */
    public void delete()
    {
        if (this.model != null)
        {
            this.model.delete();
        }
    }

    /**
     * Rebuild the working copy's render buffers. Must be called after any
     * geometry change (groups, cubes, meshes) for it to show in the viewport,
     * since the model renders through baked buffers like in the game.
     */
    public void rebuildBuffers()
    {
        if (this.model != null)
        {
            this.model.delete();
            this.model.setup();
        }
    }

    /**
     * Rename a group and fix everything in this document that referenced it
     * by name: the animations' per-group parts, the config's bone lists and
     * maps, attachment slots and the sneaking pose.
     */
    public void renameGroup(String from, String to)
    {
        if (this.model == null || !(this.model.getModel() instanceof Model model))
        {
            return;
        }

        ModelGroup group = model.getGroup(from);

        if (group == null || model.getGroup(to) != null)
        {
            return;
        }

        group.id = to;
        model.initialize();

        /* animations */
        for (Animation animation : this.model.getAnimations().getAll())
        {
            AnimationPart part = animation.parts.remove(from);

            if (part != null)
            {
                animation.parts.put(to, part);
            }
        }

        /* config references */
        if (from.equals(this.config.anchor.get()))
        {
            this.config.anchor.set(to);
        }

        List<String> disabled = this.config.disabledBones.get();
        int disabledIndex = disabled.indexOf(from);

        if (disabledIndex >= 0)
        {
            disabled.set(disabledIndex, to);
        }

        this.renameInMap(this.config.flippedParts.get(), from, to);
        this.renameInMap(this.config.pickingOverrides.get(), from, to);

        for (ArmorSlot slot : this.config.itemsMain.getSlots())
        {
            this.renameInSlot(slot, from, to);
        }

        for (ArmorSlot slot : this.config.itemsOff.getSlots())
        {
            this.renameInSlot(slot, from, to);
        }

        for (ArmorType type : ArmorType.values())
        {
            this.renameInSlot(this.config.armorSlots.getSlot(type).get(), from, to);
        }

        this.renameInSlot(this.config.fpMain.get(), from, to);
        this.renameInSlot(this.config.fpOffhand.get(), from, to);

        View view = this.config.lookAt.get();

        if (view != null && view.headBone.equals(from))
        {
            view.headBone = to;
        }

        Pose pose = this.config.sneakingPose.get();
        PoseTransform transform = pose.transforms.remove(from);

        if (transform != null)
        {
            pose.transforms.put(to, transform);
        }
    }

    private void renameInMap(Map<String, String> map, String from, String to)
    {
        String value = map.remove(from);

        if (value != null)
        {
            map.put(to, value.equals(from) ? to : value);
        }

        for (Map.Entry<String, String> entry : map.entrySet())
        {
            if (entry.getValue().equals(from))
            {
                entry.setValue(to);
            }
        }
    }

    private void renameInSlot(ArmorSlot slot, String from, String to)
    {
        if (slot != null && slot.group.equals(from))
        {
            slot.group = to;
        }
    }

    @Override
    public BaseType toData()
    {
        MapType data = (MapType) super.toData();

        if (this.model != null && this.model.getModel() instanceof IMapSerializable serializable)
        {
            data.put("model", serializable.toData());
            data.put("animations", this.model.getAnimations().toData());
        }

        return data;
    }
}