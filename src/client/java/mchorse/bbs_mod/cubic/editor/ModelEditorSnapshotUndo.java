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
 *
 * <p>Each step also carries an opaque UI-focus payload (owned and interpreted by
 * the panel — the mode and selection the edit was made in) on either side of the
 * edit, so the panel can restore that focus when the step is applied (see
 * {@link #getUIState}). It is kept as an {@link Object} so this data-layer class
 * stays free of any UI dependency.</p>
 */
public class ModelEditorSnapshotUndo implements IUndo<ModelEditorData>
{
    private final ModelEditorData.Scope scope;
    private final MapType before;
    private MapType after;

    /** The UI focus before this edit (restored on undo) and after it (restored on redo); opaque to this class. */
    private final Object uiBefore;
    private Object uiAfter;

    private boolean mergeable = true;

    public ModelEditorSnapshotUndo(ModelEditorData.Scope scope, MapType before, MapType after, Object uiBefore, Object uiAfter)
    {
        this.scope = scope;
        this.before = before;
        this.after = after;
        this.uiBefore = uiBefore;
        this.uiAfter = uiAfter;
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

    /** The UI focus this undo restores when applied in the given direction (opaque payload). */
    public Object getUIState(boolean redo)
    {
        return redo ? this.uiAfter : this.uiBefore;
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
            this.uiAfter = other.uiAfter;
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
