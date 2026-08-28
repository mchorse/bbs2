package mchorse.bbs_mod.ui.film.audio;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.context.UISearchListContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageBarOverlayPanel;
import mchorse.bbs_mod.ui.utils.Label;
import mchorse.bbs_mod.ui.utils.UIConstants;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class UIAudioRecordingOverlayPanel extends UIMessageBarOverlayPanel
{
    public static String currentDevice;

    public UITextbox text;

    private final Consumer<String> filenameCallback;
    private final Runnable confirmCallback;

    public UIAudioRecordingOverlayPanel(IKey title, IKey message, Consumer<String> callback)
    {
        super(title, message);

        this.filenameCallback = callback;
        this.confirmCallback = null;
        this.text = new UITextbox(null);
        this.bar.prepend(this.text);

        this.addDeviceButton();
    }

    public UIAudioRecordingOverlayPanel(IKey title, Runnable callback)
    {
        super(title, IKey.EMPTY);

        this.filenameCallback = null;
        this.confirmCallback = callback;
        this.message.setVisible(false);

        this.addDeviceButton();
    }

    public static UIButton createDeviceButton()
    {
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
            b.getContext().replaceContextMenu(listMenu);
        });

        button.label = IKey.constant(OpenALRecorder.displayName(currentDevice));

        return button;
    }

    private void addDeviceButton()
    {
        UIButton button = createDeviceButton();

        button.relative(this.bar).y(-UIConstants.MARGIN).w(1F).anchorY(1F);
        this.add(button);
    }

    @Override
    protected void onAdd(UIElement parent)
    {
        super.onAdd(parent);

        if (this.text != null)
        {
            this.text.textbox.moveCursorToEnd();
            parent.getContext().focus(this.text);
        }
    }

    @Override
    public void applyDefaultSize()
    {
        this.w(260).h(this.text != null ? 120 : 80);
    }

    @Override
    public void confirm()
    {
        super.confirm();

        if (this.filenameCallback != null)
        {
            this.filenameCallback.accept(this.text.getText());
        }

        if (this.confirmCallback != null)
        {
            this.confirmCallback.run();
        }
    }
}
