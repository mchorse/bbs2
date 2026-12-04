package mchorse.bbs_mod.ui.utility.audio;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.audio.SoundManager;
import mchorse.bbs_mod.audio.SoundPlayer;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UISoundOverlayPanel;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.undo.IUIUndoProvider;
import mchorse.bbs_mod.ui.utils.undo.UIUndoKeys;

public class UIAudioEditorPanel extends UIDashboardPanel implements IUIUndoProvider
{
    public UIIcon pickAudio;
    public UIIcon plause;
    public UIIcon saveColors;
    public UIAudioEditor audioEditor;

    public UIAudioEditorPanel(UIDashboard dashboard)
    {
        super(dashboard);

        this.pickAudio = new UIIcon(Icons.MORE, (b) ->
        {
            UISoundOverlayPanel panel = new UISoundOverlayPanel(this::openAudio);

            UIOverlay.addOverlay(this.getContext(), panel);
            panel.set(this.audioEditor.getAudio());
        });
        this.plause = new UIIcon(() ->
        {
            SoundPlayer player = this.audioEditor.getPlayer();

            if (player == null)
            {
                return Icons.STOP;
            }

            return player.isPlaying() ? Icons.PAUSE : Icons.PLAY;
        }, (b) -> this.audioEditor.togglePlayback());
        this.saveColors = new UIIcon(Icons.SAVED, (b) -> this.saveColors());
        this.audioEditor = new UIAudioEditor();
        this.audioEditor.full(this);

        this.topBarIcon(this.pickAudio, UIKeys.CAMERA_PANELS_AUDIO_PICK_AUDIO);
        this.topBarIcon(this.plause, UIKeys.CAMERA_EDITOR_KEYS_EDITOR_PLAUSE);
        this.topBarIcon(this.saveColors, UIKeys.GENERAL_SAVE);
        this.setupTopBarActions(this.plause, this.saveColors, this.pickAudio);

        this.add(this.audioEditor);
        this.add(new UIUndoKeys(this, UIKeys.AUDIO_TITLE).full(this));

        this.openAudio(null);

        this.keys().register(Keys.PLAUSE, this.audioEditor::togglePlayback);
        this.keys().register(Keys.SAVE, this::saveColors);
        this.keys().register(Keys.OPEN_DATA_MANAGER, this.pickAudio::clickItself);
    }

    @Override
    public void undo()
    {
        this.audioEditor.undo();
    }

    @Override
    public void redo()
    {
        this.audioEditor.redo();
    }

    @Override
    public void delete()
    {
        this.audioEditor.delete();
    }

    private void openAudio(Link link)
    {
        this.audioEditor.setup(link);
        this.saveColors.setEnabled(this.audioEditor.isEditing());
    }

    private void saveColors()
    {
        Link audio = this.audioEditor.getAudio();
        SoundManager sounds = BBSModClient.getSounds();

        sounds.saveColorCodes(new Link(audio.source, audio.path + ".json"), this.audioEditor.getColorCodes());
        sounds.deleteSound(audio);
    }
}
