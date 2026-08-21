package mchorse.bbs_mod.ui.film.audio;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.context.UISearchListContextMenu;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.utils.Label;
import mchorse.bbs_mod.ui.utils.UIConstants;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class UIAudioRecordingOverlayPanel extends UIPromptOverlayPanel
{
    public static String currentDevice;

    public UIAudioRecordingOverlayPanel(IKey title, IKey message, Consumer<String> callback)
    {
        super(title, message, callback);

        if (currentDevice == null)
        {
            currentDevice = OpenALRecorder.defaultCaptureDevice();
        }

        UIButton button = new UIButton(IKey.constant(currentDevice), (b) ->
        {
            List<String> devices = OpenALRecorder.listCaptureDevices();
            List<Label<String>> newDevices = new ArrayList<>();

            for (String device : devices)
            {
                newDevices.add(new Label<>(IKey.constant(OpenALRecorder.displayName(device)), device));
            }

            UISearchListContextMenu<String> listMenu = new UISearchListContextMenu<>(UIKeys.GENERAL_SEARCH, newDevices, (v) ->
            {
                b.label = v.title;
                currentDevice = v.value;
            });

            listMenu.set(currentDevice);
            this.getContext().replaceContextMenu(listMenu);
        });

        button.label = IKey.constant(OpenALRecorder.displayName(currentDevice));
        button.relative(this.bar).y(-UIConstants.MARGIN).w(1F).anchorY(1F);
        this.add(button);
    }

    @Override
    public void applyDefaultSize()
    {
        super.applyDefaultSize();

        this.h(120);
    }
}