package mchorse.bbs_mod.cubic.editor;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.model.config.ValueModelConfig;
import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.core.ValueGroup;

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