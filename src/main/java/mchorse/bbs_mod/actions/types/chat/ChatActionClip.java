package mchorse.bbs_mod.actions.types.chat;

import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.text.Text;

import java.util.function.Consumer;

public class ChatActionClip extends ActionClip
{
    /**
     * Client-side sink that drops the message into the local chat. Assigned by
     * the client entrypoint, stays null on a dedicated server (where the client
     * action never runs). Kept as a bridge so this common class never touches
     * client-only chat classes. The message is added with no message indicator,
     * which is what keeps the system-message "white line" off of it.
     */
    public static Consumer<Text> chatDisplay;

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
        if (chatDisplay != null)
        {
            chatDisplay.accept(Text.literal(StringUtils.processColoredText(this.message.get())));
        }
    }

    @Override
    protected Clip create()
    {
        return new ChatActionClip();
    }
}
