package mchorse.bbs_mod.ui.framework.elements;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.ui.ValueSections;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

/**
 * A collapsible section: a clickable header bar (a fold arrow and a title sitting
 * inside a tinted card) and a body of fields that toggles open and closed. Put any
 * parameters into {@link #fields} and stack sections inside a scroll view.
 *
 * <p>Call {@link #rememberAs(String)} to make the section remember whether the user last
 * left it expanded or collapsed, so it restores that choice even after the panel is rebuilt or
 * the game is restarted. The memory is global and persistent — it's stored in
 * {@link BBSSettings#sectionStates}, keyed by the given id. Until then the state is per-instance
 * and resets on rebuild.</p>
 */
public class UISection extends UIElement
{
    private static final int HEADER_HEIGHT = 10;
    private static final int ARROW_SIZE = 8;
    private static final float HOVER_HIGHLIGHT_ALPHA = 0.15F;
    private static final int FIELDS_TOP_MARGIN = 5;

    public UILabel title;
    public UIElement fields;

    private String id;
    private boolean expanded;

    public UISection()
    {
        this(IKey.EMPTY);
    }

    public UISection(IKey title)
    {
        this(title, true);
    }

    public UISection(IKey title, boolean expanded)
    {
        super();

        this.expanded = expanded;

        this.title = new UILabel(title)
        {
            @Override
            public void render(UIContext context)
            {
                UISection.this.renderHeader(context, this);

                /* renderHeader stands in for the base render, which is what registers a
                 * hovered element's tooltip — so do it here, or the header tooltip never shows */
                if (this.tooltip != null && this.area.isInside(context))
                {
                    context.tooltip.set(context, this);
                }
            }
        };
        this.title.h(HEADER_HEIGHT);

        this.fields = new UIElement();
        this.fields.column().stretch().vertical().height(20);
        this.fields.marginTop(FIELDS_TOP_MARGIN);

        this.column(UIConstants.MARGIN).stretch().vertical().padding(4);
        this.add(this.title);

        if (this.expanded)
        {
            this.add(this.fields);
        }
    }

    /**
     * Remember this section's open/closed state across rebuilds and restarts, keyed by {@code id}:
     * seed the current state from what was stored last (falling back to the present default), and
     * persist every later toggle under that id.
     */
    public void rememberAs(String id)
    {
        this.id = id;

        ValueSections states = BBSSettings.sectionStates;

        this.setExpanded(states == null ? this.expanded : states.get(id, this.expanded));
    }

    public UISection title(IKey title)
    {
        this.title.label = title;

        return this;
    }

    /**
     * Attach an explanatory tooltip to the section's header row (only the header, so the
     * fields below stay tooltip-free when the section is expanded).
     */
    public UISection tooltip(IKey tooltip)
    {
        this.title.tooltip(tooltip);

        return this;
    }

    public boolean isExpanded()
    {
        return this.expanded;
    }

    public void toggle()
    {
        this.setExpanded(!this.expanded);
    }

    public void setExpanded(boolean expanded)
    {
        if (this.expanded == expanded)
        {
            return;
        }

        this.expanded = expanded;

        if (this.id != null && BBSSettings.sectionStates != null)
        {
            BBSSettings.sectionStates.set(this.id, expanded);
        }

        if (expanded)
        {
            this.add(this.fields);
        }
        else
        {
            this.fields.removeFromParent();
        }

        this.resizeParent();
    }

    public void resizeParent()
    {
        /* Toggling changes this section's height, which changes the height of any
         * auto-sized ancestor too — so the re-layout must start from the scroll
         * view the sections stack in (however deeply this one is nested), not from
         * the direct parent, or everything below keeps its stale position. */
        UIElement target = this.getParent();
        UIElement current = target;

        while (current != null)
        {
            if (current instanceof UIScrollView)
            {
                target = current;

                break;
            }

            current = current.getParent();
        }

        if (target != null)
        {
            target.resize();
        }
    }

    @Override
    public void render(UIContext context)
    {
        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSColors.a75());

        if (this.isHeaderHovered(context))
        {
            context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.getHeaderBottom(), Colors.setA(Colors.WHITE, HOVER_HIGHLIGHT_ALPHA));
        }

        /* The block is the raised (light) surface, so inputs inside it drop to the deep surface to
         * stay readable - mirroring how the film editor scopes lightInputs for its dark panels. */
        boolean lightInputs = BBSColors.lightInputs;

        BBSColors.lightInputs = false;

        try
        {
            super.render(context);
        }
        finally
        {
            BBSColors.lightInputs = lightInputs;
        }
    }

    private void renderHeader(UIContext context, UILabel title)
    {
        Area header = title.area;
        FontRenderer font = context.batcher.getFont();

        this.renderArrow(context, header.ex() - ARROW_SIZE / 2F, header.my());

        String label = font.limitToWidth(title.label.get(), header.w - ARROW_SIZE - 2);

        context.batcher.textShadow(label, header.x, header.my() - font.getHeight() / 2, title.color);
    }

    /**
     * Draw the fold arrow centred at {@code cx}/{@code cy}: a down arrow when open, a right
     * arrow when collapsed.
     */
    private void renderArrow(UIContext context, float cx, float cy)
    {
        context.batcher.icon(this.expanded ? Icons.ARROW_SMALL_DOWN : Icons.ARROW_SMALL, Colors.WHITE, cx, cy, 0.5F, 0.5F);
    }

    /**
     * The header's clickable/hover region: the full width of the section from its top down to
     * {@link #getHeaderBottom()} — deliberately larger than the title label and aligned with where
     * the hover highlight appears, so it is obvious and forgiving to click the toggle.
     */
    private boolean isHeaderHovered(UIContext context)
    {
        return context.mouseX >= this.area.x && context.mouseX < this.area.ex()
            && context.mouseY >= this.area.y && context.mouseY < this.getHeaderBottom();
    }

    /**
     * How far down the header's clickable band reaches: to the top of the fields when expanded (so it
     * also covers the gap that {@link #FIELDS_TOP_MARGIN} opens below the title), or the whole section
     * when collapsed (no fields, so the entire block toggles).
     */
    private int getHeaderBottom()
    {
        return this.title.area.ey() + UIConstants.MARGIN + 1;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.isHeaderHovered(context))
        {
            this.toggle();

            return true;
        }

        return super.subMouseClicked(context);
    }
}
