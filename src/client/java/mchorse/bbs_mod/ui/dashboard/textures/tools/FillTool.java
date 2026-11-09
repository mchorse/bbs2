package mchorse.bbs_mod.ui.dashboard.textures.tools;

import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.ModelPaintFill;
import mchorse.bbs_mod.ui.dashboard.textures.UIPixelsEditor;
import mchorse.bbs_mod.ui.dashboard.textures.UITexturePainter;
import mchorse.bbs_mod.ui.dashboard.textures.UITextureEditor;
import mchorse.bbs_mod.ui.dashboard.textures.undo.PixelsUndo;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.resources.Pixels;
import org.joml.Vector2i;

import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.Deque;
import java.util.List;

/**
 * Flood fill (Shift: replace the color everywhere). In the model view, cube faces can also
 * be filled as a whole element or face.
 */
public class FillTool implements ITextureTool
{
    private final TextureTools tools;
    private final UIIcon modeMenu;

    private ModelFillMode mode = ModelFillMode.CONNECTED_COLORS;

    public FillTool(TextureTools tools)
    {
        this.tools = tools;
        this.modeMenu = TextureToolOptions.createMenu(this::getModeIcon, UIKeys.TEXTURES_FILL_MODE, (b) -> this.openModeMenu(b));
    }

    @Override
    public Icon getIcon()
    {
        return Icons.BUCKET;
    }

    @Override
    public IKey getLabel()
    {
        return UIKeys.TEXTURES_TOOLS_FILL;
    }

    @Override
    public KeyCombo getKey()
    {
        return Keys.PIXEL_TOOL_FILL;
    }

    @Override
    public void addOptions(TextureToolOptions options)
    {
        UITexturePainter painter = this.tools.getPainter();

        if (painter.isModelView() && painter.hasCubicModel())
        {
            options.toggle(this.modeMenu);
        }
    }

    private Icon getModeIcon()
    {
        return switch (this.mode)
        {
            case ELEMENT -> Icons.BLOCK;
            case FACE -> Icons.SQUARE;
            case CONNECTED_COLORS -> Icons.MATERIAL;
        };
    }

    private void openModeMenu(UIIcon button)
    {
        button.getContext().replaceContextMenu((menu) ->
        {
            menu.action(Icons.BLOCK, UIKeys.TEXTURES_FILL_MODE_ELEMENT, this.mode == ModelFillMode.ELEMENT, () -> this.setMode(ModelFillMode.ELEMENT));
            menu.action(Icons.SQUARE, UIKeys.TEXTURES_FILL_MODE_FACE, this.mode == ModelFillMode.FACE, () -> this.setMode(ModelFillMode.FACE));
            menu.action(Icons.MATERIAL, UIKeys.TEXTURES_FILL_MODE_CONNECTED_COLORS, this.mode == ModelFillMode.CONNECTED_COLORS, () -> this.setMode(ModelFillMode.CONNECTED_COLORS));
        });
    }

    private void setMode(ModelFillMode mode)
    {
        this.tools.getPainter().finishModelStroke();
        this.mode = mode;
    }

    @Override
    public void begin(UIPixelsEditor editor, Vector2i pixel)
    {
        this.fill(editor, pixel, Window.isShiftPressed(), null);
    }

    @Override
    public ModelClick clickModel(ModelToolHit hit)
    {
        UITextureEditor editor = hit.editor();

        if (hit.cube() == null)
        {
            this.fill(editor, hit.pixel(), Window.isShiftPressed(), null);
        }
        else if (hit.face() != null)
        {
            BitSet mask = ModelPaintFill.createMask(this.mode == ModelFillMode.ELEMENT ? hit.cube().quads : CollectionUtils.immutableList(hit.face()), editor.getWidth(), editor.getHeight());

            if (this.mode == ModelFillMode.CONNECTED_COLORS)
            {
                this.fill(editor, hit.pixel(), Window.isShiftPressed(), mask);
            }
            else
            {
                this.fillRegion(editor, mask);
            }
        }

        return ModelClick.PAINTED;
    }

    private void fill(UIPixelsEditor editor, Vector2i pixel, boolean colorReplace, BitSet mask)
    {
        if (!editor.canEdit())
        {
            return;
        }

        /* pixel is in document space; the active layer's buffer is shifted by its move-tool offset,
         * so subtract the offset to index the layer and add it back for document-space checks. */
        int ox = editor.getActiveOffsetX();
        int oy = editor.getActiveOffsetY();
        Pixels pixels = editor.getPixels();
        Color color = this.tools.getPrimaryColor();

        if (pixel.x < ox || pixel.y < oy || pixel.x - ox >= pixels.width || pixel.y - oy >= pixels.height)
        {
            return;
        }

        Color target = pixels.getColor(pixel.x - ox, pixel.y - oy);

        if (target == null)
        {
            return;
        }

        int targetColor = target.getARGBColor();
        PixelsUndo undo = editor.createPixelsUndo();

        if (colorReplace)
        {
            for (int x = 0; x < pixels.width; x++)
            {
                for (int y = 0; y < pixels.height; y++)
                {
                    if (this.isInsideFillRegion(editor, x + ox, y + oy, mask) && pixels.getColor(x, y).getARGBColor() == targetColor)
                    {
                        this.fillPixel(editor, undo, pixels, x, y, color);
                    }
                }
            }
        }
        else
        {
            this.floodFill(editor, undo, pixels, pixel.x - ox, pixel.y - oy, targetColor, color.getARGBColor(), mask);
        }

        editor.commitPixelsUndo(undo);
    }

    private void fillRegion(UIPixelsEditor editor, BitSet mask)
    {
        if (!editor.canEdit())
        {
            return;
        }

        PixelsUndo undo = editor.createPixelsUndo();
        Pixels pixels = editor.getPixels();
        Color color = this.tools.getPrimaryColor();
        int w = editor.getWidth();
        int h = editor.getHeight();
        int ox = editor.getActiveOffsetX();
        int oy = editor.getActiveOffsetY();

        for (int index = mask.nextSetBit(0); index >= 0 && index < w * h; index = mask.nextSetBit(index + 1))
        {
            int x = index % w;
            int y = index / w;

            if (editor.isInsideSelection(x, y))
            {
                this.fillPixel(editor, undo, pixels, x - ox, y - oy, color);
            }
        }

        editor.commitPixelsUndo(undo);
    }

    private boolean isInsideFillRegion(UIPixelsEditor editor, int x, int y, BitSet mask)
    {
        int w = editor.getWidth();

        return editor.isInsideSelection(x, y)
            && (mask == null || x >= 0 && y >= 0 && x < w && y < editor.getHeight() && mask.get(y * w + x));
    }

    private void fillPixel(UIPixelsEditor editor, PixelsUndo undo, Pixels pixels, int x, int y, Color color)
    {
        if (x < 0 || y < 0 || x >= pixels.width || y >= pixels.height)
        {
            return;
        }

        Color current = pixels.getColor(x, y);
        int dx = x + editor.getActiveOffsetX();
        int dy = y + editor.getActiveOffsetY();

        if (current == null || editor.isAlphaLocked(dx, dy, current.a))
        {
            return;
        }

        if (editor.isAlphaLockEnabled())
        {
            color = color.copy();
            color.a = editor.getAlphaLockAlpha(dx, dy, current.a, color.a);
        }

        if (current.getARGBColor() != color.getARGBColor())
        {
            undo.setColor(pixels, x, y, color);
        }
    }

    private void floodFill(UIPixelsEditor editor, PixelsUndo undo, Pixels pixels, int x, int y, int targetColor, int replacementColor, BitSet mask)
    {
        Color color = new Color().set(replacementColor, true);
        int ox = editor.getActiveOffsetX();
        int oy = editor.getActiveOffsetY();

        if (targetColor == replacementColor)
        {
            return;
        }

        BitSet visited = new BitSet(pixels.width * pixels.height);
        Deque<Vector2i> queue = new ArrayDeque<>();

        queue.add(new Vector2i(x, y));

        while (!queue.isEmpty())
        {
            Vector2i point = queue.removeFirst();
            int px = point.x;
            int py = point.y;

            if (px < 0 || py < 0 || px >= pixels.width || py >= pixels.height || !this.isInsideFillRegion(editor, px + ox, py + oy, mask))
            {
                continue;
            }

            int index = pixels.toIndex(px, py);

            if (visited.get(index))
            {
                continue;
            }

            visited.set(index);

            Color current = pixels.getColor(px, py);

            if (current == null || current.getARGBColor() != targetColor || editor.isAlphaLocked(px + ox, py + oy, current.a))
            {
                continue;
            }

            this.fillPixel(editor, undo, pixels, px, py, color);

            queue.add(new Vector2i(px + 1, py));
            queue.add(new Vector2i(px - 1, py));
            queue.add(new Vector2i(px, py + 1));
            queue.add(new Vector2i(px, py - 1));
        }
    }
}
