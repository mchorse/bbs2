package mchorse.bbs_mod.ui.dashboard.textures.tools.selection;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.dashboard.textures.UIPixelsEditor;
import mchorse.bbs_mod.ui.dashboard.textures.tools.TextureToolOptions;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import org.joml.Vector2i;

/**
 * How the selection tool turns a mouse gesture into selected pixels. Modes write into a
 * document-sized mask that the selection tool then adds to or subtracts from the selection.
 */
public interface ISelectionMode
{
    public Icon getIcon();

    public IKey getLabel();

    public default void addOptions(TextureToolOptions options)
    {}

    /**
     * Returns true when the mask is complete on press, so the selection is applied without a drag.
     */
    public boolean begin(UIPixelsEditor editor, boolean[][] mask, Vector2i pixel);

    public default void drag(UIPixelsEditor editor, boolean[][] mask, Vector2i from, Vector2i to)
    {}

    public default void renderPreview(UIPixelsEditor editor, UIContext context, Vector2i hover)
    {}
}
