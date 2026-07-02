package mchorse.bbs_mod.ui.help;

import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Global repository of help entries (title, description and guide link per help
 * key) and the entry point of the in-UI help system.
 *
 * Elements opt into the help system by attaching a help key via
 * {@link UIElement#helpKey(String)}. Clicking a help button (see
 * {@link #createButton(Direction)}) scans the current menu's element tree for
 * visible elements with registered keys and offers them in a context menu that
 * highlights the hovered element on the screen.
 */
public class UIHelp
{
    /** How many pixels around the helped element remain fully visible */
    public static final int HIGHLIGHT_PADDING = 5;

    /** Width of the gradient ring softening the highlight's edge */
    public static final int HIGHLIGHT_GRADIENT = 20;

    private static final Map<String, UIHelpEntry> entries = new LinkedHashMap<>();

    static
    {
        /* Dashboard panels */
        register("dashboard.morphing", UIKeys.MORPHING_TITLE, "");
        register("dashboard.film", UIKeys.FILM_TITLE, "");
        register("dashboard.model_blocks", UIKeys.MODEL_BLOCKS_TITLE, "");
        register("dashboard.particles", UIKeys.PANELS_PARTICLES, "");
        register("dashboard.textures", UIKeys.TEXTURES_TOOLTIP, "");
        register("dashboard.audio", UIKeys.AUDIO_TITLE, "");

        /* Item (model block) editor menu sections */
        register("item_editor.default", UIKeys.MODEL_BLOCKS_TRANSFORM_DEFAULT, "");
        register("item_editor.third_person", UIKeys.MODEL_BLOCKS_TRANSFORM_THIRD_PERSON, "");
        register("item_editor.first_person", UIKeys.MODEL_BLOCKS_TRANSFORM_FIRST_PERSON, "");
        register("item_editor.inventory", UIKeys.MODEL_BLOCKS_TRANSFORM_INVENTORY, "");
        register("item_editor.gun", UIKeys.GUN_ITEM_TITLE, "");
        register("item_editor.projectile", UIKeys.GUN_PROJECTILE_TITLE, "");
        register("item_editor.impact", UIKeys.GUN_IMPACT_TITLE, "");
        register("item_editor.zoom", UIKeys.GUN_ZOOM_TITLE, "");
        register("item_editor.commands", UIKeys.GUN_COMMANDS_TITLE, "");
    }

    /**
     * Register a help entry. The description is looked up automatically from the
     * lang key {@code bbs.ui.help.<key>}.
     */
    public static UIHelpEntry register(String key, IKey title, String url)
    {
        UIHelpEntry entry = new UIHelpEntry(key, title, L10n.lang("bbs.ui.help." + key), url);

        entries.put(key, entry);

        return entry;
    }

    public static UIHelpEntry get(String key)
    {
        return entries.get(key);
    }

    /**
     * Create a help button that can be placed anywhere within a menu. Upon click,
     * it offers help entries for elements currently present on that menu's screen.
     */
    public static UIIcon createButton(Direction tooltipDirection)
    {
        UIIcon button = new UIIcon(Icons.HELP, (b) -> openContextMenu(b.getContext()));

        button.tooltip(UIKeys.HELP_TOOLTIP, tooltipDirection);

        return button;
    }

    public static void openContextMenu(UIContext context)
    {
        List<UIHelpTarget> targets = new ArrayList<>();

        collect(context.menu.getRoot(), targets);

        if (targets.isEmpty())
        {
            context.notifyInfo(UIKeys.HELP_EMPTY);

            return;
        }

        context.replaceContextMenu(new UIHelpContextMenu(targets));
    }

    /**
     * Recursively collect visible elements with registered help keys. Elements
     * implementing {@link IUIHelpBlocker} contribute their own key, but their
     * children aren't traversed.
     */
    private static void collect(UIElement element, List<UIHelpTarget> targets)
    {
        if (!element.isVisible())
        {
            return;
        }

        String key = element.getHelpKey();

        if (key != null)
        {
            UIHelpEntry entry = entries.get(key);

            if (entry != null)
            {
                targets.add(new UIHelpTarget(element, entry));
            }
        }

        if (element instanceof IUIHelpBlocker)
        {
            return;
        }

        for (IUIElement child : element.getChildren())
        {
            if (child instanceof UIElement)
            {
                collect((UIElement) child, targets);
            }
        }
    }

    /**
     * Dim the whole screen with {@link Colors#A50} around the given element's
     * area, so only the element itself (plus {@link #HIGHLIGHT_PADDING} pixels
     * around it) remains fully visible. The dim doesn't cut off sharply: it
     * fades in over a {@link #HIGHLIGHT_GRADIENT} pixels wide gradient ring.
     */
    public static void renderHighlight(UIContext context, UIElement element)
    {
        if (element == null || !element.canBeSeen())
        {
            return;
        }

        Area viewport = context.menu.viewport;
        Area area = element.area;

        /* Inner rectangle is the fully visible hole around the element, outer
         * rectangle is where the gradient ring reaches the full dim color */
        int ix1 = MathUtils.clamp(area.x - HIGHLIGHT_PADDING, viewport.x, viewport.ex());
        int iy1 = MathUtils.clamp(area.y - HIGHLIGHT_PADDING, viewport.y, viewport.ey());
        int ix2 = MathUtils.clamp(area.ex() + HIGHLIGHT_PADDING, viewport.x, viewport.ex());
        int iy2 = MathUtils.clamp(area.ey() + HIGHLIGHT_PADDING, viewport.y, viewport.ey());

        int ox1 = MathUtils.clamp(ix1 - HIGHLIGHT_GRADIENT, viewport.x, viewport.ex());
        int oy1 = MathUtils.clamp(iy1 - HIGHLIGHT_GRADIENT, viewport.y, viewport.ey());
        int ox2 = MathUtils.clamp(ix2 + HIGHLIGHT_GRADIENT, viewport.x, viewport.ex());
        int oy2 = MathUtils.clamp(iy2 + HIGHLIGHT_GRADIENT, viewport.y, viewport.ey());

        Batcher2D batcher = context.batcher;

        /* Solid dim around the outer rectangle */
        batcher.box(viewport.x, viewport.y, viewport.ex(), oy1, Colors.A50);
        batcher.box(viewport.x, oy1, ox1, oy2, Colors.A50);
        batcher.box(ox2, oy1, viewport.ex(), oy2, Colors.A50);
        batcher.box(viewport.x, oy2, viewport.ex(), viewport.ey(), Colors.A50);

        /* Gradient ring sides fading toward the hole */
        batcher.gradientVBox(ix1, oy1, ix2, iy1, Colors.A50, 0);
        batcher.gradientVBox(ix1, iy2, ix2, oy2, 0, Colors.A50);
        batcher.gradientHBox(ox1, iy1, ix1, iy2, Colors.A50, 0);
        batcher.gradientHBox(ix2, iy1, ox2, iy2, 0, Colors.A50);
        
        /* Gradient ring corners (transparent at the corner touching the hole). The
         * quad's triangle split must pass through the transparent corner, otherwise
         * one of the triangles is fully solid and the corner looks angular */
        batcher.box(ox1, oy1, ix1 - ox1, iy1 - oy1, Colors.A50, Colors.A50, Colors.A50, 0);
        batcher.boxFlipped(ix2, oy1, ox2 - ix2, iy1 - oy1, Colors.A50, Colors.A50, 0, Colors.A50);
        batcher.boxFlipped(ox1, iy2, ix1 - ox1, oy2 - iy2, Colors.A50, 0, Colors.A50, Colors.A50);
        batcher.box(ix2, iy2, ox2 - ix2, oy2 - iy2, 0, Colors.A50, Colors.A50, Colors.A50);
    }
}
