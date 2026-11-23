package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.events.register.RegisterTimelineSectionsEvent;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * A collapsible section of the replay timeline. BBS's own sections are decided by
 * {@link UIReplaysEditor#sectionOf(UIKeyframeSheet)}; sections registered by addons
 * ({@link RegisterTimelineSectionsEvent}) claim their sheets with a predicate, ahead
 * of BBS's own, and are listed right after the form section.
 */
public class TimelineSection
{
    private static final List<TimelineSection> SECTIONS = new ArrayList<>();
    private static final List<BiConsumer<Form, List<UIKeyframeSheet>>> DECORATORS = new ArrayList<>();

    public static final TimelineSection LAYER = builtIn("layer", UIKeys.FILM_REPLAYS_SECTION_LAYER, Colors.ACTIVE);
    public static final TimelineSection POSE = builtIn("pose", UIKeys.FILM_REPLAYS_SECTION_POSE, Colors.RED);
    public static final TimelineSection FORM = builtIn("form", UIKeys.FILM_REPLAYS_SECTION_FORM, Colors.CYAN);
    public static final TimelineSection POSITION_ROTATION = builtIn("position_rotation", UIKeys.FILM_REPLAYS_SECTION_POSITION_ROTATION, Colors.BLUE);
    public static final TimelineSection STATES = builtIn("states", UIKeys.FILM_REPLAYS_SECTION_STATES, Colors.YELLOW);
    public static final TimelineSection INPUT = builtIn("input", UIKeys.FILM_REPLAYS_SECTION_INPUT, Colors.GREEN);
    public static final TimelineSection EQUIPMENT = builtIn("equipment", UIKeys.FILM_REPLAYS_SECTION_EQUIPMENT, Colors.ORANGE);
    public static final TimelineSection DISPLAY = builtIn("display", UIKeys.FILM_REPLAYS_SECTION_DISPLAY, Colors.WHITE & Colors.RGB);
    public static final TimelineSection IK = builtIn("ik", UIKeys.FILM_REPLAYS_SECTION_IK, Colors.MAGENTA);
    public static final TimelineSection PHYSICS = builtIn("physics", UIKeys.FILM_REPLAYS_SECTION_PHYSICS, Colors.PINK);

    private static int addonSections;

    public final String id;
    public final IKey label;
    public final int color;

    /** Which sheets belong to this section; null for BBS's own sections */
    private final Predicate<UIKeyframeSheet> owns;

    static
    {
        BBSMod.events.post(new RegisterTimelineSectionsEvent());
    }

    private static TimelineSection builtIn(String id, IKey label, int color)
    {
        TimelineSection section = new TimelineSection(id, label, color, null);

        SECTIONS.add(section);

        return section;
    }

    /**
     * Register an addon's section. Its id must be unique (it's also the key its folded
     * state is remembered under), and the predicate is asked about every sheet of a
     * replay timeline whenever the timeline is rebuilt.
     */
    public static TimelineSection register(String id, IKey label, int color, Predicate<UIKeyframeSheet> owns)
    {
        for (TimelineSection section : SECTIONS)
        {
            if (section.id.equals(id))
            {
                throw new IllegalStateException("Timeline section \"" + id + "\" is already registered!");
            }
        }

        TimelineSection section = new TimelineSection(id, label, color, owns);

        addonSections += 1;
        SECTIONS.add(SECTIONS.indexOf(FORM) + addonSections, section);

        return section;
    }

    /**
     * Register a decorator of a form's own property sheets in replay timelines. It may
     * retitle, recolor, reorder, remove sheets or nest them into sub groups
     * ({@link UIKeyframeSheet#subGroup}). BBS's material and bone sheets come after it.
     */
    public static void decorator(BiConsumer<Form, List<UIKeyframeSheet>> decorator)
    {
        DECORATORS.add(decorator);
    }

    public static void decorate(Form form, List<UIKeyframeSheet> sheets)
    {
        for (BiConsumer<Form, List<UIKeyframeSheet>> decorator : DECORATORS)
        {
            decorator.accept(form, sheets);
        }
    }

    public static List<TimelineSection> values()
    {
        return Collections.unmodifiableList(SECTIONS);
    }

    /** The addon section that claims the sheet, or null when none does */
    public static TimelineSection claim(UIKeyframeSheet sheet)
    {
        for (TimelineSection section : SECTIONS)
        {
            if (section.owns != null && section.owns.test(sheet))
            {
                return section;
            }
        }

        return null;
    }

    private TimelineSection(String id, IKey label, int color, Predicate<UIKeyframeSheet> owns)
    {
        this.id = id;
        this.label = label;
        this.color = color;
        this.owns = owns;
    }
}
