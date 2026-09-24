package mchorse.bbs_mod.ui.dashboard.textures.undo;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.ui.dashboard.textures.data.Document;
import mchorse.bbs_mod.utils.undo.IUndo;

public class PaletteUndo implements IUndo<Document>
{
    private final MapType before;
    private final MapType after;

    public PaletteUndo(MapType before, MapType after)
    {
        this.before = (MapType) before.copy();
        this.after = (MapType) after.copy();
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
        context.colorAnalysis.fromData(this.before);
    }

    @Override
    public void redo(Document context)
    {
        context.colorAnalysis.fromData(this.after);
    }
}
