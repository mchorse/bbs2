package mchorse.bbs_mod.events.register;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.film.replays.TimelineSection;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * Posted once BBS's own replay timeline sections exist, so addons can add sections
 * that gather their own tracks (see {@link TimelineSection#register}), and decorate
 * their forms' tracks (see {@link TimelineSection#decorator}).
 */
public class RegisterTimelineSectionsEvent
{
    public TimelineSection register(String id, IKey label, int color, Predicate<UIKeyframeSheet> owns)
    {
        return TimelineSection.register(id, label, color, owns);
    }

    public void decorator(BiConsumer<Form, List<UIKeyframeSheet>> decorator)
    {
        TimelineSection.decorator(decorator);
    }
}
