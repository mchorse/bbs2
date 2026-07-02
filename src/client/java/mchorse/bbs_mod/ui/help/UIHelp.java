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
import mchorse.bbs_mod.ui.utils.icons.Icon;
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
    public static final int HIGHLIGHT_PADDING = 2;

    /** Width of the gradient ring softening the highlight's edge */
    public static final int HIGHLIGHT_GRADIENT = 5;

    private static final Map<String, UIHelpEntry> entries = new LinkedHashMap<>();

    static
    {
        /* Dashboard panels */
        register("dashboard.morphing", Icons.MORPH, UIKeys.MORPHING_TITLE, "");
        register("dashboard.film", Icons.FILM, UIKeys.FILM_TITLE, "");
        register("dashboard.model_blocks", Icons.BLOCK, UIKeys.MODEL_BLOCKS_TITLE, "");
        register("dashboard.particles", Icons.PARTICLE, UIKeys.PANELS_PARTICLES, "");
        register("dashboard.textures", Icons.MATERIAL, UIKeys.TEXTURES_TOOLTIP, "");
        register("dashboard.audio", Icons.SOUND, UIKeys.AUDIO_TITLE, "");

        /* Film editor panels */
        register("film.replays_list", Icons.LIST, UIKeys.FILM_REPLAY_TITLE, "");
        register("film.replay_properties", Icons.PROPERTIES, L10n.lang("bbs.ui.help.film.replay_properties.title"), "");
        register("film.timeline.camera", Icons.FRUSTUM, L10n.lang("bbs.ui.help.film.timeline.camera.title"), "");
        register("film.timeline.keyframes", Icons.GRAPH, L10n.lang("bbs.ui.help.film.timeline.keyframes.title"), "");
        register("film.timeline.actions", Icons.CONVERT, L10n.lang("bbs.ui.help.film.timeline.actions.title"), "");
        register("film.preview", Icons.VIDEO_CAMERA, L10n.lang("bbs.ui.help.film.preview.title"), "");
        register("film.preview.onion_skin", Icons.ONION_SKIN, UIKeys.FILM_CONTROLLER_ONION_SKIN_TITLE, "");
        register("film.preview.control", Icons.POSE, UIKeys.FILM_CONTROLLER_KEYS_TOGGLE_CONTROL, "");
        register("film.preview.camera_modes", Icons.ORBIT, UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE, "");
        register("film.preview.record_replay", Icons.SPHERE, UIKeys.FILM_REPLAY_RECORD, "");
        register("film.preview.record_video", Icons.VIDEO_CAMERA, UIKeys.CAMERA_TOOLTIPS_RECORD, "");
        register("film.properties", Icons.GEAR, L10n.lang("bbs.ui.help.film.properties.title"), "");

        /* Item (model block) editor menu sections */
        register("item_editor.default", Icons.OUTLINE_SPHERE, UIKeys.MODEL_BLOCKS_TRANSFORM_DEFAULT, "");
        register("item_editor.third_person", Icons.POSE, UIKeys.MODEL_BLOCKS_TRANSFORM_THIRD_PERSON, "");
        register("item_editor.first_person", Icons.LIMB, UIKeys.MODEL_BLOCKS_TRANSFORM_FIRST_PERSON, "");
        register("item_editor.inventory", Icons.SPHERE, UIKeys.MODEL_BLOCKS_TRANSFORM_INVENTORY, "");
        register("item_editor.gun", Icons.GEAR, UIKeys.GUN_ITEM_TITLE, "");
        register("item_editor.projectile", Icons.BULLET, UIKeys.GUN_PROJECTILE_TITLE, "");
        register("item_editor.impact", Icons.DOWNLOAD, UIKeys.GUN_IMPACT_TITLE, "");
        register("item_editor.zoom", Icons.SEARCH, UIKeys.GUN_ZOOM_TITLE, "");
        register("item_editor.commands", Icons.CONSOLE, UIKeys.GUN_COMMANDS_TITLE, "");

        /* Form editor panels (icons opening them, see UIForm subclasses) */
        register("form_editor.general", Icons.GEAR, UIKeys.FORMS_EDITORS_GENERAL, "");
        register("form_editor.model_pose", Icons.POSE, UIKeys.FORMS_EDITORS_MODEL_POSE, "");
        register("form_editor.model_ik", Icons.LIMB, UIKeys.FORMS_EDITORS_MODEL_IK, "");
        register("form_editor.model_physics", Icons.DROP, UIKeys.FORMS_EDITORS_MODEL_PHYSICS_TITLE, "");
        register("form_editor.model_constraints", Icons.LOCKED, UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_TITLE, "");
        register("form_editor.actions", Icons.MORE, UIKeys.FORMS_EDITORS_ACTIONS_TITLE, "");
        register("form_editor.billboard", Icons.MATERIAL, UIKeys.FORMS_EDITORS_BILLBOARD_TITLE, "");
        register("form_editor.block", Icons.BLOCK, UIKeys.FORMS_EDITORS_BLOCK_TITLE, "");
        register("form_editor.extruded", Icons.MATERIAL, UIKeys.FORMS_EDITORS_EXTRUDED_TITLE, "");
        register("form_editor.item", Icons.LINE, UIKeys.FORMS_EDITORS_ITEM_TITLE, "");
        register("form_editor.label", Icons.FONT, UIKeys.FORMS_EDITORS_LABEL_TITLE, "");
        register("form_editor.mob", Icons.MORPH, UIKeys.FORMS_EDITORS_MOB_TITLE, "");
        register("form_editor.trail", Icons.PLAY, UIKeys.FORMS_EDITORS_TRAIL_TITLE, "");
        register("form_editor.vanilla_particle", Icons.PARTICLE, UIKeys.FORMS_EDITORS_VANILLA_PARTICLE_TITLE, "");
        register("form_editor.framebuffer", Icons.CAMERA, UIKeys.FORMS_EDITORS_FRAMEBUFFER_TITLE, "");
    }

    /**
     * Register a help entry with the default help icon. The description is looked
     * up automatically from the lang key {@code bbs.ui.help.<key>}.
     */
    public static UIHelpEntry register(String key, IKey title, String url)
    {
        return register(key, Icons.HELP, title, url);
    }

    /**
     * Register a help entry with a custom icon (shown in the help context menu).
     * The description is looked up automatically from the lang key
     * {@code bbs.ui.help.<key>}.
     */
    public static UIHelpEntry register(String key, Icon icon, IKey title, String url)
    {
        UIHelpEntry entry = new UIHelpEntry(key, icon, title, L10n.lang("bbs.ui.help." + key), url);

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
        List<UIHelpTarget> targets = collect(context.menu.getRoot()).targets;

        if (targets.isEmpty())
        {
            context.notifyInfo(UIKeys.HELP_EMPTY);

            return;
        }

        context.replaceContextMenu(new UIHelpContextMenu(targets));
    }

    /**
     * Recursively collect visible elements with registered help keys, bottom-up (from
     * leaves toward the root). A visible {@link IUIHelpBlocker} that actually contains
     * help entries "claims" the scope: only its own subtree is returned and everything
     * outside it (its ancestors and their other branches) is discarded. This is what
     * makes the form editor's panels the only entries offered while the form palette
     * covers the screen, yet still lets the palette fall through to its parent's help
     * (e.g. the dashboard's "Morphing" entry) when it holds nothing itself &mdash; such
     * as when the form list, not the editor, is shown. The innermost claiming blocker
     * wins, so nested overlays scope correctly too.
     */
    private static Scan collect(UIElement element)
    {
        if (!element.isVisible())
        {
            return new Scan(new ArrayList<>(), false);
        }

        List<UIHelpTarget> targets = new ArrayList<>();

        for (IUIElement child : element.getChildren())
        {
            if (!(child instanceof UIElement))
            {
                continue;
            }

            Scan scan = collect((UIElement) child);

            /* A blocker below claimed the scope: it is the whole answer, drop the rest */
            if (scan.claimed)
            {
                return scan;
            }

            targets.addAll(scan.targets);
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

        return new Scan(targets, element instanceof IUIHelpBlocker && !targets.isEmpty());
    }

    /** Result of a subtree scan: the collected targets and whether a blocker claimed the scope. */
    private static class Scan
    {
        private final List<UIHelpTarget> targets;
        private final boolean claimed;

        public Scan(List<UIHelpTarget> targets, boolean claimed)
        {
            this.targets = targets;
            this.claimed = claimed;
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
