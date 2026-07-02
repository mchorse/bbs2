package mchorse.bbs_mod.ui.dashboard.panels;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.colors.Colors;

/**
 * A screen that displays a centered card with a banner image on top of
 * a dimmed backdrop. Subclasses fill the card with their content.
 */
public abstract class UICardScreen extends UIElement
{
    protected final UIElement card;
    protected final UIElement banner;
    protected final int bannerHeight;

    public UICardScreen(int cardW, int cardH, int bannerHeight)
    {
        this.bannerHeight = bannerHeight;

        this.card = new UIElement();
        this.card.relative(this).xy(0.5F, 0.5F).wh(cardW, cardH).anchor(0.5F);

        this.banner = new UIElement();
        this.banner.relative(this.card).xy(0, 0).w(1F).h(bannerHeight);

        this.banner.add(new UIRenderable((ctx) -> this.renderBanner(ctx, this.banner.area)));
        this.card.add(new UIRenderable((ctx) -> this.renderCard(ctx, this.card.area)), this.banner);
        this.add(new UIRenderable(this::renderBackdrop), this.card);
    }

    protected Link getBannerTexture()
    {
        return null;
    }

    protected void renderBackdrop(UIContext context)
    {
        int base = BBSSettings.baseSurface();
        int deep = BBSSettings.deepSurface();

        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), base);
        context.batcher.gradientVBox(this.area.x, this.area.ey() - this.area.h / 2, this.area.ex(), this.area.ey(), Colors.setA(deep, 0F), deep);
    }

    protected void renderCard(UIContext context, Area area)
    {
        int bg = BBSSettings.raisedSurface();
        int border = BBSSettings.color(BBSSettings.dividerColor(), Colors.A12);
        int accent = BBSSettings.primaryColor.get();

        context.batcher.dropShadow(area.x, area.y, area.ex(), area.ey(), 14, Colors.A50, 0);
        context.batcher.box(area.x, area.y, area.ex(), area.ey(), bg);
        context.batcher.outline(area.x, area.y, area.ex(), area.ey(), border);

        int sepY = area.y + this.bannerHeight;
        int mid = area.mx();

        /* Bold accent seam — brightest at the center, fading toward the card edges */
        context.batcher.gradientHBox(area.x, sepY, mid, sepY + 2, Colors.setA(accent, 0F), Colors.A100 | accent);
        context.batcher.gradientHBox(mid, sepY, area.ex(), sepY + 2, Colors.A100 | accent, Colors.setA(accent, 0F));
        context.batcher.gradientVBox(area.x, sepY + 2, area.ex(), sepY + 48, Colors.A25 | accent, 0);
        context.batcher.gradientVBox(area.x, sepY + 2, area.ex(), sepY + 18, Colors.A50 | accent, 0);
    }

    protected void renderBanner(UIContext context, Area area)
    {
        Link bannerLink = this.getBannerTexture();

        if (bannerLink != null)
        {
            Texture texture = BBSModClient.getTextures().getTexture(bannerLink);

            if (texture != null)
            {
                float texW = texture.width;
                float texH = texture.height;
                float areaW = area.w;
                float areaH = area.h;

                float texAspect = texW / texH;
                float areaAspect = areaW / areaH;

                float u1;
                float u2;
                float v1;
                float v2;

                if (areaAspect > texAspect)
                {
                    float cropH = texW / areaAspect;

                    u1 = 0;
                    u2 = texW;
                    v1 = (texH - cropH) * 0.5F;
                    v2 = v1 + cropH;
                }
                else
                {
                    float cropW = texH * areaAspect;

                    u1 = (texW - cropW) * 0.5F;
                    u2 = u1 + cropW;
                    v1 = 0;
                    v2 = texH;
                }

                context.batcher.texturedBox(texture, Colors.WHITE, area.x, area.y, area.w, area.h, u1, v1, u2, v2, texture.width, texture.height);
            }
        }
    }
}
