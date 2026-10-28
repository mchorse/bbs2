package mchorse.bbs_mod.ui.dashboard.textures.tools;

import mchorse.bbs_mod.utils.CollectionUtils;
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

    private ITextureTool selected;

    /**
     * Tool that replaces the selected one for a moment: the Alt eyedropper or the right mouse
     * button tool. It doesn't rebuild the options bar, so a trackpad dragged with Alt held
     * isn't removed from under the cursor.
     */
    private ITextureTool temporary;
    private boolean temporaryAlt;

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
        this.tools = CollectionUtils.immutableList(this.brushTool, this.eraser, this.move, this.fill, this.gradient, this.eyedropper, this.selection);
        this.selected = this.brushTool;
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
        return this.temporary != null ? this.temporary : this.selected;
    }

    public ITextureTool getSelected()
    {
        return this.selected;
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
        this.temporary = null;
        this.temporaryAlt = false;

        if (this.selected != tool)
        {
            this.selected = tool;
            this.painter.refreshToolUi();
        }
    }

    public void updateAltEyedropper()
    {
        boolean alt = Window.isAltPressed();

        if (alt && this.temporary == null && this.selected != this.eyedropper)
        {
            this.painter.finishModelStroke();
            this.temporary = this.eyedropper;
            this.temporaryAlt = true;
        }
        else if (!alt && this.temporaryAlt)
        {
            this.temporary = null;
            this.temporaryAlt = false;
        }
    }

    /**
     * Switch to the selected tool's secondary tool for the duration of a right mouse button
     * gesture. Returns false when the selected tool has no secondary tool.
     */
    public boolean engageSecondary()
    {
        ITextureTool secondary = this.selected.getSecondaryTool();

        if (secondary == null || this.temporary != null)
        {
            return false;
        }

        this.temporary = secondary;

        return true;
    }

    public void releaseSecondary()
    {
        if (this.temporary != null && !this.temporaryAlt)
        {
            this.temporary = null;
        }
    }
}
