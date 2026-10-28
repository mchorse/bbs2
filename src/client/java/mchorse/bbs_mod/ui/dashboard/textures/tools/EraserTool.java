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

public class EraserTool extends StrokeTool
{
    public final UITrackpad opacity;

    private final UIElement opacityOption;

    public EraserTool(TextureTools tools)
    {
        super(tools);

        this.opacity = new UITrackpad((v) -> {});
        this.opacity.limit(0, 100).setValue(100);
        this.opacityOption = TextureToolOptions.createTrackpad(Icons.DROP, UIKeys.TEXTURES_ERASER_OPACITY, this.opacity);
    }

    @Override
    public Icon getIcon()
    {
        return Icons.ERASER;
    }

    @Override
    public IKey getLabel()
    {
        return UIKeys.TEXTURES_TOOLS_ERASER;
    }

    @Override
    public KeyCombo getKey()
    {
        return Keys.PIXEL_TOOL_ERASER;
    }

    @Override
    protected void addStrokeOptions(TextureToolOptions options)
    {
        options.trackpad(this.opacityOption);
    }

    @Override
    protected void configureStroke(UIPixelsEditor editor)
    {
        editor.setStrokeEraser(MathUtils.clamp((float) this.opacity.getValue() / 100F, 0F, 1F));
    }
}
