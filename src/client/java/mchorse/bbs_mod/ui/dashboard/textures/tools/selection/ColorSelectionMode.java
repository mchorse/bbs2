package mchorse.bbs_mod.ui.dashboard.textures.tools.selection;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.UIPixelsEditor;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.resources.Pixels;
import org.joml.Vector2i;

/**
 * Selects every pixel of the active layer that has the same RGBA as the clicked one.
 */
public class ColorSelectionMode implements ISelectionMode
{
    @Override
    public Icon getIcon()
    {
        return Icons.COLOR;
    }

    @Override
    public IKey getLabel()
    {
        return UIKeys.TEXTURES_SELECTION_MODE_COLOR;
    }

    @Override
    public boolean begin(UIPixelsEditor editor, boolean[][] mask, Vector2i pixel)
    {
        if (this.isOutside(mask, pixel.x, pixel.y))
        {
            return true;
        }

        int target = this.sample(editor, pixel.x, pixel.y);

        for (int x = 0; x < mask.length; x++)
        {
            for (int y = 0; y < mask[x].length; y++)
            {
                mask[x][y] = this.sample(editor, x, y) == target;
            }
        }

        return true;
    }

    protected boolean isOutside(boolean[][] mask, int x, int y)
    {
        return x < 0 || y < 0 || x >= mask.length || y >= mask[x].length;
    }

    protected int sample(UIPixelsEditor editor, int x, int y)
    {
        Pixels pixels = editor.getPixels();
        int lx = x - editor.getActiveOffsetX();
        int ly = y - editor.getActiveOffsetY();

        if (pixels == null || lx < 0 || ly < 0 || lx >= pixels.width || ly >= pixels.height)
        {
            return 0;
        }

        Color color = pixels.getColor(lx, ly);

        /* Fully transparent pixels count as one color, whatever RGB they keep */
        return color == null || color.a <= 0F ? 0 : color.getARGBColor();
    }
}
