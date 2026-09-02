package mchorse.bbs_mod.cubic.editor;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.AnimationPart;
import mchorse.bbs_mod.cubic.data.animation.Animations;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelMesh;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

    public void delete()
    {
        if (this.model != null)
        {
            this.model.delete();
        }
    }

    public void rebuildBuffers()
    {
        if (this.model != null)
        {
            this.model.delete();
            this.model.setup();
        }
    }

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

        for (Animation animation : this.model.getAnimations().getAll())
        {
            AnimationPart part = animation.parts.remove(from);

            if (part != null)
            {
                animation.parts.put(to, part);
            }
        }

        if (from.equals(this.config.anchor.get()))
        {
            this.config.anchor.set(to);
        }

        this.config.bones.rename(from, to);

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

    private void renameInSlot(ArmorSlot slot, String from, String to)
    {
        if (slot != null && slot.group.equals(from))
        {
            slot.group = to;
        }
    }

    public MapType snapshot(Scope scope)
    {
        return switch (scope)
        {
            case CONFIG -> (MapType) this.config.toData();
            case GEOMETRY -> this.model != null && this.model.getModel() instanceof IMapSerializable serializable ? serializable.toData() : null;
            case ANIMATION -> this.model == null ? null : this.model.getAnimations().toData();
        };
    }

    public void restore(Scope scope, MapType data)
    {
        if (data == null || this.model == null)
        {
            return;
        }

        switch (scope)
        {
            case CONFIG:
                this.config.fromData(data);
                this.model.applyConfig(this.config);

                break;

            case GEOMETRY:
                this.restoreGeometry(data);

                break;

            case ANIMATION:
                Animations animations = this.model.getAnimations();

                animations.animations.clear();
                animations.fromData(data);

                break;
        }
    }

    private void restoreGeometry(MapType data)
    {
        if (!(this.model.getModel() instanceof Model current))
        {
            return;
        }

        Map<String, List<ModelMesh>> externals = new HashMap<>();

        for (ModelGroup group : current.getAllGroups())
        {
            for (ModelMesh mesh : group.meshes)
            {
                if (mesh.external)
                {
                    externals.computeIfAbsent(group.id, (k) -> new ArrayList<>()).add(mesh);
                }
            }
        }

        Model rebuilt = new Model(BBSModClient.getModels().parser);

        rebuilt.fromData(data);

        for (ModelGroup group : rebuilt.getAllGroups())
        {
            List<ModelMesh> meshes = externals.get(group.id);

            if (meshes != null)
            {
                group.meshes.addAll(meshes);
            }
        }

        rebuilt.initialize();
        this.model.setModel(rebuilt);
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

    public enum Scope
    {
        CONFIG, GEOMETRY, ANIMATION
    }
}