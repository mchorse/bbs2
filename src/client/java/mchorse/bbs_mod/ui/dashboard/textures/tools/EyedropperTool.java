package mchorse.bbs_mod.ui.dashboard.textures.tools;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.UIPixelsEditor;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Color;
import org.joml.Vector2i;

public class EyedropperTool implements ITextureTool
{
    private final TextureTools tools;

    public EyedropperTool(TextureTools tools)
    {
        this.tools = tools;
    }

    @Override
    public Icon getIcon()
    {
        return Icons.EYEDROPPER;
    }

    @Override
    public IKey getLabel()
    {
        return UIKeys.TEXTURES_TOOLS_EYEDROPPER;
    }

    @Override
    public void begin(UIPixelsEditor editor, Vector2i pixel)
    {
        this.pick(editor, pixel);
    }

    @Override
    public ModelClick clickModel(ModelToolHit hit)
    {
        this.pick(hit.editor(), hit.pixel());

        return ModelClick.NONE;
    }

    private void pick(UIPixelsEditor editor, Vector2i pixel)
    {
        Color color = editor.isEditing() ? editor.getMergedColor(pixel.x, pixel.y) : null;

        if (color != null)
        {
            this.tools.pickColor(color);
        }
    }
}
