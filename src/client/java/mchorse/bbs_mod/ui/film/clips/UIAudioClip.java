package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.audio.SoundBuffer;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UISoundOverlayPanel;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;

import java.io.File;

public class UIAudioClip <T extends AudioClip> extends UIClip<T>
{
    public UIButton pickAudio;
    public UIIcon openFolder;
    public UIIcon extendDuration;
    public UITrackpad offset;
    public UITrackpad volume;

    public UIAudioClip(T clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.pickAudio = new UIButton(UIKeys.CAMERA_PANELS_AUDIO_PICK_AUDIO, (b) ->
        {
            UISoundOverlayPanel panel = new UISoundOverlayPanel(this::setAudio, this.getContext());

            UIOverlay.addOverlay(this.getContext(), panel.set(this.clip.audio.get()));
        });

        this.openFolder = new UIIcon(Icons.FOLDER, (b) ->
        {
            Link link = this.clip.audio.get();
            File file = BBSMod.getAudioFolder();

            if (link != null)
            {
                File audioFile = BBSMod.getProvider().getFile(link);

                if (audioFile.exists())
                {
                    file = audioFile.getParentFile();
                }
            }

            UIUtils.openFolder(file);
        });

        this.extendDuration = new UIIcon(Icons.RIGHTLOAD, (b) -> this.resizeToAudio(false));
        this.extendDuration.tooltip(UIKeys.CAMERA_PANELS_AUDIO_EXTEND_DURATION);

        this.offset = new UITrackpad((v) -> this.clip.offset.set(v.intValue()));
        this.offset.integer();
        this.view(this.offset, this.clip.offset, () -> (double) this.clip.offset.get());

        this.volume = this.bind(new UITrackpad(), this.clip.volume);
        this.volume.values(0.05F, 0.01F, 0.2F).increment(0.1F).tooltip(UIKeys.CAMERA_PANELS_AUDIO_VOLUME);
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(this.getMediaTitle(),
            UI.row(this.pickAudio, this.extendDuration.wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT), this.openFolder.wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT)),
            UI.label(UIKeys.CAMERA_PANELS_AUDIO_OFFSET).marginTop(UIConstants.SECTION_GAP), this.offset,
            UI.label(UIKeys.CAMERA_PANELS_AUDIO_VOLUME).marginTop(UIConstants.SECTION_GAP), this.volume
        ));
    }

    /**
     * Length of the media file in seconds (0 when it can't be read).
     */
    protected double getMediaDuration(Link link)
    {
        SoundBuffer buffer = BBSModClient.getSounds().get(link, true);

        return buffer == null ? 0D : buffer.getDuration();
    }

    protected IKey getMediaTitle()
    {
        return UIKeys.C_CLIP.get("bbs:audio");
    }

    protected void setAudio(Link link)
    {
        this.clip.audio.set(link);
        this.resizeToAudio(true);
    }

    private void resizeToAudio(boolean avoidOverlap)
    {
        Link link = this.clip.audio.get();

        if (link != null)
        {
            double mediaDuration = this.getMediaDuration(link);

            if (mediaDuration > 0D)
            {
                int duration = (int) ((mediaDuration * 20) - this.clip.offset.get());

                if (avoidOverlap && this.clip.getParent() instanceof Clips clips)
                {
                    int tick = this.clip.tick.get();
                    int layer = this.clip.layer.get();

                    for (Clip clip : clips.get())
                    {
                        if (clip.layer.get() == layer && clip.tick.get() > tick)
                        {
                            duration = Math.min(duration, clip.tick.get() - tick);
                        }
                    }
                }

                this.clip.duration.set(duration);
                this.fillData();
            }
        }
    }
}
