package mchorse.bbs_mod.ui.dashboard.textures;

import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageBarOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import org.joml.Vector2i;

import java.util.function.BiConsumer;

public class UIResizeTextureOverlayPanel extends UIMessageBarOverlayPanel
{
    public UITrackpad x;
    public UITrackpad y;
    public UIIcon scale;
    public UIButton resize;

    private final BiConsumer<Vector2i, Boolean> callback;

    public UIResizeTextureOverlayPanel(int w, int h, BiConsumer<Vector2i, Boolean> size)
    {
        super(UIKeys.TEXTURES_RESIZE_TITLE, UIKeys.TEXTURES_RESIZE_DESCRIPTION);

        this.callback = size;

        this.x = new UITrackpad();
        this.x.integer().limit(1, 4096, true).setValue(w);
        this.x.tooltip(UIKeys.SNOWSTORM_APPEARANCE_WIDTH);
        this.y = new UITrackpad();
        this.y.integer().limit(1, 4096, true).setValue(h);
        this.y.tooltip(UIKeys.SNOWSTORM_APPEARANCE_HEIGHT);
        this.scale = new UIIcon(Icons.SCALE, (b) ->
        {
            b.active(!b.isActive());
            this.updateMode();
        });
        this.scale.wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT);
        this.scale.tooltip(UIKeys.TEXTURES_SCALE);
        this.scale.highlight(() -> this.scale.isActive() ? Direction.BOTTOM : null);
        this.resize = new UIButton(UIKeys.TEXTURES_RESIZE, (b) -> this.confirm());

        this.bar.remove(this.confirm);
        this.bar.column().vertical().stretch();
        this.bar.add(UI.row(this.x, this.y), UI.row(this.scale, this.resize));
    }

    private void updateMode()
    {
        boolean scale = this.scale.isActive();

        this.resize.label = scale ? UIKeys.TEXTURES_SCALE : UIKeys.TEXTURES_RESIZE;
        this.message.text(scale ? UIKeys.TEXTURES_SCALE_DESCRIPTION : UIKeys.TEXTURES_RESIZE_DESCRIPTION);
        this.resize();
    }

    @Override
    public void confirm()
    {
        if (this.callback != null)
        {
            this.callback.accept(new Vector2i((int) this.x.getValue(), (int) this.y.getValue()), this.scale.isActive());
        }

        super.confirm();
    }
}
