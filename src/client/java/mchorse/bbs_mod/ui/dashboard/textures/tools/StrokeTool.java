package mchorse.bbs_mod.ui.dashboard.textures.tools;

import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.dashboard.textures.UIPixelsEditor;
import mchorse.bbs_mod.ui.dashboard.textures.UITexturePainter;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.interps.rasterizers.LineRasterizer;
import org.joml.Vector2d;
import org.joml.Vector2i;

import java.util.HashSet;
import java.util.Set;

/**
 * Base of the tools that paint brush strokes (2D canvas and model view).
 */
public abstract class StrokeTool implements ITextureTool
{
    protected final TextureTools tools;

    /** End of the previous stroke, for Shift+click straight lines. */
    private UIPixelsEditor lastEditor;
    private Vector2i lastPixel;

    public StrokeTool(TextureTools tools)
    {
        this.tools = tools;
    }

    protected abstract void configureStroke(UIPixelsEditor editor);

    protected void addStrokeOptions(TextureToolOptions options)
    {}

    @Override
    public void addOptions(TextureToolOptions options)
    {
        TextureBrush brush = this.tools.brush;
        UITexturePainter painter = this.tools.getPainter();

        brush.updateSizeTooltip(painter.isModelView());
        options.trackpad(brush.sizeOption, brush.softnessOption);
        this.addStrokeOptions(options);
        options.toggle(brush.shapeToggle, brush.buildUpToggle);

        if (painter.isModelView() && painter.hasCubicModel())
        {
            options.toggle(brush.mirrorToggle);
        }
    }

    @Override
    public TextureBrush getModelBrush()
    {
        return this.tools.brush;
    }

    @Override
    public Color getModelBrushColor()
    {
        return this.tools.getPrimaryColor();
    }

    private boolean beginStroke(UIPixelsEditor editor)
    {
        if (!editor.beginStroke(this.tools.brush.isBuildUp()))
        {
            return false;
        }

        this.configureStroke(editor);

        return true;
    }

    @Override
    public void begin(UIPixelsEditor editor, Vector2i pixel)
    {
        if (this.beginStroke(editor))
        {
            editor.paintBrush(this.tools.brush, pixel.x, pixel.y);
            editor.flushStroke();
        }
    }

    @Override
    public void drag(UIPixelsEditor editor, Vector2i from, Vector2i to)
    {
        if (!editor.isStroking())
        {
            return;
        }

        double distance = Math.max(new Vector2d(to.x, to.y).distance(from.x, from.y), 1);

        for (int i = 0; i <= distance; i++)
        {
            int x = (int) Lerps.lerp(from.x, to.x, i / distance);
            int y = (int) Lerps.lerp(from.y, to.y, i / distance);

            editor.paintBrush(this.tools.brush, x, y);
        }

        editor.flushStroke();
    }

    @Override
    public void end(UIPixelsEditor editor, Vector2i pixel)
    {
        if (!editor.isStroking())
        {
            return;
        }

        if (Window.isShiftPressed() && this.lastEditor == editor && this.lastPixel != null && !this.lastPixel.equals(pixel))
        {
            LineRasterizer rasterizer = new LineRasterizer(new Vector2d(this.lastPixel.x, this.lastPixel.y), new Vector2d(pixel.x, pixel.y));
            Set<Vector2i> pixels = new HashSet<>();

            rasterizer.setupRange(0F, 1F, 1F / (float) this.lastPixel.distance(pixel));
            rasterizer.solve(pixels);

            for (Vector2i linePixel : pixels)
            {
                editor.paintBrush(this.tools.brush, linePixel.x, linePixel.y);
            }
        }

        editor.finishStroke();

        this.lastEditor = editor;
        this.lastPixel = pixel;
    }

    @Override
    public void renderPreview(UIPixelsEditor editor, UIContext context, Vector2i hover)
    {
        this.tools.brush.renderOutline(editor, context, hover);
    }

    @Override
    public ModelClick clickModel(ModelToolHit hit)
    {
        return this.beginStroke(hit.editor()) ? ModelClick.STROKE : ModelClick.NONE;
    }
}
