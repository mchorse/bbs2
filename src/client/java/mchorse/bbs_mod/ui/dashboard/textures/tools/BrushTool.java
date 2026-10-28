package mchorse.bbs_mod.ui.dashboard.textures.tools;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.UIPixelsEditor;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;

public class BrushTool extends StrokeTool
{
    public final UITrackpad alpha;

    private final UIElement alphaOption;

    public BrushTool(TextureTools tools)
    {
        super(tools);

        this.alpha = new UITrackpad((v) -> {});
        this.alpha.integer().limit(0, 100, true).setValue(100);
        this.alphaOption = TextureToolOptions.createTrackpad(Icons.CHECKBOARD, UIKeys.TEXTURES_BRUSH_ALPHA, this.alpha);
    }

    @Override
    public Icon getIcon()
    {
        return Icons.BRUSH;
    }

    @Override
    public IKey getLabel()
    {
        return UIKeys.TEXTURES_TOOLS_BRUSH;
    }

    @Override
    public KeyCombo getKey()
    {
        return Keys.PIXEL_TOOL_BRUSH;
    }

    @Override
    public ITextureTool getSecondaryTool()
    {
        return this.tools.eraser;
    }

    @Override
    protected void addStrokeOptions(TextureToolOptions options)
    {
        options.trackpad(this.alphaOption);
    }

    @Override
    public Color getModelBrushColor()
    {
        Color color = this.tools.getPrimaryColor().copy();

        color.a = MathUtils.clamp((float) this.alpha.getValue() / 100F, 0F, 1F);

        return color;
    }

    @Override
    protected void configureStroke(UIPixelsEditor editor)
    {
        editor.setStrokeColor(this.getModelBrushColor());
    }
}
