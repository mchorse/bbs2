package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.elements.UIElement;

import java.util.List;
import java.util.function.Consumer;

public class UIReplaysListPanel extends UIElement
{
    /** Plain wrapper the dock layout can reset the flex of, see UIDockLayout. */
    public final UIElement content = new UIElement();

    public final UIReplayList replays;

    public UIReplaysListPanel(UIFilmPanel panel, Consumer<List<Replay>> callback, Consumer<Form> formConsumer)
    {
        this.replays = new UIReplayList(callback, formConsumer, panel);

        this.replays.full(this.content);
        this.content.add(this.replays);

        this.content.full(this);
        this.add(this.content);
    }
}
