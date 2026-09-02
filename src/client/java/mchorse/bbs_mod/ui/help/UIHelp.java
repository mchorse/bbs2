package mchorse.bbs_mod.ui.help;

import mchorse.bbs_mod.BBSColors;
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

public class UIHelp
{
    public static final int HIGHLIGHT_PADDING = 0;
    public static final int HIGHLIGHT_GRADIENT = 0;

    private static final Map<String, UIHelpEntry> entries = new LinkedHashMap<>();

    static
    {
        /* Dashboard panels */
        register("dashboard.audio", Icons.SOUND, UIKeys.AUDIO_TITLE, "https://www.youtube.com/watch?v=69MLxvALupg&t=519s");
        register("dashboard.film", Icons.FILM, UIKeys.FILM_TITLE, "https://www.youtube.com/watch?v=69MLxvALupg&t=375s");
        register("dashboard.model_blocks", Icons.BLOCK, UIKeys.MODEL_BLOCKS_TITLE, "https://www.youtube.com/watch?v=69MLxvALupg&t=5207s");
        register("dashboard.model_editor", Icons.POSE, UIKeys.MODEL_EDITOR_TITLE, "");
        register("dashboard.morphing", Icons.MORPH, UIKeys.MORPHING_TITLE, "");
        register("dashboard.particles", Icons.PARTICLE, UIKeys.PANELS_PARTICLES, "");
        register("dashboard.textures", Icons.MATERIAL, UIKeys.TEXTURES_TOOLTIP, "");

        /* Film editor panels */
        register("film.preview", Icons.LANDSCAPE, UIKeys.HELP_FILM_PREVIEW_TITLE, "https://www.youtube.com/watch?v=69MLxvALupg&t=375s");
        register("film.preview.camera_modes", Icons.ORBIT, UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE, "");
        register("film.preview.control", Icons.POSE, UIKeys.FILM_CONTROLLER_KEYS_TOGGLE_CONTROL, "");
        register("film.preview.onion_skin", Icons.ONION_SKIN, UIKeys.FILM_CONTROLLER_ONION_SKIN_TITLE, "");
        register("film.preview.record_replay", Icons.SPHERE, UIKeys.FILM_REPLAY_RECORD, "https://www.youtube.com/watch?v=69MLxvALupg&t=837s");
        register("film.preview.record_video", Icons.VIDEO_CAMERA, UIKeys.CAMERA_TOOLTIPS_RECORD, "https://www.youtube.com/watch?v=69MLxvALupg&t=1259s");
        register("film.properties", Icons.GEAR, UIKeys.HELP_FILM_PROPERTIES_TITLE, "");
        register("film.replay_properties", Icons.PROPERTIES, UIKeys.HELP_FILM_REPLAY_PROPERTIES_TITLE, "");
        register("film.replays_list", Icons.LIST, UIKeys.FILM_REPLAY_TITLE, "");
        register("film.timeline.actions", Icons.CONVERT, UIKeys.HELP_FILM_TIMELINE_ACTIONS_TITLE, "");
        register("film.timeline.camera", Icons.FRUSTUM, UIKeys.HELP_FILM_TIMELINE_CAMERA_TITLE, "https://www.youtube.com/watch?v=69MLxvALupg&t=992s");
        register("film.timeline.keyframes", Icons.GRAPH, UIKeys.HELP_FILM_TIMELINE_KEYFRAMES_TITLE, "https://www.youtube.com/watch?v=69MLxvALupg&t=1578s");

        /* Welcome overlay */
        register("welcome.help", Icons.HELP, UIKeys.WELCOME_HELP_TITLE, "https://www.youtube.com/watch?v=69MLxvALupg&t=109s");

        /* Item (model block) editor menu sections */
        register("item_editor.commands", Icons.CONSOLE, UIKeys.GUN_COMMANDS_TITLE, "https://www.youtube.com/watch?v=X7bTb7QI-V8&t=13333s");
        register("item_editor.default", Icons.OUTLINE_SPHERE, UIKeys.MODEL_BLOCKS_TRANSFORM_DEFAULT, "https://youtu.be/69MLxvALupg?t=5346");
        register("item_editor.first_person", Icons.LIMB, UIKeys.MODEL_BLOCKS_TRANSFORM_FIRST_PERSON, "https://youtu.be/69MLxvALupg?t=5371");
        register("item_editor.gun", Icons.GEAR, UIKeys.GUN_ITEM_TITLE, "https://www.youtube.com/watch?v=X7bTb7QI-V8&t=12557s");
        register("item_editor.impact", Icons.DOWNLOAD, UIKeys.GUN_IMPACT_TITLE, "https://www.youtube.com/watch?v=X7bTb7QI-V8&t=13008s");
        register("item_editor.inventory", Icons.SPHERE, UIKeys.MODEL_BLOCKS_TRANSFORM_INVENTORY, "https://youtu.be/69MLxvALupg?t=5388");
        register("item_editor.projectile", Icons.BULLET, UIKeys.GUN_PROJECTILE_TITLE, "https://www.youtube.com/watch?v=X7bTb7QI-V8&t=12712s");
        register("item_editor.third_person", Icons.POSE, UIKeys.MODEL_BLOCKS_TRANSFORM_THIRD_PERSON, "https://youtu.be/69MLxvALupg?t=5356");
        register("item_editor.zoom", Icons.SEARCH, UIKeys.GUN_ZOOM_TITLE, "https://www.youtube.com/watch?v=X7bTb7QI-V8&t=13170s");

        /* Form editor panels (icons opening them, see UIForm subclasses) */
        register("form_editor.actions", Icons.MORE, UIKeys.FORMS_EDITORS_ACTIONS_TITLE, "https://youtu.be/69MLxvALupg?t=5592");
        register("form_editor.billboard", Icons.MATERIAL, UIKeys.FORMS_EDITORS_BILLBOARD_TITLE, "https://www.youtube.com/watch?v=69MLxvALupg&t=5667s");
        register("form_editor.block", Icons.BLOCK, UIKeys.FORMS_EDITORS_BLOCK_TITLE, "https://www.youtube.com/watch?v=69MLxvALupg&t=6051s");
        register("form_editor.extruded", Icons.MATERIAL, UIKeys.FORMS_EDITORS_EXTRUDED_TITLE, "https://www.youtube.com/watch?v=69MLxvALupg&t=5854s");
        register("form_editor.general", Icons.GEAR, UIKeys.FORMS_EDITORS_GENERAL, "");
        register("form_editor.item", Icons.LINE, UIKeys.FORMS_EDITORS_ITEM_TITLE, "https://youtu.be/69MLxvALupg?t=6117");
        register("form_editor.label", Icons.FONT, UIKeys.FORMS_EDITORS_LABEL_TITLE, "https://www.youtube.com/watch?v=69MLxvALupg&t=5746s");
        register("form_editor.mob", Icons.MORPH, UIKeys.FORMS_EDITORS_MOB_TITLE, "https://www.youtube.com/watch?v=69MLxvALupg&t=6274s");
        register("form_editor.model_constraints", Icons.LOCKED, UIKeys.FORMS_EDITORS_MODEL_CONSTRAINTS_TITLE, "");
        register("form_editor.model_ik", Icons.LIMB, UIKeys.FORMS_EDITORS_MODEL_IK, "https://www.youtube.com/watch?v=69MLxvALupg&t=4729s");
        register("form_editor.model_physics", Icons.DROP, UIKeys.FORMS_EDITORS_MODEL_PHYSICS_TITLE, "https://www.youtube.com/watch?v=69MLxvALupg&t=3269s");
        register("form_editor.model_pose", Icons.POSE, UIKeys.FORMS_EDITORS_MODEL_POSE, "https://www.youtube.com/watch?v=69MLxvALupg&t=5573s");
        register("form_editor.particle", Icons.LINE, UIKeys.FORMS_EDITORS_PARTICLE_TITLE, "");
        register("form_editor.structure", Icons.STRUCTURE, UIKeys.FORMS_EDITORS_STRUCTURE_TITLE, "https://www.youtube.com/watch?v=69MLxvALupg&t=5945s");
        register("form_editor.trail", Icons.PLAY, UIKeys.FORMS_EDITORS_TRAIL_TITLE, "https://www.youtube.com/watch?v=69MLxvALupg&t=6201s");
        register("form_editor.vanilla_particle", Icons.PARTICLE, UIKeys.FORMS_EDITORS_VANILLA_PARTICLE_TITLE, "https://www.youtube.com/watch?v=69MLxvALupg&t=6129s");
    }

    public static void renderHighlight(UIContext context, UIElement element)
    {
        if (element == null || !element.canBeSeen())
        {
            return;
        }

        Area viewport = context.menu.viewport;
        Area area = element.area;

        int ix1 = MathUtils.clamp(area.x - HIGHLIGHT_PADDING, viewport.x, viewport.ex());
        int iy1 = MathUtils.clamp(area.y - HIGHLIGHT_PADDING, viewport.y, viewport.ey());
        int ix2 = MathUtils.clamp(area.ex() + HIGHLIGHT_PADDING, viewport.x, viewport.ex());
        int iy2 = MathUtils.clamp(area.ey() + HIGHLIGHT_PADDING, viewport.y, viewport.ey());

        int ox1 = MathUtils.clamp(ix1 - HIGHLIGHT_GRADIENT, viewport.x, viewport.ex());
        int oy1 = MathUtils.clamp(iy1 - HIGHLIGHT_GRADIENT, viewport.y, viewport.ey());
        int ox2 = MathUtils.clamp(ix2 + HIGHLIGHT_GRADIENT, viewport.x, viewport.ex());
        int oy2 = MathUtils.clamp(iy2 + HIGHLIGHT_GRADIENT, viewport.y, viewport.ey());

        Batcher2D batcher = context.batcher;

        batcher.box(viewport.x, viewport.y, viewport.ex(), oy1, Colors.A50);
        batcher.box(viewport.x, oy1, ox1, oy2, Colors.A50);
        batcher.box(ox2, oy1, viewport.ex(), oy2, Colors.A50);
        batcher.box(viewport.x, oy2, viewport.ex(), viewport.ey(), Colors.A50);

        batcher.gradientVBox(ix1, oy1, ix2, iy1, Colors.A50, 0);
        batcher.gradientVBox(ix1, iy2, ix2, oy2, 0, Colors.A50);
        batcher.gradientHBox(ox1, iy1, ix1, iy2, Colors.A50, 0);
        batcher.gradientHBox(ix2, iy1, ox2, iy2, 0, Colors.A50);

        batcher.box(ox1, oy1, ix1 - ox1, iy1 - oy1, Colors.A50, Colors.A50, Colors.A50, 0);
        batcher.boxFlipped(ix2, oy1, ox2 - ix2, iy1 - oy1, Colors.A50, Colors.A50, 0, Colors.A50);
        batcher.boxFlipped(ox1, iy2, ix1 - ox1, oy2 - iy2, Colors.A50, 0, Colors.A50, Colors.A50);
        batcher.box(ix2, iy2, ox2 - ix2, oy2 - iy2, 0, Colors.A50, Colors.A50, Colors.A50);
        batcher.box(ix1, iy1, ix2, iy2, BBSColors.primaryColor(Colors.A25));
    }

    public static UIHelpEntry register(String key, IKey title, String url)
    {
        return register(key, Icons.HELP, title, url);
    }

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

    public static UIIcon createButton(Direction tooltipDirection)
    {
        UIHelpOverlayArea area = new UIHelpOverlayArea();
        UIIcon button = new UIIcon(Icons.HELP, (b) -> showHelpArea(b.getContext(), area));

        button.highlight(() -> area.canBeSeen() ? Direction.BOTTOM : null);
        button.tooltip(UIKeys.HELP_TOOLTIP, tooltipDirection);

        return button;
    }

    public static void showHelpArea(UIContext context, UIHelpOverlayArea area)
    {
        Scan collect = collect(context.menu.getRoot(), 0);

        if (collect.getTargets().isEmpty())
        {
            context.notifyInfo(UIKeys.HELP_EMPTY);

            return;
        }

        context.menu.overlay.add(area);
        area.setScan(collect);
        area.full(context.menu.overlay);
        area.resize();
    }

    private static Scan collect(UIElement element, int depth)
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

            Scan scan = collect((UIElement) child, depth + 1);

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
                targets.add(new UIHelpTarget(element, entry, depth));
            }
        }

        return new Scan(targets, element instanceof IUIHelpBlocker && !targets.isEmpty());
    }

    public static class Scan
    {
        private final List<UIHelpTarget> targets;
        private final boolean claimed;

        public Scan(List<UIHelpTarget> targets, boolean claimed)
        {
            this.targets = targets;
            this.claimed = claimed;
        }

        public List<UIHelpTarget> getTargets()
        {
            return this.targets;
        }
    }
}
