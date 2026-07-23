package mchorse.bbs_mod.ui.framework.elements.input.keyframes.preview;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.Transform;

/**
 * Preview for transform (and pose transform) keyframes: three rows —
 * translate, scale, rotate — of XYZ numbers colored by axis (X red, Y green,
 * Z blue). Rotation is shown in degrees, matching the transform trackpads.
 */
public class TransformKeyframePreviewRenderer implements IKeyframePreviewRenderer<Transform>
{
    private static final int COLUMN_GAP = 4;
    private static final int ROW_GAP = 4;

    private static final int[] AXIS_COLORS = {
        Colors.opaque(Colors.RED),
        Colors.opaque(Colors.GREEN),
        Colors.opaque(Colors.BLUE)
    };

    private String[][] getRows(Transform value)
    {
        return new String[][] {
            formatRow(value.translate.x, value.translate.y, value.translate.z),
            formatRow(value.scale.x, value.scale.y, value.scale.z),
            formatRow(MathUtils.toDeg(value.rotate.x), MathUtils.toDeg(value.rotate.y), MathUtils.toDeg(value.rotate.z))
        };
    }

    private static String[] formatRow(float x, float y, float z)
    {
        return new String[] {
            KeyframePreviewRenderers.formatNumber(x),
            KeyframePreviewRenderers.formatNumber(y),
            KeyframePreviewRenderers.formatNumber(z)
        };
    }

    /** Per-axis column widths, so the XYZ columns of all three rows line up. */
    private int[] getColumnWidths(FontRenderer font, String[][] rows)
    {
        int[] widths = new int[3];

        for (String[] row : rows)
        {
            for (int i = 0; i < widths.length; i++)
            {
                widths[i] = Math.max(widths[i], font.getWidth(row[i]));
            }
        }

        return widths;
    }

    @Override
    public int getWidth(UIContext context, Transform value)
    {
        int[] widths = this.getColumnWidths(context.batcher.getFont(), this.getRows(value));

        return widths[0] + widths[1] + widths[2] + COLUMN_GAP * 2;
    }

    @Override
    public int getHeight(UIContext context, Transform value)
    {
        return context.batcher.getFont().getHeight() * 3 + ROW_GAP * 2;
    }

    @Override
    public void render(UIContext context, Transform value, int x, int y)
    {
        FontRenderer font = context.batcher.getFont();
        String[][] rows = this.getRows(value);
        int[] widths = this.getColumnWidths(font, rows);

        for (int row = 0; row < rows.length; row++)
        {
            int columnX = x;

            for (int column = 0; column < rows[row].length; column++)
            {
                context.batcher.text(rows[row][column], columnX, y + row * (font.getHeight() + ROW_GAP), AXIS_COLORS[column]);

                columnX += widths[column] + COLUMN_GAP;
            }
        }
    }
}
