package mchorse.bbs_mod.ui.dashboard.textures.tools;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.UIPixelsEditor;
import mchorse.bbs_mod.ui.dashboard.textures.data.Document;
import mchorse.bbs_mod.ui.dashboard.textures.data.TextureLayer;
import mchorse.bbs_mod.ui.dashboard.textures.undo.LayerStateUndo;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;
import org.joml.Vector2i;

/**
 * Drags the active layer's pixel offset; the whole drag becomes one undo entry.
 */
public class MoveTool implements ITextureTool
{
    private TextureLayer layer;
    private Vector2i startPixel;
    private int startOffsetX;
    private int startOffsetY;
    private MapType undoBefore;

    @Override
    public Icon getIcon()
    {
        return Icons.ALL_DIRECTIONS;
    }

    @Override
    public IKey getLabel()
    {
        return UIKeys.TEXTURES_TOOLS_MOVE;
    }

    @Override
    public KeyCombo getKey()
    {
        return Keys.PIXEL_TOOL_MOVE;
    }

    @Override
    public void begin(UIPixelsEditor editor, Vector2i pixel)
    {
        Document document = editor.getDocument();

        this.layer = document == null ? null : document.getActiveLayer();

        if (this.layer == null)
        {
            return;
        }

        this.startPixel = pixel;
        this.startOffsetX = this.layer.offsetX;
        this.startOffsetY = this.layer.offsetY;
        this.undoBefore = document.toData();
    }

    @Override
    public void drag(UIPixelsEditor editor, Vector2i from, Vector2i to)
    {
        if (this.layer == null)
        {
            return;
        }

        int x = this.startOffsetX + to.x - this.startPixel.x;
        int y = this.startOffsetY + to.y - this.startPixel.y;

        if (x != this.layer.offsetX || y != this.layer.offsetY)
        {
            this.layer.offsetX = x;
            this.layer.offsetY = y;
            editor.wasChanged();
        }
    }

    @Override
    public void end(UIPixelsEditor editor, Vector2i pixel)
    {
        if (this.layer == null)
        {
            return;
        }

        if (this.layer.offsetX != this.startOffsetX || this.layer.offsetY != this.startOffsetY)
        {
            editor.pushUndo(new LayerStateUndo(this.undoBefore, editor.getDocument().toData()));
        }

        this.layer = null;
        this.undoBefore = null;
    }
}
