package mchorse.bbs_mod.ui.dashboard.textures.tools.selection;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.UIPixelsEditor;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import org.joml.Vector2i;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Selects the 4-connected area of the active layer that has the same RGBA as the clicked pixel.
 */
public class WandSelectionMode extends ColorSelectionMode
{
    @Override
    public Icon getIcon()
    {
        return Icons.MATERIAL;
    }

    @Override
    public IKey getLabel()
    {
        return UIKeys.TEXTURES_SELECTION_MODE_WAND;
    }

    @Override
    public boolean begin(UIPixelsEditor editor, boolean[][] mask, Vector2i pixel)
    {
        if (this.isOutside(mask, pixel.x, pixel.y))
        {
            return true;
        }

        int target = this.sample(editor, pixel.x, pixel.y);
        Deque<Vector2i> queue = new ArrayDeque<>();

        mask[pixel.x][pixel.y] = true;
        queue.add(pixel);

        while (!queue.isEmpty())
        {
            Vector2i point = queue.removeFirst();

            this.addNeighbor(editor, mask, queue, point.x + 1, point.y, target);
            this.addNeighbor(editor, mask, queue, point.x - 1, point.y, target);
            this.addNeighbor(editor, mask, queue, point.x, point.y + 1, target);
            this.addNeighbor(editor, mask, queue, point.x, point.y - 1, target);
        }

        return true;
    }

    private void addNeighbor(UIPixelsEditor editor, boolean[][] mask, Deque<Vector2i> queue, int x, int y, int target)
    {
        if (this.isOutside(mask, x, y) || mask[x][y] || this.sample(editor, x, y) != target)
        {
            return;
        }

        mask[x][y] = true;
        queue.add(new Vector2i(x, y));
    }
}
