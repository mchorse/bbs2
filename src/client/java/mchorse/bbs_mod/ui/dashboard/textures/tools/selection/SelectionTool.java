package mchorse.bbs_mod.ui.dashboard.textures.tools.selection;

import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.TextureSelection;
import mchorse.bbs_mod.ui.dashboard.textures.UIPixelsEditor;
import mchorse.bbs_mod.ui.dashboard.textures.tools.ITextureTool;
import mchorse.bbs_mod.ui.dashboard.textures.tools.TextureToolOptions;
import mchorse.bbs_mod.ui.dashboard.textures.tools.TextureTools;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;
import org.joml.Vector2i;

import java.util.List;

/**
 * Builds a mask with the active selection mode, then adds it to the selection
 * (Shift: add, Ctrl: subtract, otherwise replace).
 */
public class SelectionTool implements ITextureTool
{
    private final TextureTools tools;
    private final List<ISelectionMode> modes;
    private final UIIcon modeMenu;
    private final UIIcon invert;

    private ISelectionMode mode;
    private boolean[][] mask;
    private boolean subtract;
    private TextureSelection.State before;

    public SelectionTool(TextureTools tools)
    {
        this.tools = tools;
        this.modes = CollectionUtils.immutableList(new RectangleSelectionMode(), new BrushSelectionMode(tools.brush), new ColorSelectionMode(), new WandSelectionMode());
        this.mode = this.modes.get(0);
        this.modeMenu = TextureToolOptions.createMenu(() -> this.mode.getIcon(), UIKeys.TEXTURES_SELECTION_MODE, this::openModeMenu);
        this.invert = TextureToolOptions.createMenu(() -> Icons.EXCHANGE, UIKeys.TEXTURES_SELECTION_INVERT, (b) -> this.invertSelection());    }

    @Override
    public Icon getIcon()
    {
        return Icons.OUTLINE;
    }

    @Override
    public IKey getLabel()
    {
        return UIKeys.TEXTURES_TOOLS_SELECTION;
    }

    @Override
    public KeyCombo getKey()
    {
        return Keys.PIXEL_TOOL_SELECTION;
    }

    @Override
    public boolean allowsCtrlPan()
    {
        return false;
    }

    @Override
    public void addOptions(TextureToolOptions options)
    {
        this.mode.addOptions(options);
        options.toggle(this.modeMenu, this.invert);
    }

    private void invertSelection()
    {
        UIPixelsEditor editor = this.tools.getPainter().getCurrentEditor();

        if (editor != null)
        {
            editor.invertSelection();
        }
    }

    private void openModeMenu(UIIcon button)
    {
        button.getContext().replaceContextMenu((menu) ->
        {
            for (ISelectionMode mode : this.modes)
            {
                menu.action(mode.getIcon(), mode.getLabel(), this.mode == mode, () -> this.setMode(mode));
            }
        });
    }

    private void setMode(ISelectionMode mode)
    {
        this.mode = mode;
        this.tools.getPainter().refreshToolUi();
    }

    @Override
    public void begin(UIPixelsEditor editor, Vector2i pixel)
    {
        TextureSelection selection = editor.getSelection();

        this.subtract = Window.isCtrlPressed();
        this.before = selection.save();

        if (!Window.isShiftPressed() && !this.subtract)
        {
            selection.clear();
        }

        this.mask = selection.createMask();

        if (this.mode.begin(editor, this.mask, pixel))
        {
            this.apply(editor);
        }
        else
        {
            selection.setPreview(this.mask, this.subtract);
        }
    }

    @Override
    public void drag(UIPixelsEditor editor, Vector2i from, Vector2i to)
    {
        if (this.mask != null)
        {
            this.mode.drag(editor, this.mask, from, to);
            editor.getSelection().setPreview(this.mask, this.subtract);
        }
    }

    @Override
    public void end(UIPixelsEditor editor, Vector2i pixel)
    {
        if (this.mask != null)
        {
            this.mode.drag(editor, this.mask, pixel, pixel);
            this.apply(editor);
        }
    }

    private void apply(UIPixelsEditor editor)
    {
        TextureSelection selection = editor.getSelection();

        selection.setPreview(null, false);
        selection.apply(this.mask, this.subtract);
        editor.pushSelectionUndo(this.before);
        this.mask = null;
        this.before = null;
    }

    @Override
    public void renderPreview(UIPixelsEditor editor, UIContext context, Vector2i hover)
    {
        this.mode.renderPreview(editor, context, hover);
    }
}
