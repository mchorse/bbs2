package mchorse.bbs_mod.ui.model_blocks;

import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.function.Consumer;

public class UIModelBlockEntityList extends UIList<ModelBlockEntity>
{
    public UIModelBlockEntityList(Consumer<List<ModelBlockEntity>> callback)
    {
        super(callback);

        this.scroll.scrollItemSize = 20;
    }

    @Override
    protected String elementToString(UIContext context, int i, ModelBlockEntity element)
    {
        Form form = element.getProperties().getForm();

        if (form != null)
        {
            return form.getDisplayName();
        }

        BlockPos pos = element.getPos();

        return "(" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")";
    }

    @Override
    protected void renderElementPart(UIContext context, ModelBlockEntity element, int i, int x, int y, boolean hover, boolean selected)
    {
        Form form = element.getProperties().getForm();
        int width = Math.max(0, this.area.w - (form == null ? 8 : 38));
        String label = context.batcher.getFont().limitToWidth(this.elementToString(context, i, element), width);

        context.batcher.textShadow(label, x + 4, y + (this.scroll.scrollItemSize - context.batcher.getFont().getHeight()) / 2, hover ? Colors.HIGHLIGHT : Colors.WHITE);

        if (form != null)
        {
            int formX = x + this.area.w - 30;
            int formY = y - 10;

            context.batcher.clip(formX, y, 40, 20, context);
            FormUtilsClient.renderUI(form, context, formX, formY, formX + 40, formY + 40);
            context.batcher.unclip(context);
        }
    }
}
