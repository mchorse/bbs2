package mchorse.bbs_mod.ui.framework.elements.overlay;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.events.UIOverlayCloseEvent;
import mchorse.bbs_mod.ui.framework.elements.utils.EventPropagation;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIText;
import mchorse.bbs_mod.ui.help.IUIHelpBlocker;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.Consumer;

public class UIOverlayPanel extends UIElement implements IUIHelpBlocker
{
    public UILabel title;
    public UIElement icons;
    public UIIcon close;
    public UIElement content;

    private boolean moving;
    private int lastX;
    private int lastY;

    private int initialOffsetX;
    private int initialOffsetY;

    public UIOverlayPanel(IKey title)
    {
        super();

        this.title = UI.label(title);
        this.close = new UIIcon(Icons.CLOSE, (b) -> this.close());
        this.content = new UIElement();
        this.icons = new UIElement();

        this.title.labelAnchor(0, 0.5F).relative(this).xy(UIConstants.SCROLL_PADDING, 0).w(0.6F).h(20);
        this.icons.relative(this).x(1F, -20).y(0).w(20).h(1F).column(0).stretch();
        this.content.relative(this).xy(0, 20).w(1F, -20).h(1F, -20);

        this.icons.add(this.close);

        this.add(this.title, this.icons, this.content);

        this.mouseEventPropagataion(EventPropagation.BLOCK_INSIDE);
    }

    /**
     * Apply this panel's default on-screen size to its own flex. Called by
     * {@link UIOverlay#addOverlay(UIContext, UIOverlayPanel)} when the overlay is opened
     * without an explicit size, so a panel controls how large it opens by default. The base
     * is half the screen; subclasses override with a size that fits their content (in pixels,
     * screen fractions, or a mix). Callers that need a runtime-computed size keep using the
     * {@code addOverlay(..., w, h)} overloads instead.
     */
    public void applyDefaultSize()
    {
        this.wh(0.5F, 0.5F);
    }

    /**
     * Fits a top-anchored message above controls anchored to the content's bottom.
     * Call after laying out the children so wrapped text and control sizes are available.
     */
    protected void fitMessageHeight(UIText message)
    {
        if (this.content.area.w <= 0)
        {
            return;
        }

        int controlsTop = this.content.area.ey();

        for (IUIElement child : this.content.getChildren())
        {
            if (child instanceof UIElement element && element != message && element.isVisible())
            {
                controlsTop = Math.min(controlsTop, element.area.y);
            }
        }

        int messageBottom = message.isVisible() ? message.area.ey() + UIConstants.SCROLL_PADDING : this.content.area.y + UIConstants.SCROLL_PADDING;
        int height = messageBottom - this.area.y + this.content.area.ey() - controlsTop;
        int iconsHeight = 0;

        for (IUIElement child : this.icons.getChildren())
        {
            if (child instanceof UIElement element && element.isVisible())
            {
                iconsHeight += element.getHeightForWidth(this.icons.area.w) + element.margin.vertical();
            }
        }

        height = Math.max(height, iconsHeight);

        if (this.area.h != height)
        {
            this.h(height);

            super.resize();
        }
    }

    public void setInitialOffset(int x, int y)
    {
        this.initialOffsetX = x;
        this.initialOffsetY = y;
    }

    public void onClose(Consumer<UIOverlayCloseEvent> callback)
    {
        this.events.register(UIOverlayCloseEvent.class, callback);
    }

    public void close()
    {
        UIElement parent = this.getParent();

        if (parent instanceof UIOverlay)
        {
            ((UIOverlay) parent).closeItself();
        }
    }

    public void confirm()
    {}

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.title.area.isInside(context))
        {
            if (Window.isCtrlPressed())
            {
                this.flex.x.offset = this.initialOffsetX;
                this.flex.y.offset = this.initialOffsetY;

                this.getParent().resize();

                return true;
            }

            this.moving = true;
            this.lastX = context.mouseX;
            this.lastY = context.mouseY;

            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        this.moving = super.subMouseReleased(context);

        return false;
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        if (!context.isFocused())
        {
            if (context.isPressed(Keys.CLOSE))
            {
                this.close();

                return true;
            }
            else if (context.isPressed(Keys.CONFIRM))
            {
                this.confirm();

                return true;
            }
        }

        return super.subKeyPressed(context);
    }

    @Override
    public void render(UIContext context)
    {
        if (this.moving && (context.mouseX != this.lastX || context.mouseY != this.lastY))
        {
            int dx = context.mouseX - this.lastX;
            int dy = context.mouseY - this.lastY;
            int lastX = this.area.x;
            int lastY = this.area.y;

            this.flex.x.offset += lastX - this.flex.getX() + dx;
            this.flex.y.offset += lastY - this.flex.getY() + dy;

            this.getParent().resize();

            this.flex.x.offset += this.area.x - lastX - dx;
            this.flex.y.offset += this.area.y - lastY - dy;

            this.lastX = context.mouseX;
            this.lastY = context.mouseY;
        }

        this.renderBackground(context);

        super.render(context);
    }

    protected void renderBackground(UIContext context)
    {
        context.batcher.dropShadow(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 10, BBSColors.panelShadowOpaqueColor(), BBSColors.panelShadowTransparentColor());
        this.area.render(context.batcher, BBSColors.a75());
        this.icons.area.render(context.batcher, BBSColors.a25());
        context.batcher.box(this.area.x, this.area.y, this.area.ex() - 20, this.area.y + 20, BBSColors.a50());

        if (this.close.area.isInside(context))
        {
            this.close.area.render(context.batcher, Colors.RED | Colors.A100);
        }

        if (this.title.area.isInside(context))
        {
            context.batcher.icon(Icons.ALL_DIRECTIONS, Colors.GRAY, this.area.mx(), this.title.area.my(), 0.5F, 0.5F);
        }
    }

    public void onClose()
    {
        this.events.emit(new UIOverlayCloseEvent(this));
    }
}
