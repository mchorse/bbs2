package mchorse.bbs_mod.ui.dashboard.debug;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.forms.editors.utils.UIFormRenderer;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import net.minecraft.world.level.block.Blocks;

/**
 * UIFormRenderer inside UIScrollView (dev). Tall content to inspect clip/viewport defects.
 */
public class UIFormScrollDebugPanel extends UIElement
{
    public final UIFormRenderer renderer;

    public UIFormScrollDebugPanel()
    {
        super();

        BlockForm form = new BlockForm();

        form.blockState.set(Blocks.GRASS_BLOCK.defaultBlockState());

        this.renderer = new UIFormRenderer();
        this.renderer.form = form;

        UIScrollView scroll = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING, this.renderer);

        this.renderer.relative(scroll).h(1F);

        for (int i = 1; i <= 20; i++)
        {
            scroll.add(new UIButton(IKey.constant("Button " + i), null));
        }

        UIElement column = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                this.area.render(context.batcher, BBSColors.a50());

                super.render(context);
            }
        };
        column.relative(this).x(0.5F).y(0.5F).w(0.5F).h(0.5F).anchor(0.5F, 0.5F);
        scroll.full(column);
        column.add(scroll);

        this.add(column);
    }
}
