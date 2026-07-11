package mchorse.bbs_mod.cubic.editor;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.undo.IUndo;

/**
 * A snapshot undo for one slice (config, geometry or animation) of a model
 * editor document. Undo and redo swap the slice's serialized before/after
 * state back onto the document; the panel refreshes the UI from the undo
 * manager's callback.
 *
 * <p>Same-scope snapshots merge, so a burst of edits from one gesture (a gizmo
 * drag, a value scrub) collapses into a single undo step — the panel decides
 * where a gesture ends by marking the boundary (see the model editor panel's
 * merge window).</p>
 */
public class ModelEditorSnapshotUndo implements IUndo<ModelEditorData>
{
    private final ModelEditorData.Scope scope;
    private final MapType before;
    private MapType after;

    private boolean mergeable = true;

    public ModelEditorSnapshotUndo(ModelEditorData.Scope scope, MapType before, MapType after)
    {
        this.scope = scope;
        this.before = before;
        this.after = after;
    }

    public ModelEditorData.Scope getScope()
    {
        return this.scope;
    }

    /** The document state this undo leaves in effect when applied in the given direction. */
    public MapType getState(boolean redo)
    {
        return redo ? this.after : this.before;
    }

    @Override
    public IUndo<ModelEditorData> noMerging()
    {
        this.mergeable = false;

        return this;
    }

    @Override
    public boolean isMergeable(IUndo<ModelEditorData> undo)
    {
        return this.mergeable && undo instanceof ModelEditorSnapshotUndo other && other.scope == this.scope;
    }

    @Override
    public void merge(IUndo<ModelEditorData> undo)
    {
        if (undo instanceof ModelEditorSnapshotUndo other)
        {
            this.after = other.after;
        }
    }

    @Override
    public void undo(ModelEditorData context)
    {
        context.restore(this.scope, this.before);
    }

    @Override
    public void redo(ModelEditorData context)
    {
        context.restore(this.scope, this.after);
    }
}
