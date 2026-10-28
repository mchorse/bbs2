package mchorse.bbs_mod.ui.dashboard.textures.tools.selection;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.UIPixelsEditor;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import org.joml.Vector2i;

import java.util.Arrays;

public class RectangleSelectionMode implements ISelectionMode
{
    private Vector2i start;

    @Override
    public Icon getIcon()
    {
        return Icons.OUTLINE;
    }

    @Override
    public IKey getLabel()
    {
        return UIKeys.TEXTURES_SELECTION_MODE_RECTANGLE;
    }

    @Override
    public boolean begin(UIPixelsEditor editor, boolean[][] mask, Vector2i pixel)
    {
        this.start = pixel;
        this.fill(mask, pixel);

        return false;
    }

    @Override
    public void drag(UIPixelsEditor editor, boolean[][] mask, Vector2i from, Vector2i to)
    {
        for (boolean[] column : mask)
        {
            Arrays.fill(column, false);
        }

        this.fill(mask, to);
    }

    private void fill(boolean[][] mask, Vector2i end)
    {
        if (mask.length == 0)
        {
            return;
        }

        int minX = Math.max(0, Math.min(this.start.x, end.x));
        int maxX = Math.min(mask.length - 1, Math.max(this.start.x, end.x));
        int minY = Math.max(0, Math.min(this.start.y, end.y));
        int maxY = Math.min(mask[0].length - 1, Math.max(this.start.y, end.y));

        for (int x = minX; x <= maxX; x++)
        {
            for (int y = minY; y <= maxY; y++)
            {
                mask[x][y] = true;
            }
        }
    }
}
