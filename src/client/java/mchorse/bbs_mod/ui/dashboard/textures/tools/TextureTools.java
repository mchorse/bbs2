package mchorse.bbs_mod.ui.dashboard.textures.tools;

import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.dashboard.textures.UITexturePainter;
import mchorse.bbs_mod.ui.dashboard.textures.tools.selection.SelectionTool;
import mchorse.bbs_mod.utils.colors.Color;

import java.util.List;

/**
 * Texture editor tools: owns every tool instance, the shared brush, and which tool is active
 * (including the temporary Alt eyedropper and the right mouse button tool).
 */
public class TextureTools
{
    public final TextureBrush brush;
    public final BrushTool brushTool;
    public final EraserTool eraser;
    public final MoveTool move;
    public final FillTool fill;
    public final GradientTool gradient;
    public final EyedropperTool eyedropper;
    public final SelectionTool selection;

    private final UITexturePainter painter;
    private final List<ITextureTool> tools;

    private ITextureTool active;

    /**
     * Non-null while Alt is held to temporarily use the eyedropper; stores the tool to restore on Alt release.
     */
    private ITextureTool toolBeforeAltEyedropper;

    /**
     * Non-null while the right mouse button drives the active tool's secondary tool; stores the tool
     * to restore when the gesture ends.
     */
    private ITextureTool toolBeforeSecondary;

    public TextureTools(UITexturePainter painter)
    {
        this.painter = painter;
        this.brush = new TextureBrush(this);
        this.eraser = new EraserTool(this);
        this.brushTool = new BrushTool(this);
        this.move = new MoveTool();
        this.fill = new FillTool(this);
        this.gradient = new GradientTool(this);
        this.eyedropper = new EyedropperTool(this);
        this.selection = new SelectionTool(this);
        this.tools = List.of(this.brushTool, this.eraser, this.move, this.fill, this.gradient, this.eyedropper, this.selection);
        this.active = this.brushTool;
    }

    public UITexturePainter getPainter()
    {
        return this.painter;
    }

    public List<ITextureTool> getTools()
    {
        return this.tools;
    }

    public ITextureTool getActive()
    {
        return this.active;
    }

    public Color getPrimaryColor()
    {
        return this.painter.primary.picker.color;
    }

    public Color getSecondaryColor()
    {
        return this.painter.secondary.picker.color;
    }

    public void pickColor(Color color)
    {
        this.painter.primary.setColor(color.getARGBColor());
    }

    /**
     * Tool change from the UI or keyboard shortcuts; also cancels any temporary tool, so releasing
     * Alt or the right mouse button afterwards doesn't restore the old tool.
     */
    public void select(ITextureTool tool)
    {
        this.painter.finishModelStroke();
        this.toolBeforeAltEyedropper = null;
        this.toolBeforeSecondary = null;
        this.setActive(tool);
    }

    private void setActive(ITextureTool tool)
    {
        if (this.active == tool)
        {
            return;
        }

        this.active = tool;
        this.painter.refreshToolUi();
    }

    public void updateAltEyedropper()
    {
        boolean alt = Window.isAltPressed();

        if (alt && this.toolBeforeAltEyedropper == null && this.toolBeforeSecondary == null && this.active != this.eyedropper)
        {
            this.painter.finishModelStroke();
            this.toolBeforeAltEyedropper = this.active;
            this.setActive(this.eyedropper);
        }
        else if (!alt && this.toolBeforeAltEyedropper != null)
        {
            this.setActive(this.toolBeforeAltEyedropper);
            this.toolBeforeAltEyedropper = null;
        }
    }

    /**
     * Switch to the active tool's secondary tool for the duration of a right mouse button
     * gesture. Returns false when the active tool has no secondary tool.
     */
    public boolean engageSecondary()
    {
        ITextureTool secondary = this.active.getSecondaryTool();

        if (secondary == null || this.toolBeforeSecondary != null)
        {
            return false;
        }

        this.toolBeforeSecondary = this.active;
        this.setActive(secondary);

        return true;
    }

    public void releaseSecondary()
    {
        if (this.toolBeforeSecondary != null)
        {
            this.setActive(this.toolBeforeSecondary);
            this.toolBeforeSecondary = null;
        }
    }
}
