package mchorse.bbs_mod.ui.framework.elements.input.list;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.audio.SoundLikeManager.LikedSound;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.List;
import java.util.function.Consumer;

public class UILikedSoundList extends UIList<LikedSound>
{
    public UILikedSoundList(Consumer<List<LikedSound>> callback)
    {
        super(callback);

        this.scroll.scrollItemSize = UIStringList.DEFAULT_HEIGHT;
    }

    @Override
    protected String elementToString(UIContext context, int i, LikedSound element)
    {
        return element.getDisplayName();
    }

    @Override
    protected void renderElementPart(UIContext context, LikedSound element, int i, int x, int y, boolean hover, boolean selected)
    {
        Link link = Link.create(element.getPath());
        boolean exists = BBSMod.getProvider().getFile(link) != null;
        int textColor = exists ? (hover ? Colors.HIGHLIGHT : Colors.WHITE) : Colors.RED;
        String display = context.batcher.getFont().limitToWidth(element.getDisplayName(), this.getElementTextWidth(element));

        context.batcher.textShadow(display, x + 4, y + (this.scroll.scrollItemSize - context.batcher.getFont().getHeight()) / 2, textColor);
    }
}
