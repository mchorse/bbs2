package mchorse.bbs_mod.ui.framework.elements.input.keyframes;

import mchorse.bbs_mod.film.replays.KeyframeLoop;
import mchorse.bbs_mod.film.replays.KeyframeSection;
import mchorse.bbs_mod.film.replays.KeyframeSections;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.bindings.IBinding;
import mchorse.bbs_mod.ui.framework.elements.bindings.Sync;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;

import java.util.function.Function;

/**
 * Settings of one loop section: its tick (moves the section's source keyframes too),
 * its repeat count and value accumulation. Undo/redo rebuilds the section list, so
 * the panel follows the section by its id and closes once the section is gone.
 */
public class UIKeyframeSectionOverlayPanel extends UIOverlayPanel
{
    public UITrackpad tick;
    public UITrackpad repeats;
    public UIToggle accumulate;

    private final KeyframeSections host;
    private final String id;
    private KeyframeSection section;

    public UIKeyframeSectionOverlayPanel(KeyframeSections host, KeyframeSection section)
    {
        super(UIKeys.KEYFRAMES_SECTION_TITLE);

        this.host = host;
        this.id = section.getId();
        this.section = section;

        this.tick = new UITrackpad((v) -> this.move(v.floatValue()));
        this.tick.add(new Sync<>(this.view((s) -> s.start, (s) -> (double) s.getStart()), () -> this.tick.isDragging() || this.tick.textbox.isFocused(), this.tick::setValue));
        this.repeats = new UITrackpad((v) -> this.setRepeats(v.intValue()));
        this.repeats.limit(section.repeats);
        this.repeats.add(new Sync<>(this.view((s) -> s.repeats, (s) -> (double) s.getRepeats()), () -> this.repeats.isDragging() || this.repeats.textbox.isFocused(), this.repeats::setValue));
        this.accumulate = new UIToggle(UIKeys.KEYFRAMES_SECTION_ACCUMULATE, (b) -> this.setAccumulate(b.getValue()));
        this.accumulate.tooltip(UIKeys.KEYFRAMES_SECTION_ACCUMULATE_TOOLTIP);
        this.accumulate.add(new Sync<>(this.view((s) -> s.accumulate, KeyframeSection::isAccumulating), () -> false, this.accumulate::setValue));

        this.content.column(UIConstants.MARGIN).vertical().stretch().padding(UIConstants.SCROLL_PADDING);
        this.content.add(UI.label(UIKeys.KEYFRAMES_TICK), this.tick);
        this.content.add(UI.label(UIKeys.KEYFRAMES_SECTION_REPEATS).marginTop(UIConstants.SECTION_GAP), this.repeats);
        this.content.add(this.accumulate.marginTop(UIConstants.SECTION_GAP));
    }

    private KeyframeSection resolve()
    {
        if (this.section != null && this.host.getList().contains(this.section))
        {
            return this.section;
        }

        this.section = null;

        for (KeyframeSection section : this.host.getList())
        {
            if (section.getId().equals(this.id))
            {
                this.section = section;

                break;
            }
        }

        return this.section;
    }

    private <T> IBinding<T> view(Function<KeyframeSection, BaseValueBasic<?>> target, Function<KeyframeSection, T> read)
    {
        return new IBinding<>()
        {
            @Override
            public BaseValueBasic<?> resolve()
            {
                KeyframeSection section = UIKeyframeSectionOverlayPanel.this.resolve();

                return section == null ? null : target.apply(section);
            }

            @Override
            public T read()
            {
                return read.apply(UIKeyframeSectionOverlayPanel.this.section);
            }

            @Override
            public void commit(T value)
            {
                throw new UnsupportedOperationException("Section settings commit through the panel's own callbacks");
            }
        };
    }

    private void move(float tick)
    {
        KeyframeSection section = this.resolve();

        if (section != null && !KeyframeLoop.move(section, tick))
        {
            /* Refused moves change nothing, so make the tick field show the real start again */
            BaseValue.bumpRevision();
        }
    }

    private void setRepeats(int repeats)
    {
        KeyframeSection section = this.resolve();

        if (section != null)
        {
            section.repeats.set(Math.min(repeats, section.maxRepeats()));
        }
    }

    private void setAccumulate(boolean accumulate)
    {
        KeyframeSection section = this.resolve();

        if (section != null)
        {
            section.accumulate.set(accumulate);
        }
    }

    @Override
    public void applyDefaultSize()
    {
        this.w(200).h(20 + this.content.getFlex().getH());
    }

    @Override
    public void render(UIContext context)
    {
        if (this.resolve() == null)
        {
            context.render.postRunnable(this::close);
        }

        super.render(context);
    }
}
