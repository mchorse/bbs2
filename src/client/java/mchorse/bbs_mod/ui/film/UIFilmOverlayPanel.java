package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.UIDataDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UIDataOverlayPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIStringOverlayPanel;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.Direction;

import java.util.Collection;
import java.util.function.Consumer;

public class UIFilmOverlayPanel extends UIDataOverlayPanel<Film>
{
    public UIIcon requestBackups;

    public UIFilmOverlayPanel(IKey title, UIDataDashboardPanel<Film> panel, Consumer<String> callback)
    {
        super(title, panel, callback);

        this.requestBackups = new UIIcon(Icons.SERVER, (b) ->
        {
            Film data = this.panel.getData();

            if (data != null)
            {
                this.panel.getType().getRepository().requestBackupKeys(data.getId(), (list) -> this.handleBackupKeys(list, data));
            }
        });
        this.requestBackups.tooltip(UIKeys.PANELS_MODALS_VIEW_BACKUPS, Direction.LEFT);

        this.icons.add(this.requestBackups);
    }

    private void handleBackupKeys(Collection<String> list, Film data)
    {
        if (list.isEmpty())
        {
            this.panel.getContext().notifyError(UIKeys.PANELS_MODALS_NO_BACKUPS);

            return;
        }

        UIStringOverlayPanel overlayPanel = new UIStringOverlayPanel(UIKeys.PANELS_MODALS_LOAD_BACKUP, false, list, (backup) ->
        {
            this.panel.getType().getRepository().loadBackup(data.getId(), backup, (film) -> this.handleBackup(backup, (Film) film));
        });

        UIOverlay.addOverlay(this.panel.getContext(), overlayPanel);
    }

    private void handleBackup(String backup, Film film)
    {
        UIContext context = this.panel.getContext();

        if (film == null)
        {
            context.notifyError(UIKeys.PANELS_MODALS_BACKUP_LOAD_FAILED);

            return;
        }

        UIOverlay.closeLastOverlay(context);

        UIPromptOverlayPanel prompt = new UIPromptOverlayPanel(
            UIKeys.PANELS_MODALS_BACKUP_TITLE,
            UIKeys.PANELS_MODALS_BACKUP_DESCRIPTION,
            (str) ->
            {
                if (str.trim().isEmpty())
                {
                    context.notifyError(UIKeys.PANELS_MODALS_EMPTY);

                    return;
                }

                DataPath path = this.namesList.getPath().copy();

                path.combine(new DataPath(str));

                if (this.namesList.hasInHierarchy(path))
                {
                    context.notifyError(UIKeys.PANELS_MODALS_BACKUP_EXISTS);

                    return;
                }

                String name = path.toString();

                this.panel.save();
                this.panel.getType().getRepository().save(name, film.toData().asMap());
                this.namesList.addFile(name);

                Film newData = (Film) this.panel.getType().getRepository().create(name, film.toData().asMap());

                this.panel.fill(newData);
            }
        );

        prompt.text.setText(backup);
        prompt.text.filename();

        UIOverlay.addOverlay(context, prompt);
    }

    @Override
    protected void dupeData(String name)
    {
        super.dupeData(name);

        Film film = this.panel.getData();

        if (film != null)
        {
            film.stampCreationTimeNow();
            this.panel.save();
        }
    }
}
