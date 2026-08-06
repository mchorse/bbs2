package mchorse.bbs_mod.cubic.editor;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.undo.IUndo;

public class ModelEditorSnapshotUndo implements IUndo<ModelEditorData>
{
    private final ModelEditorData.Scope scope;
    private final MapType before;
    private MapType after;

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

    public MapType getState(boolean redo)
    {
        return redo ? this.after : this.before;
    }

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
