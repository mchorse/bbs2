package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.Marker;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Scale;
import mchorse.bbs_mod.ui.utils.TimelineSnap;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.graphics.window.BBSInput;

import java.util.List;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

public class UITimelineMarkers
{
    private final Supplier<Film> film;
    private final Area area;
    private final Scale scale;
    private final LongSupplier offset;
    private final Area handle = new Area();

    private Marker dragging;
    private Marker lastClicked;
    private int startX;
    private int startTick;
    private double startMouseTick;
    private boolean moved;

    public UITimelineMarkers(Supplier<Film> film, Scale scale)
    {
        this(film, scale, () -> 0L);
    }

    public UITimelineMarkers(Supplier<Film> film, Scale scale, LongSupplier offset)
    {
        this.film = film;
        this.area = scale.area;
        this.scale = scale;
        this.offset = offset;
    }

    public boolean isDragging()
    {
        return this.dragging != null;
    }

    public void addSnapPoints(TimelineSnap snap)
    {
        Film film = this.film.get();

        if (film == null)
        {
            return;
        }

        long offset = this.offset.getAsLong();

        for (Marker marker : film.markers.getList())
        {
            snap.add(marker.tick.get() - offset);
        }
    }

    public boolean mouseClicked(UIContext context)
    {
        if (this.isDragging())
        {
            return true;
        }

        Marker marker = context.mouseButton == 0 ? this.find(context) : null;

        if (marker != null && marker == this.lastClicked && context.isDoubleClick())
        {
            this.lastClicked = null;

            UIOverlay.addOverlay(context, new UIMarkerOverlayPanel(marker));

            return true;
        }

        this.lastClicked = marker;

        if (marker == null)
        {
            return false;
        }

        this.dragging = marker;
        this.startX = context.mouseX;
        this.startTick = marker.tick.get();
        this.startMouseTick = this.scale.from(context.mouseX);
        this.moved = false;

        return true;
    }

    public void drag(UIContext context)
    {
        if (!this.isDragging())
        {
            return;
        }

        Film film = this.film.get();

        if (film == null || film.markers.getList().stream().noneMatch(marker -> marker == this.dragging))
        {
            this.dragging = null;

            return;
        }

        if (!this.moved && Math.abs(context.mouseX - this.startX) <= 2)
        {
            return;
        }

        this.moved = true;
        this.lastClicked = null;
        double delta = this.scale.from(context.mouseX) - this.startMouseTick;
        int tick = (int) Math.max(0L, Math.min(Integer.MAX_VALUE, Math.round(this.startTick + delta)));

        if (tick != this.dragging.tick.get())
        {
            this.dragging.tick.set(tick);
        }
    }

    public boolean mouseReleased(UIContext context)
    {
        if (!this.isDragging())
        {
            return false;
        }

        if (context.mouseButton == 0)
        {
            this.drag(context);

            this.dragging = null;
        }

        return true;
    }

    private boolean isVisible(int x)
    {
        return x >= this.area.x - 2 && x <= this.area.ex() + 2;
    }

    private Area getHandle(UIContext context, Marker marker, int x)
    {
        FontRenderer font = context.batcher.getFont();
        int width = font.getWidth(marker.getDisplayLabel()) + 3;

        if (x + 1 + width > this.area.ex())
        {
            x -= width + 1;
        }

        this.handle.set(x + 1, this.area.y, width, font.getHeight() + 4);

        return this.handle;
    }

    private Marker find(UIContext context)
    {
        Film film = this.film.get();

        if (film == null || context.hasContextMenu() || !this.area.isInside(context))
        {
            return null;
        }

        List<Marker> markers = film.markers.getList();

        for (int i = markers.size() - 1; i >= 0; i--)
        {
            Marker marker = markers.get(i);
            int x = (int) this.scale.to(marker.tick.get() - this.offset.getAsLong());

            if (this.isVisible(x) && this.getHandle(context, marker, x).isInside(context))
            {
                return marker;
            }
        }

        return null;
    }

    public void render(UIContext context)
    {
        Film film = this.film.get();

        if (film == null)
        {
            return;
        }

        Marker hovered = this.isDragging() ? this.dragging : this.find(context);

        for (Marker marker : film.markers.getList())
        {
            int x = (int) this.scale.to(marker.tick.get() - this.offset.getAsLong());

            if (!this.isVisible(x))
            {
                continue;
            }

            int color = marker.color.get() | Colors.A100;
            Area handle = this.getHandle(context, marker, x);
            boolean active = marker == hovered;

            context.batcher.box(x, this.area.y, x + 1, this.area.ey(), color);
            context.batcher.textCard(marker.getDisplayLabel(), handle.x + 2, handle.y + 2, active ? Colors.HIGHLIGHT : Colors.WHITE, Colors.setA(color, active ? 1F : 0.78F), 2);
        }

        if (hovered != null)
        {
            context.requestCursor(BBSInput.HRESIZE_CURSOR);
        }
    }
}
