package mchorse.bbs_mod.ui.film.utils.undo;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.undo.UndoManager;

public class UIUndoHistoryOverlay extends UIOverlayPanel
{
    private UIUndoList<ValueGroup> list;

    private UIFilmPanel panel;

    public UIUndoHistoryOverlay(UIFilmPanel panel)
    {
        super(UIKeys.FILM_HISTORY_TITLE);

        this.panel = panel;

        this.list = new UIUndoList((l) ->
        {
            int index = this.list.getIndex();
            UndoManager<ValueGroup> undoManager = this.panel.getUndoHandler().getUndoManager();
            boolean changed = undoManager.getCurrentUndoIndex() != index;

            while (undoManager.getCurrentUndoIndex() != index)
            {
                if (undoManager.getCurrentUndoIndex() > index)
                {
                    undoManager.undo(this.panel.getData());
                }
                else
                {
                    undoManager.redo(this.panel.getData());
                }
            }
            if (changed)
            {
                UIUtils.playClick();
            }
        });
        this.list.setList(this.panel.getUndoHandler().getUndoManager().getUndos());
        this.list.relative(this.content).xy(UIConstants.SCROLL_PADDING, UIConstants.SCROLL_PADDING).w(1F, -UIConstants.SCROLL_PADDING * 2).h(1F, -UIConstants.SCROLL_PADDING * 2);
        this.list.setIndex(this.panel.getUndoHandler().getUndoManager().getCurrentUndoIndex());

        this.content.add(this.list);
    }

    @Override
    public void applyDefaultSize()
    {
        this.w(200).h(0.6F);
    }
}