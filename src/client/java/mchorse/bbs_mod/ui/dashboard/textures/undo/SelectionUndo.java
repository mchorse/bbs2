package mchorse.bbs_mod.ui.dashboard.textures.undo;

import mchorse.bbs_mod.ui.dashboard.textures.TextureSelection;
import mchorse.bbs_mod.ui.dashboard.textures.data.Document;
import mchorse.bbs_mod.utils.undo.IUndo;

/**
 * The selection belongs to the pixels editor rather than to the {@link Document}, so this entry
 * keeps the editor's selection instead of reading it from the undo context.
 */
public class SelectionUndo implements IUndo<Document>
{
    private final TextureSelection selection;
    private final TextureSelection.State before;
    private final TextureSelection.State after;

    public SelectionUndo(TextureSelection selection, TextureSelection.State before, TextureSelection.State after)
    {
        this.selection = selection;
        this.before = before;
        this.after = after;
    }

    @Override
    public IUndo<Document> noMerging()
    {
        return this;
    }

    @Override
    public boolean isMergeable(IUndo<Document> undo)
    {
        return false;
    }

    @Override
    public void merge(IUndo<Document> undo)
    {}

    @Override
    public void undo(Document context)
    {
        this.selection.restore(this.before);
    }

    @Override
    public void redo(Document context)
    {
        this.selection.restore(this.after);
    }
}
