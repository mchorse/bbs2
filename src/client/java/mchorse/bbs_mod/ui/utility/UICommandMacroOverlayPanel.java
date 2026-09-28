package mchorse.bbs_mod.ui.utility;

import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.context.UIIconContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextarea;
import mchorse.bbs_mod.ui.framework.elements.input.text.utils.TextLine;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.function.Predicate;

public class UICommandMacroOverlayPanel extends UIOverlayPanel
{
    public UIIcon icon;
    public UIColor color;
    public UITextarea<TextLine> commands;
    public UIButton save;
    public UIIcon delete;

    private final CommandMacros.Macro draft = new CommandMacros.Macro();
    private final Predicate<CommandMacros.Macro> callback;

    public UICommandMacroOverlayPanel(CommandMacros.Macro macro, Predicate<CommandMacros.Macro> callback)
    {
        super(UIKeys.UTILITY_MACROS_EDIT);

        this.callback = callback;

        if (macro != null)
        {
            this.draft.preset = macro.preset;
            this.draft.icon = macro.icon;
            this.draft.color = macro.color;
            this.draft.commands = macro.commands;
        }

        this.icon = new UIIcon(() -> Icons.ICONS.getOrDefault(this.draft.icon, Icons.CODE), (b) -> this.getContext().setContextMenu(new UIIconContextMenu((icon) -> this.draft.icon = icon.id)));
        this.icon.tooltip(UIKeys.UTILITY_MACROS_ICON);
        this.color = new UIColor((color) -> this.draft.color = color & 0xffffff);
        this.color.setColor(this.draft.color);
        this.color.h(20).tooltip(UIKeys.UTILITY_MACROS_COLOR);

        UIElement appearance = UI.row(5, this.icon, this.color);
        appearance.relative(this.content).xy(UIConstants.SCROLL_PADDING, UIConstants.SCROLL_PADDING).w(1F, -UIConstants.SCROLL_PADDING * 2).h(20);

        this.save = new UIButton(UIKeys.GENERAL_SAVE, (b) -> this.save());
        this.save.relative(this.content).x(UIConstants.SCROLL_PADDING).y(1F, -UIConstants.SCROLL_PADDING).w(1F, -UIConstants.SCROLL_PADDING * 2).anchorY(1F);

        this.commands = new UITextarea<TextLine>(null).background();
        this.commands.setText(this.draft.commands);
        this.commands.tooltip(UIKeys.UTILITY_MACROS_COMMANDS);
        this.commands.relative(appearance).y(1F, 5).w(1F).hTo(this.save.area, -5);

        this.delete = new UIIcon(Icons.TRASH, (b) -> this.delete());
        this.delete.tooltip(UIKeys.GENERAL_REMOVE);
        this.delete.setEnabled(macro != null);
        this.icons.add(this.delete);
        this.content.add(appearance, this.save, this.commands);
    }

    private void save()
    {
        this.draft.commands = this.commands.getText();

        if (this.draft.getCommands().isEmpty())
        {
            UIOverlay.addOverlay(this.getContext(), new UIMessageOverlayPanel(UIKeys.GENERAL_ERROR, UIKeys.UTILITY_MACROS_EMPTY));

            return;
        }

        if (this.callback.test(this.draft))
        {
            this.close();
        }
    }

    private void delete()
    {
        UIOverlay.addOverlay(this.getContext(), new UIConfirmOverlayPanel(UIKeys.GENERAL_REMOVE, UIKeys.UTILITY_MACROS_DELETE, (confirmed) ->
        {
            if (confirmed && this.callback.test(null))
            {
                this.close();
            }
        }));
    }

    @Override
    public void applyDefaultSize()
    {
        this.wh(360, 240);
    }
}
