package mchorse.bbs_mod.ui.dashboard.textures.tools;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.dashboard.textures.UIPixelsEditor;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;
import mchorse.bbs_mod.utils.colors.Color;
import org.joml.Vector2i;

public interface ITextureTool
{
    public Icon getIcon();

    public IKey getLabel();

    public default KeyCombo getKey()
    {
        return null;
    }

    public default void addOptions(TextureToolOptions options)
    {}

    /**
     * Tool that is used while the right mouse button is held, or null when the right
     * mouse button does nothing special for this tool.
     */
    public default ITextureTool getSecondaryTool()
    {
        return null;
    }

    public default boolean allowsCtrlPan()
    {
        return true;
    }

    public default void begin(UIPixelsEditor editor, Vector2i pixel)
    {}

    public default void drag(UIPixelsEditor editor, Vector2i from, Vector2i to)
    {}

    public default void end(UIPixelsEditor editor, Vector2i pixel)
    {}

    public default void renderPreview(UIPixelsEditor editor, UIContext context, Vector2i hover)
    {}

    /**
     * Brush that the model view projects onto the model for preview and strokes, or
     * null when this tool doesn't paint strokes on the model.
     */
    public default TextureBrush getModelBrush()
    {
        return null;
    }

    public default Color getModelBrushColor()
    {
        return Color.white();
    }

    public default ModelClick clickModel(ModelToolHit hit)
    {
        return ModelClick.NONE;
    }

    public enum ModelClick
    {
        NONE,
        PAINTED,
        STROKE
    }
}
