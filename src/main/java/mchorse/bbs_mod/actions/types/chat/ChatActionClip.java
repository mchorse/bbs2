package mchorse.bbs_mod.actions.types.chat;

import net.minecraft.util.text.TextComponentString;

import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.util.text.ITextComponent;

import java.util.function.Consumer;

public class ChatActionClip extends ActionClip
{
    /**
     * Callback assigned on the client side to post a message to the chat. It's
     * done this way to avoid registering a client variant of the clip.
     */
    public static Consumer<ITextComponent> postMessageClient;

    public final ValueString message = new ValueString("message", "");

    public ChatActionClip()
    {
        this.add(this.message);
    }

    @Override
    public boolean isClient()
    {
        return true;
    }

    @Override
    protected void applyClientAction(IEntity entity, Film film, Replay replay, int tick)
    {
        if (postMessageClient != null)
        {
            postMessageClient.accept(new TextComponentString(StringUtils.processColoredText(this.message.get())));
        }
    }

    @Override
    protected Clip create()
    {
        return new ChatActionClip();
    }
}
