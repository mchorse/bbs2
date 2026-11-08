package mchorse.bbs_mod.ui.film.clips.shader;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.colors.Colors;

public class UIShaderOptionHeader extends UIElement
{
    public static final int HEADER_HEIGHT = 16;

    private final String title;

    public UIShaderOptionHeader(String title)
    {
        this.title = title;

        this.h(HEADER_HEIGHT);
    }

    @Override
    public void render(UIContext context)
    {
        FontRenderer font = context.batcher.getFont();
        Area a = this.area;

        context.batcher.text(font.limitToWidth(this.title, a.w), a.x, a.my(font.getHeight()), Colors.WHITE, true);
        context.batcher.box(a.x, a.ey() - 1, a.ex(), a.ey(), BBSColors.a100());

        super.render(context);
    }
}
