package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.cubic.editor.ModelEditorData;
import mchorse.bbs_mod.cubic.editor.ModelRepository;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.UIDataDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UIDataOverlayPanel;

import java.util.function.Consumer;

public class UIModelOverlayPanel extends UIDataOverlayPanel<ModelEditorData>
{
    public UIModelOverlayPanel(IKey title, UIDataDashboardPanel<ModelEditorData> panel, Consumer<String> callback)
    {
        super(title, panel, callback);
    }

    /**
     * Unlike the generic path (which only writes the editable files),
     * duplicating a model copies its whole folder first, so source meshes
     * ({@code .bobj}, {@code .obj}, {@code .vox}), textures and shapes
     * survive. The duplicate is then loaded back from disk so the new
     * document reflects the copied files.
     */
    @Override
    protected void dupeData(String name)
    {
        if (name.trim().isEmpty())
        {
            this.getContext().notifyError(UIKeys.PANELS_MODALS_EMPTY);

            return;
        }

        ModelEditorData data = this.panel.getData();

        if (data != null && !this.namesList.hasInHierarchy(name))
        {
            ModelRepository repository = (ModelRepository) this.panel.getType().getRepository();

            this.panel.save();

            repository.duplicate(data.getId(), name);
            repository.save(name, data.toData().asMap());
            this.namesList.addFile(name);
            repository.load(name, this.panel::fill);
        }
    }
}