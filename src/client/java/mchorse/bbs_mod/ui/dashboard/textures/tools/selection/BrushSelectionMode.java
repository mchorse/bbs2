package mchorse.bbs_mod.ui.dashboard.textures.tools.selection;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.UIPixelsEditor;
import mchorse.bbs_mod.ui.dashboard.textures.tools.TextureBrush;
import mchorse.bbs_mod.ui.dashboard.textures.tools.TextureToolOptions;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.interps.Lerps;
import org.joml.Vector2d;
import org.joml.Vector2i;

public class BrushSelectionMode implements ISelectionMode
{
    private final TextureBrush brush;

    public BrushSelectionMode(TextureBrush brush)
    {
        this.brush = brush;
    }

    @Override
    public Icon getIcon()
    {
        return Icons.BRUSH;
    }

    @Override
    public IKey getLabel()
    {
        return UIKeys.TEXTURES_SELECTION_MODE_BRUSH;
    }

    @Override
    public void addOptions(TextureToolOptions options)
    {
        this.brush.updateSizeTooltip(false);
        options.trackpad(this.brush.sizeOption);
        options.toggle(this.brush.shapeToggle);
    }

    @Override
    public boolean begin(UIPixelsEditor editor, boolean[][] mask, Vector2i pixel)
    {
        this.stamp(mask, pixel.x, pixel.y);

        return false;
    }

    @Override
    public void drag(UIPixelsEditor editor, boolean[][] mask, Vector2i from, Vector2i to)
    {
        double distance = Math.max(new Vector2d(to.x, to.y).distance(from.x, from.y), 1);

        for (int i = 0; i <= distance; i++)
        {
            this.stamp(mask, (int) Lerps.lerp(from.x, to.x, i / distance), (int) Lerps.lerp(from.y, to.y, i / distance));
        }
    }

    @Override
    public void renderPreview(UIPixelsEditor editor, UIContext context, Vector2i hover)
    {
        this.brush.renderOutline(editor, context, hover);
    }

    private void stamp(boolean[][] mask, int x, int y)
    {
        int left = this.brush.getLeft();
        int right = this.brush.getRight();

        for (int dx = -left; dx <= right; dx++)
        {
            for (int dy = -left; dy <= right; dy++)
            {
                int px = x + dx;
                int py = y + dy;

                if (px >= 0 && py >= 0 && px < mask.length && py < mask[px].length && this.brush.isInside(dx, dy))
                {
                    mask[px][py] = true;
                }
            }
        }
    }
}
