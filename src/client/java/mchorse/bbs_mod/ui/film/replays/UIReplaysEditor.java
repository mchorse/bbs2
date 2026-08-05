package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.SoundBuffer;
import mchorse.bbs_mod.audio.Waveform;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.CameraUtils;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.film.replays.ReplayLayer;
import mchorse.bbs_mod.film.replays.ReplayProperties;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValuePoseTransform;
import mchorse.bbs_mod.settings.values.core.ValuePoseTree;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.FilmEditorContext;
import mchorse.bbs_mod.ui.film.UIClipsPanel;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.clips.UIClip;
import mchorse.bbs_mod.ui.film.replays.overlays.UIAnimationToPoseOverlayPanel;
import mchorse.bbs_mod.ui.film.utils.AutoKey;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.film.utils.keyframes.UIFilmKeyframes;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.context.UIContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeGroup;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.IUIKeyframeGraph;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.UIKeyframeGraph;
import mchorse.bbs_mod.ui.framework.elements.overlay.UINumberOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.Scale;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.renderers.TimelineRulerRenderer;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.PlayerUtils;
import mchorse.bbs_mod.utils.RayTracing;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.World;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

public class UIReplaysEditor extends UIElement
{
    private static final Map<String, Integer> COLORS = new HashMap<>();
    private static final Map<String, Icon> ICONS = new HashMap<>();
    private static String lastFilm = "";
    private static int lastReplay;

    public UIReplaysListPanel replaysList;
    public UIReplayPropertiesPanel replayProperties;

    /* Keyframes */
    /**
     * The dope sheet the current mode shows — one of the two below. Everything that acts on
     * "the timeline" goes through this, including {@link UIFilmPanel}'s viewport and scroll
     * hand-off, so it stays the single handle on the active editor.
     */
    public UIKeyframeEditor keyframeEditor;

    /**
     * The two dope sheets are built once each and kept side by side, hidden and shown as the
     * mode changes, rather than one being rebuilt into the other. They hold genuinely
     * different things — the replay's tracks on the film's absolute timeline, the picked
     * camera clip's tracks on a clip-relative one — and everything the user builds up on them
     * (selection, collapsed groups, scroll, zoom) lives on the rows, so rebuilding on every
     * switch threw all of it away. Each is rebuilt only when its own inputs change.
     */
    private UIKeyframeEditor replaySheets;
    private UIKeyframeEditor clipSheets;
    /** Whether each dope sheet's inputs moved on since it was built; it is rebuilt when next shown. */
    private boolean replaySheetsDirty = true;
    private boolean clipSheetsDirty = true;

    /** Width of the vertical animation-layer sidebar on the left of the keyframe editor (replay mode only). */
    private static final int LAYER_BAR_WIDTH = 20;
    /** Height of the divider slot separating the per-layer buttons from the group collapse/expand buttons. */
    private static final int LAYER_DIVIDER_HEIGHT = 9;
    /** Vertical icon sidebar for animation layers. */
    private UIElement layerBar;
    /** Per-layer buttons, disabled unless a custom (additive) layer is active. */
    private UIIcon layerRename;
    private UIIcon layerMute;
    private UIIcon layerWeight;
    /** Collapses all dope-sheet groups; carries the top margin that opens the divider gap above it. */
    private UIIcon collapseGroups;

    /* Clips */
    private UIFilmPanel filmPanel;
    private Film film;
    private boolean settingReplay;
    private Pair<Form, String> pendingPick;

    /* Reconciliation key: what the dope sheet was last built for (see FilmEditorContext) */
    private boolean builtReplayMode;
    private Replay builtReplay;
    private Clip builtClip;
    private Form builtFormRoot;
    private int builtTracksRevision = -1;
    /**
     * Selected keyframes per channel, outliving the rows that displayed them. A dope sheet is
     * still rebuilt from scratch when its own inputs change — another replay picked, a form
     * swapped, a track added — and the selection lives on the rows, so it would go with them.
     * The channels behind the rows survive, which is what a selection can be pinned to.
     * (Switching editors no longer rebuilds anything, so it doesn't come through here.)
     */
    private final Map<KeyframeChannel, List<Keyframe>> savedSelection = new HashMap<>();
    /** Track row to scroll to after the next reconcile (set by the focus-track actions). */
    private BaseKeyframeFactoryValue<?> pendingReveal;

    /** Collapsible dope sheet sections replacing the old category tabs; sheets are grouped by what they animate. */
    public enum TimelineSection
    {
        POSE("pose", L10n.lang("bbs.ui.film.replays.section.pose"), Colors.RED),
        FORM("form", L10n.lang("bbs.ui.film.replays.section.form"), Colors.CYAN),
        POSITION_ROTATION("position_rotation", L10n.lang("bbs.ui.film.replays.section.position_rotation"), Colors.BLUE),
        STATES("states", L10n.lang("bbs.ui.film.replays.section.states"), Colors.YELLOW),
        INPUT("input", L10n.lang("bbs.ui.film.replays.section.input"), Colors.GREEN),
        EQUIPMENT("equipment", L10n.lang("bbs.ui.film.replays.section.equipment"), Colors.ORANGE),
        DISPLAY("display", L10n.lang("bbs.ui.film.replays.section.display"), Colors.WHITE & Colors.RGB),
        IK("ik", L10n.lang("bbs.ui.film.replays.section.ik"), Colors.MAGENTA),
        PHYSICS("physics", L10n.lang("bbs.ui.film.replays.section.physics"), Colors.PINK);

        public final String id;
        public final IKey label;
        public final int color;

        private TimelineSection(String id, IKey label, int color)
        {
            this.id = id;
            this.label = label;
            this.color = color;
        }
    }

    private static final Set<String> POSITION_ROTATION_PROPERTIES = new HashSet<>(Arrays.asList("x", "y", "z", "vX", "vY", "vZ", "yaw", "pitch", "headYaw", "bodyYaw"));
    private static final Set<String> INPUT_PROPERTIES = new HashSet<>(Arrays.asList("stick_lx", "stick_ly", "stick_rx", "stick_ry", "trigger_l", "trigger_r", "extra1_x", "extra1_y", "extra2_x", "extra2_y"));
    private static final Set<String> EQUIPMENT_PROPERTIES = new HashSet<>(Arrays.asList("item_main_hand", "item_off_hand", "item_head", "item_chest", "item_legs", "item_feet", "selected_slot"));
    private static final Set<String> DISPLAY_PROPERTIES = new HashSet<>(Arrays.asList("name_tag", "shadow", "shadow_size", "shadow_offset"));

    static
    {
        setupColors();
        setupIcons();
    }

    private static void setupColors()
    {
        putColors(Colors.RED, "x", "vX", "stick_lx", "stick_rx", "extra1_x", "extra2_x", "user1", "user5", "frequency", "offset_x");
        putColors(Colors.GREEN, "y", "vY", "stick_ly", "stick_ry", "trigger_l", "trigger_r", "extra1_y", "extra2_y", "user3", "count", "offset_y", "transform");
        putColors(Colors.BLUE, "z", "vZ", "user4", "offset_z");
        putColors(Colors.YELLOW, "yaw", "lighting");
        putColors(Colors.CYAN, "pitch");
        putColors(Colors.MAGENTA, "bodyYaw", "actions", "settings", "roll");
        /* Camera clip lens family: fov and the two ways of pushing the camera along its own
         * axis, which trade against it (a dolly zoom is exactly that trade) */
        putColors(Colors.ORANGE, "fov", "distance", "dolly");
        putColors(Colors.ORANGE, "item_main_hand", "item_off_hand", "item_head", "item_chest", "item_legs", "item_feet", "user2", "user6");

        COLORS.put("visible", Colors.WHITE & Colors.RGB);
        COLORS.put("name_tag", Colors.WHITE & Colors.RGB);
        COLORS.put("shadow", Colors.ORANGE);
        COLORS.put("shadow_size", Colors.YELLOW);
        COLORS.put("shadow_offset", Colors.GREEN);
        COLORS.put("pose", Colors.RED);
        COLORS.put("physics_targets", Colors.MAGENTA);
        COLORS.put("color", Colors.INACTIVE);
        COLORS.put("shape_keys", Colors.PINK);
    }

    private static void putColors(int color, String... keys)
    {
        for (String key : keys) COLORS.put(key, color);
    }

    private static void setupIcons()
    {
        ICONS.put("x", Icons.X);
        ICONS.put("y", Icons.Y);
        ICONS.put("z", Icons.Z);
        ICONS.put("pitch", Icons.VERTICAL);
        ICONS.put("yaw", Icons.HORIZONTAL);
        ICONS.put("headYaw", Icons.HORIZONTAL);
        ICONS.put("roll", Icons.ARC);
        ICONS.put("fov", Icons.FRUSTUM);
        ICONS.put("visible", Icons.VISIBLE);
        ICONS.put("texture", Icons.MATERIAL);
        ICONS.put("pose", Icons.POSE);
        ICONS.put("transform", Icons.ALL_DIRECTIONS);
        ICONS.put("color", Icons.BUCKET);
        ICONS.put("lighting", Icons.LIGHT);
        ICONS.put("actions", Icons.CONVERT);
        ICONS.put("shape_keys", Icons.HEART_ALT);
        ICONS.put("text", Icons.FONT);
        ICONS.put("name_tag", Icons.FONT);
        ICONS.put("stick_lx", Icons.LEFT_STICK);
        ICONS.put("stick_rx", Icons.RIGHT_STICK);
        ICONS.put("trigger_l", Icons.TRIGGER);
        ICONS.put("extra1_x", Icons.CURVES);
        ICONS.put("extra2_x", Icons.CURVES);
        ICONS.put("item_main_hand", Icons.LIMB);
        ICONS.put("user1", Icons.PARTICLE);
        ICONS.put("paused", Icons.TIME);
        ICONS.put("frequency", Icons.STOPWATCH);
        ICONS.put("count", Icons.BUCKET);
        ICONS.put("settings", Icons.GEAR);
        ICONS.put("physics_targets", Icons.TIME);
    }

    public static Icon getIcon(String key)
    {
        String topLevel = StringUtils.fileName(key);

        return ICONS.getOrDefault(topLevel, Icons.NONE);
    }

    public static int getColor(String key)
    {
        String topLevel = StringUtils.fileName(key);

        if (COLORS.containsKey(topLevel)) return COLORS.get(topLevel);

        return Colors.BLUE;
    }

    /**
     * A property's dope sheet key: its path under the value that owns the rows, with that owner's
     * own segment dropped. A camera clip's properties read "x" or "envelope/factor"; a replay's
     * display properties read "name_tag" or "shadow_offset/x".
     *
     * <p>The nesting is not cosmetic. Flattening the compound values left the shadow offset's axes
     * as plain leaves named "x", "y" and "z", which collide with the curated position tracks of the
     * same name — two identical rows on the dope sheet, two identical entries in the add-track
     * picker, and the wrong section, since the section rule and the color/icon maps key on
     * "shadow_offset".</p>
     */
    public static String relativeKey(BaseValue owner, BaseValue property)
    {
        DataPath path = property.getRelativePath(owner);

        if (path == null || path.strings.size() <= 1)
        {
            return property.getId();
        }

        return String.join(FormUtils.PATH_SEPARATOR, path.strings.subList(1, path.strings.size()));
    }

    /** The form a sheet belongs to, whether it backs a form property or carries its owner directly (bones, materials, IK). */
    public static Form getSheetForm(UIKeyframeSheet sheet)
    {
        if (sheet.form != null)
        {
            return sheet.form;
        }

        return sheet.property == null ? null : FormUtils.getForm(sheet.property);
    }

    /** Single home of the section rule: collectors always gather everything and this decides which section a sheet lands in. */
    public static TimelineSection sectionOf(UIKeyframeSheet sheet)
    {
        String[] segments = sheet.id.split(FormUtils.PATH_SEPARATOR);
        String last = segments[segments.length - 1];
        String parent = segments.length >= 2 ? segments[segments.length - 2] : "";

        if (last.equals("ik_controls") || parent.equals("ik_targets") || parent.equals("pole_targets"))
        {
            return TimelineSection.IK;
        }

        if (last.equals("physics_controls") || last.equals("wind_control") || parent.equals("physics_targets"))
        {
            return TimelineSection.PHYSICS;
        }

        /* Bone tracks and whole-pose tracks */
        if (parent.equals("pose") || last.equals("pose"))
        {
            return TimelineSection.POSE;
        }

        /* Form-less sheets are the replay's own entity tracks */
        if (getSheetForm(sheet) == null)
        {
            /* Ahead of the flat sets: the shadow offset's flattened axes are "shadow_offset/x",
             * whose last segment would otherwise read as the position track of the same name */
            if (DISPLAY_PROPERTIES.contains(parent))
            {
                return TimelineSection.DISPLAY;
            }

            if (POSITION_ROTATION_PROPERTIES.contains(last))
            {
                return TimelineSection.POSITION_ROTATION;
            }

            if (INPUT_PROPERTIES.contains(last))
            {
                return TimelineSection.INPUT;
            }

            if (EQUIPMENT_PROPERTIES.contains(last))
            {
                return TimelineSection.EQUIPMENT;
            }

            if (DISPLAY_PROPERTIES.contains(last))
            {
                return TimelineSection.DISPLAY;
            }

            return TimelineSection.STATES;
        }

        return TimelineSection.FORM;
    }

    public static void renderRuler(UIContext context, UIKeyframes keyframes, UIClipsPanel clipsPanel, Clips camera, int clipOffset)
    {
        Area area = keyframes.graphArea;

        int rulerBottom = TimelineRulerRenderer.getRulerBottom(area);

        if (rulerBottom <= area.y)
        {
            return;
        }

        context.batcher.clip(area.x, area.y, area.w, rulerBottom - area.y, context);

        renderRulerAudio(context, keyframes, camera, clipOffset, area, rulerBottom);
        renderRulerClipGradient(context, keyframes, clipsPanel, clipOffset, area, rulerBottom);

        context.batcher.unclip(context);
    }

    private static boolean renderRulerAudio(UIContext context, UIKeyframes keyframes, Clips camera, int clipOffset, Area area, int rulerBottom)
    {
        if (!BBSSettings.audioWaveformVisibleInKeyframes.get())
        {
            return false;
        }

        Scale scale = keyframes.getXAxis();
        boolean renderedOnce = false;
        int y = area.y + 1;
        int h = Math.max(1, rulerBottom - y - 1);

        for (Clip clip : camera.get())
        {
            if (!(clip instanceof AudioClip audioClip))
            {
                continue;
            }

            Link link = audioClip.audio.get();

            if (link == null)
            {
                continue;
            }

            SoundBuffer buffer = BBSModClient.getSounds().get(link, true);

            if (buffer == null || buffer.getWaveform() == null)
            {
                continue;
            }

            Waveform wave = buffer.getWaveform();
            int audioOffset = audioClip.offset.get();
            float offset = audioClip.tick.get() - clipOffset;
            int duration = Math.min((int) (wave.getDuration() * 20), clip.duration.get());
            int x1 = (int) scale.to(offset);
            int x2 = (int) scale.to(offset + duration);

            if (x2 <= area.x || x1 >= area.ex())
            {
                continue;
            }

            wave.render(context.batcher, Colors.WHITE, x1, y, x2 - x1, h, TimeUtils.toSeconds(audioOffset), TimeUtils.toSeconds(audioOffset + duration));

            renderedOnce = true;
        }

        return renderedOnce;
    }

    private static void renderRulerClipGradient(UIContext context, UIKeyframes keyframes, UIClipsPanel clipsPanel, int clipOffset, Area area, int rulerBottom)
    {
        Clip clip = clipsPanel.getClip();

        if (clip == null || clip instanceof AudioClip || !BBSSettings.editorClipPreview.get())
        {
            return;
        }

        Scale scale = keyframes.getXAxis();
        int x1 = (int) scale.to(clip.tick.get() - clipOffset);
        int x2 = (int) scale.to(clip.tick.get() + clip.duration.get() - clipOffset);

        if (x2 <= area.x || x1 >= area.ex())
        {
            return;
        }

        int color = clipsPanel.clips.getFactory().getData(clip).color;
        int left = Math.max(area.x, x1);
        int right = Math.min(area.ex(), x2);
        int top = area.y + 1;
        int bottom = Math.max(top + 1, rulerBottom - 1);

        context.batcher.gradientVBox(left, top, right, bottom, Colors.setA(color, 0.03F), Colors.setA(color, 0.78F));
        context.batcher.box(left, Math.max(top, bottom - 2), right, bottom, Colors.setA(color, 0.92F));
    }

    public UIReplaysEditor(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;
        this.replayProperties = new UIReplayPropertiesPanel(filmPanel);
        this.replaysList = new UIReplaysListPanel(filmPanel, (l) -> this.setReplay(l.isEmpty() ? null : l.get(0), false, OrbitReaction.SWITCH), this.replayProperties.getFormConsumer());
        this.replayProperties.attachReplayList(this.replaysList.replays);

        this.layerBar = new UIElement();
        this.layerBar.column(0).stretch();

        UIIcon more = new UIIcon(Icons.MORE, (b) -> this.getContext().replaceContextMenu(this::addLayersMenu));
        more.tooltip(UIKeys.FILM_LAYERS_MANAGE, Direction.RIGHT);
        this.layerRename = new UIIcon(Icons.EDIT, (b) -> this.renameActiveLayer());
        this.layerRename.tooltip(UIKeys.FILM_LAYERS_RENAME, Direction.RIGHT);
        this.layerMute = new UIIcon(this::muteIcon, (b) -> this.toggleActiveLayerMute());
        this.layerMute.tooltip(UIKeys.FILM_LAYERS_MUTE, Direction.RIGHT);
        this.layerWeight = new UIIcon(Icons.MOVE_TO, (b) -> this.editActiveLayerWeight());
        this.layerWeight.tooltip(UIKeys.FILM_LAYERS_WEIGHT, Direction.RIGHT);

        this.collapseGroups = new UIIcon(Icons.COLLAPSE, (b) -> this.setGroupsCollapsed(true));
        this.collapseGroups.tooltip(UIKeys.FILM_LAYERS_COLLAPSE_GROUPS, Direction.RIGHT);
        /* The top margin opens the gap that the divider (drawn in render) sits in, setting these
         * group buttons apart from the per-layer buttons above */
        this.collapseGroups.marginTop(LAYER_DIVIDER_HEIGHT);
        UIIcon expandGroups = new UIIcon(Icons.EXPAND, (b) -> this.setGroupsCollapsed(false));
        expandGroups.tooltip(UIKeys.FILM_LAYERS_EXPAND_GROUPS, Direction.RIGHT);

        this.layerBar.add(more, this.layerRename, this.layerMute, this.layerWeight, this.collapseGroups, expandGroups);
        this.add(this.layerBar);

        this.registerLayerKeys();
        this.registerAddKeyframeKey();

        this.markContainer();
    }

    public void setFilm(Film film)
    {
        this.film = film;
        this.filmPanel.getController().orbit.reset();

        /* Another film's channels are gone for good — don't keep their selections around */
        this.savedSelection.clear();

        if (film != null)
        {
            List<Replay> replays = film.replays.getList();
            int index = film.getId().equals(lastFilm) ? lastReplay : 0;

            if (!CollectionUtils.inRange(replays, index))
            {
                index = 0;
            }

            this.replaysList.replays.refreshReplayList();
            this.setReplay(replays.isEmpty() ? null : replays.get(index), true, OrbitReaction.SWITCH);
        }
    }

    public Replay getReplay()
    {
        return this.filmPanel.getEditorState().getReplay();
    }

    public void setReplay(Replay replay)
    {
        this.setReplay(replay, true, OrbitReaction.SWITCH);
    }

    public void setReplay(Replay replay, boolean select, OrbitReaction orbit)
    {
        /* Guard against re-entry: scrollToReplay() below picks the replay in the list,
         * which fires the list's selection callback and calls setReplay() again. The
         * outermost call owns the orbit reaction, so the nested call is redundant and
         * must not override it (otherwise undo would teleport via the SWITCH callback). */
        if (this.settingReplay)
        {
            return;
        }

        this.settingReplay = true;

        try
        {
            /* Everything downstream (replay properties, form editor, action timeline,
             * dope sheet, parameters tabs) reconciles against the state on its own */
            this.filmPanel.getEditorState().setReplay(replay);

            if (orbit == OrbitReaction.RESET)
            {
                this.filmPanel.getController().orbit.reset();
            }
            else if (orbit == OrbitReaction.SWITCH && replay != null && BBSSettings.editorOrbitTeleportOnSwitch.get())
            {
                this.filmPanel.getController().orbit.teleportPivotToReplay();
            }

            if (select && replay != null)
            {
                this.replaysList.replays.scrollToReplay(replay);
            }
        }
        finally
        {
            this.settingReplay = false;
        }
    }

    /**
     * Move the replay to a world-space position (the film's relative
     * coordinates get subtracted before storing): auto-keys at the cursor when
     * the position is animated, sets the static position otherwise.
     */
    public void moveReplay(double x, double y, double z)
    {
        if (this.getReplay() != null)
        {
            Point relative = Film.getRelativeCoordinates(this.getReplay());

            UIFieldBinding.set(this.filmPanel, this.getReplay().props.x, x - relative.x);
            UIFieldBinding.set(this.filmPanel, this.getReplay().props.y, y - relative.y);
            UIFieldBinding.set(this.filmPanel, this.getReplay().props.z, z - relative.z);
        }
    }

    /**
     * Bring the dope sheet to a replay property's keyframe track (used by the
     * property panels' "edit track keyframes" action): switches to replay mode
     * and reveals the track's row after the next reconcile (no curve editor opens).
     */
    public void focusTrack(BaseKeyframeFactoryValue<?> property)
    {
        this.filmPanel.showPanel(this);
        this.filmPanel.activateDopesheetPanel();
        this.pendingReveal = property;
    }

    /**
     * Bring the dope sheet to a clip property's keyframe track: in camera mode the
     * dope sheet lists the picked camera clip's tracks, so the row gets revealed
     * after the next reconcile.
     */
    public void focusClipTrack(BaseKeyframeFactoryValue<?> property)
    {
        this.filmPanel.activateDopesheetPanel();
        this.pendingReveal = property;
    }

    /**
     * Center the dope sheet's time axis on the playhead, converting to clip-relative
     * time when the sheet holds the picked camera clip's tracks.
     */
    public void shiftDopesheetIntoMiddle(int cursor)
    {
        if (this.keyframeEditor == null)
        {
            return;
        }

        if (!this.filmPanel.isReplayMode())
        {
            Clip clip = this.filmPanel.cameraEditor.getClip();

            if (clip == null)
            {
                return;
            }

            cursor -= clip.tick.get();
        }

        this.keyframeEditor.view.getXAxis().shiftIntoMiddle(cursor);
    }

    /**
     * Put the keyframe at the playhead on the given row under the user's hands, for the add-track
     * picker: the row is revealed, the keyframe there is selected and picked, and the properties
     * panel opens the tab that edits it — exactly as if the keyframe had been clicked.
     *
     * <p>The rows are reconciled first, because the picker may have attached the track a moment
     * ago and its row does not exist until then. The keyframe already sitting at the playhead is
     * reused rather than written over; a missing one is created through the dope sheet, which
     * seeds it from the surrounding animation (else the property's value, else the row's seed).</p>
     */
    public void insertAndFocusKeyframe(String sheetId, float tick)
    {
        this.reconcile();

        if (this.keyframeEditor == null)
        {
            return;
        }

        IUIKeyframeGraph graph = this.keyframeEditor.view.getGraph();
        UIKeyframeSheet sheet = graph.getSheet(sheetId);

        if (sheet == null)
        {
            return;
        }

        Keyframe keyframe = AutoKey.findKeyframe(sheet.channel, tick);

        if (keyframe == null)
        {
            /* addKeyframe clears the selection and picks what it created on its own */
            keyframe = graph.addKeyframe(sheet, tick, null);
        }
        else
        {
            graph.clearSelection();
            sheet.selection.add(keyframe);
            graph.pickKeyframe(keyframe);
        }

        this.keyframeEditor.view.getDopeSheet().reveal(sheet);

        /* Picking alone doesn't reach the click callback, and that is what points the properties
         * panel at the track's tab. Replay rows only: the clip dope sheet carries no such callback
         * because a clip track is edited in the Clip tab, and routing one through the properties
         * panel would send the editor back to replay mode. */
        if (this.filmPanel.isReplayMode())
        {
            this.focusPickedKeyframe(keyframe);
        }
    }

    /** Scroll the dope sheet to the property's row. */
    private void revealTrack(BaseKeyframeFactoryValue<?> property)
    {
        if (this.keyframeEditor == null || property == null)
        {
            return;
        }

        KeyframeChannel<?> channel = this.channelOf(property);

        if (channel == null)
        {
            return;
        }

        for (UIKeyframeSheet sheet : this.keyframeEditor.view.getGraph().getSheets())
        {
            if (sheet.channel == channel)
            {
                this.keyframeEditor.view.getDopeSheet().reveal(sheet);

                break;
            }
        }
    }

    /** The active cluster the dope sheet lists and edits: the active additive layer, or the base animation. */
    private ReplayKeyframes activeAnimation()
    {
        return this.filmPanel.getEditorState().getActiveAnimation();
    }

    /**
     * The layer sidebar's "more" menu: add a layer, switch to the base cluster or
     * any additive layer, and remove the current one. Weight/mute/rename live on
     * their own sidebar buttons.
     */
    private void addLayersMenu(ContextMenuManager menu)
    {
        Replay replay = this.getReplay();

        if (replay == null)
        {
            return;
        }

        FilmEditorContext state = this.filmPanel.getEditorState();
        List<ReplayLayer> layers = replay.layers.getList();
        int active = state.getActiveLayer();

        menu.action(Icons.ADD, UIKeys.FILM_LAYERS_ADD, () ->
        {
            ReplayLayer layer = replay.layers.addLayer();

            state.setActiveLayer(replay.layers.getList().indexOf(layer));
        });

        menu.action(active < 0 ? Icons.CHECKMARK : Icons.POSE, UIKeys.FILM_LAYERS_BASE, () -> state.setActiveLayer(-1));

        for (int i = 0; i < layers.size(); i++)
        {
            int index = i;

            menu.action(active == i ? Icons.CHECKMARK : Icons.MORE, IKey.constant(layerName(layers.get(i), i)), () -> state.setActiveLayer(index));
        }

        if (active >= 0 && active < layers.size())
        {
            ReplayLayer layer = layers.get(active);

            menu.action(Icons.REMOVE, UIKeys.FILM_LAYERS_REMOVE, Colors.NEGATIVE, () ->
            {
                replay.layers.remove(layer);
                state.setActiveLayer(-1);
            });
        }
    }

    /** The active additive layer, or null when the base cluster is selected. */
    private ReplayLayer activeLayer()
    {
        Replay replay = this.getReplay();
        int active = this.filmPanel.getEditorState().getActiveLayer();

        if (replay != null && active >= 0 && active < replay.layers.getList().size())
        {
            return replay.layers.getList().get(active);
        }

        return null;
    }

    /** The mute button's icon: reflects whether the active layer is muted. */
    private Icon muteIcon()
    {
        ReplayLayer layer = this.activeLayer();

        return layer != null && layer.isMuted() ? Icons.INVISIBLE : Icons.VISIBLE;
    }

    private void renameActiveLayer()
    {
        ReplayLayer layer = this.activeLayer();

        if (layer == null)
        {
            return;
        }

        UIPromptOverlayPanel panel = new UIPromptOverlayPanel(UIKeys.FILM_LAYERS_RENAME_TITLE, UIKeys.FILM_LAYERS_RENAME_DESCRIPTION, (name) ->
        {
            layer.name.set(name);
            this.filmPanel.getEditorState().markTracksChanged();
        });

        panel.text.setText(layer.name.get());
        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private void toggleActiveLayerMute()
    {
        ReplayLayer layer = this.activeLayer();

        if (layer != null)
        {
            layer.mute.set(!layer.isMuted());
        }
    }

    private void editActiveLayerWeight()
    {
        ReplayLayer layer = this.activeLayer();

        if (layer == null)
        {
            return;
        }

        UINumberOverlayPanel panel = new UINumberOverlayPanel(UIKeys.FILM_LAYERS_WEIGHT_TITLE, UIKeys.FILM_LAYERS_WEIGHT_DESCRIPTION, (n) -> layer.weight.set(n.floatValue()));

        panel.value.limit(0, 1, false);
        panel.value.setValue((double) layer.getWeight());
        UIOverlay.addOverlay(this.getContext(), panel);
    }

    /** Keep the per-layer sidebar buttons disabled unless a custom layer is active. */
    private void refreshLayerBar()
    {
        boolean custom = this.activeLayer() != null;

        this.layerRename.setEnabled(custom);
        this.layerMute.setEnabled(custom);
        this.layerWeight.setEnabled(custom);
    }

    /** Collapse or expand every keyframe group in the dope sheet at once (each group persists its state). */
    private void setGroupsCollapsed(boolean collapsed)
    {
        if (this.keyframeEditor != null)
        {
            this.keyframeEditor.view.getDopeSheet().setAllCollapsed(collapsed);
        }
    }

    /** A layer's display name: its own name, or a default "Layer N". */
    private static String layerName(ReplayLayer layer, int index)
    {
        String name = layer.name.get();

        return name == null || name.isEmpty() ? "Layer " + (index + 1) : name;
    }

    /**
     * Register the Shift + number shortcuts that switch the active animation layer while the mouse
     * is over the replays editor (and the layer bar is up): Shift + 1 selects the base cluster,
     * Shift + 2-5 the first four additive layers. Shifted because the controller owns the plain
     * number row (camera modes, and mouse modes while puppeteering); {@code .inside()} scopes the
     * switching to the dope sheet, {@code KeybindManager} already skips typing into a focused
     * field, and a live gizmo operation gates them off so digits typed with Shift fine-drag held
     * feed its numeric input instead.
     */
    private void registerLayerKeys()
    {
        Supplier<Boolean> active = () -> this.layerBar.isVisible() && !Gizmo.INSTANCE.isEditing();
        IKey category = UIKeys.FILM_LAYERS_KEYS_CATEGORY;

        this.keys().register(Keys.FILM_LAYER_BASE, () -> this.switchToLayer(-1)).inside().active(active).category(category);
        this.keys().register(Keys.FILM_LAYER_1, () -> this.switchToLayer(0)).inside().active(active).category(category);
        this.keys().register(Keys.FILM_LAYER_2, () -> this.switchToLayer(1)).inside().active(active).category(category);
        this.keys().register(Keys.FILM_LAYER_3, () -> this.switchToLayer(2)).inside().active(active).category(category);
        this.keys().register(Keys.FILM_LAYER_4, () -> this.switchToLayer(3)).inside().active(active).category(category);
    }

    /**
     * Alt + A over the dope sheet opens the add-keyframe picker, the keyboard equivalent of the
     * timeline context menu's entry. {@code .inside()} scopes it to the dope sheet: the clips
     * timeline owns the same combo for its own "add clip at tick" (equally scoped now), and a
     * key press is consumed by exactly one element, so both need a gate to stay predictable.
     */
    private void registerAddKeyframeKey()
    {
        Supplier<Boolean> active = () -> this.keyframeEditor != null && !Gizmo.INSTANCE.isEditing();

        this.keys()
            .register(Keys.KEYFRAMES_ADD_KEYFRAME, this::openAddKeyframeMenu)
            .inside()
            .active(active)
            .category(UIKeys.KEYFRAMES_KEYS_CATEGORY);

        /* Alt + Shift + A keys a whole column. Both combos live on this element, and within one
         * element the longer one wins the match, so the plain Alt + A above doesn't shadow it. */
        this.keys()
            .register(Keys.KEYFRAMES_ADD_KEYFRAME_COLUMN, this::insertKeyframeColumn)
            .inside()
            .active(active)
            .category(UIKeys.KEYFRAMES_KEYS_CATEGORY);
    }

    /**
     * Key every row of the dope sheet group under the mouse at the playhead &mdash; a whole column
     * in one go. The group is the one the mouse is in, header row or track row alike; over a
     * top level row, over nothing, or on a sheet that has no groups at all (a camera clip's
     * tracks) it keys every row instead.
     *
     * <p>A row that already keys the playhead keeps its keyframe untouched; the rest are seeded
     * from the surrounding animation, so the column changes nothing visibly. The whole column
     * ends up selected, ready to be dragged or retimed as one.</p>
     */
    private void insertKeyframeColumn()
    {
        if (this.keyframeEditor == null)
        {
            return;
        }

        UIKeyframes view = this.keyframeEditor.view;
        IUIKeyframeGraph graph = view.getGraph();
        /* The group rows only exist in the dope sheet; the curve editor shows one track, and
         * whatever it shows is the column */
        UIKeyframeGroup group = graph == view.getDopeSheet() ? view.getDopeSheet().getHoveredGroup(this.getContext().mouseY) : null;
        List<UIKeyframeSheet> sheets = group == null ? graph.getSheets() : group.getSheets();
        float tick = view.getTick();

        /* Insert first, select after: adding a keyframe clears the selection and takes it for
         * itself, so the column can only be gathered once every row has one */
        for (UIKeyframeSheet sheet : sheets)
        {
            if (AutoKey.findKeyframe(sheet.channel, tick) == null)
            {
                graph.addKeyframe(sheet, tick, null);
            }
        }

        graph.clearSelection();

        for (UIKeyframeSheet sheet : sheets)
        {
            Keyframe keyframe = AutoKey.findKeyframe(sheet.channel, tick);

            if (keyframe != null)
            {
                sheet.selection.add(keyframe);
            }
        }

        graph.pickSelected();
    }

    /**
     * Mirror the selected pose keyframes the way {@link mchorse.bbs_mod.utils.pose.Pose#flip}
     * mirrors a pose, but keyframe by keyframe (context menu / Ctrl + Shift + F). A bone with no
     * opposite-side counterpart flips its selected keyframes in place. A paired bone trades
     * keyframes with its counterpart track and mirrors both: at every selected tick, the side
     * missing a keyframe is keyed first (seeded from its own animation, so the keyframe holds
     * what that side already looked like) and joined to the selection, and then the two
     * keyframes swap contents and mirror. A counterpart track that doesn't exist yet is
     * attached on the spot, the same way the add-keyframe picker attaches one.
     */
    private void flipPoseKeyframes()
    {
        Replay replay = this.getReplay();

        if (this.keyframeEditor == null || replay == null)
        {
            return;
        }

        /* The dope sheet owns every row in both views, so the flip sees the partner
         * tracks even while the curve editor shows a single one */
        IUIKeyframeGraph graph = this.keyframeEditor.view.getDopeSheet();
        List<UIReplaysEditorUtils.PoseFlipOp> ops = UIReplaysEditorUtils.collectPoseFlipOps(graph);

        if (ops.isEmpty())
        {
            return;
        }

        /* Attach the counterpart tracks that don't exist yet, and rebuild the rows so
         * their sheets become visible to the lookups below */
        boolean attached = false;

        for (UIReplaysEditorUtils.PoseFlipOp op : ops)
        {
            if (op.partnerSheetId != null && graph.getSheet(op.partnerSheetId) == null)
            {
                UIReplaysEditorUtils.attachFormTrack(this.filmPanel, replay, op.modelForm.pose.getOrCreateQuiet(op.partnerBone), null);

                attached = true;
            }
        }

        if (attached)
        {
            this.filmPanel.getEditorState().markTracksChanged();
            this.reconcile();

            graph = this.keyframeEditor.view.getDopeSheet();
        }

        for (UIReplaysEditorUtils.PoseFlipOp op : ops)
        {
            UIKeyframeSheet sheet = graph.getSheet(op.sheetId);
            UIKeyframeSheet partner = op.partnerSheetId == null ? null : graph.getSheet(op.partnerSheetId);

            if (sheet == null)
            {
                continue;
            }

            if (partner == null)
            {
                /* No counterpart: mirror the selected keyframes in place */
                sheet.channel.preNotify();

                for (float tick : op.ticks)
                {
                    Keyframe keyframe = AutoKey.findKeyframe(sheet.channel, tick);

                    if (keyframe != null)
                    {
                        UIReplaysEditorUtils.flipPoseKeyframe(keyframe);
                    }
                }

                sheet.channel.postNotify();
            }
            else
            {
                /* Key every selected tick on both sides first (a fresh keyframe holds the
                 * side's own state at that tick), then trade places and mirror */
                for (float tick : op.ticks)
                {
                    this.ensureFlipKeyframe(sheet, tick);
                    this.ensureFlipKeyframe(partner, tick);
                }

                sheet.channel.preNotify();
                partner.channel.preNotify();

                for (float tick : op.ticks)
                {
                    Keyframe a = AutoKey.findKeyframe(sheet.channel, tick);
                    Keyframe b = AutoKey.findKeyframe(partner.channel, tick);

                    if (a == null || b == null)
                    {
                        continue;
                    }

                    a.swapContent(b);
                    UIReplaysEditorUtils.flipPoseKeyframe(a);
                    UIReplaysEditorUtils.flipPoseKeyframe(b);
                }

                sheet.channel.postNotify();
                partner.channel.postNotify();
            }
        }

        graph.pickSelected();
    }

    /** Find or create (self-notified) the keyframe at the tick, and join it to the row's selection. */
    private void ensureFlipKeyframe(UIKeyframeSheet sheet, float tick)
    {
        Keyframe existing = AutoKey.findKeyframe(sheet.channel, tick);
        Keyframe keyframe = existing != null ? existing : AutoKey.ensureKeyframe(sheet.channel, tick);

        sheet.addToSelection(keyframe, existing == null);
    }

    /**
     * Offer every property the dope sheet's subject can animate - the selected replay in replay
     * mode, the picked camera clip in camera mode - as a searchable menu, and key the picked one
     * at the playhead.
     */
    private void openAddKeyframeMenu()
    {
        UIAddKeyframeMenu.open(this.getContext(), this.filmPanel);
    }

    /**
     * Make the given layer active on the dope sheet: {@code -1} is the base cluster, {@code 0..N}
     * an additive layer. Slots past the last layer are ignored so pressing 4 with only two layers
     * is a no-op rather than an error.
     */
    private void switchToLayer(int index)
    {
        Replay replay = this.getReplay();

        if (replay == null || index >= replay.layers.getList().size())
        {
            return;
        }

        FilmEditorContext state = this.filmPanel.getEditorState();

        if (state.getActiveLayer() != index)
        {
            state.setActiveLayer(index);
            UIUtils.playClick();
        }
    }

    /**
     * Attach other layers' channels as onion-skin ghosts on each additive-property
     * sheet, so the dope sheet shows where the base and the other layers key the
     * same bone/transform while you edit the active one. Only additive props (pose
     * bones, the whole-form transform) can be layered, so only they get ghosts.
     */
    private void attachGhosts(List<UIKeyframeSheet> sheets)
    {
        List<ReplayKeyframes> others = this.otherClusters();

        if (others.isEmpty())
        {
            return;
        }

        for (UIKeyframeSheet sheet : sheets)
        {
            if (sheet.property instanceof BaseKeyframeFactoryValue<?> property && property.getFactory().isAdditive())
            {
                String path = FormUtils.getPropertyPath(property);

                for (ReplayKeyframes cluster : others)
                {
                    KeyframeChannel channel = cluster.get(path);

                    if (channel != null && !channel.isEmpty())
                    {
                        sheet.ghosts.add(channel);
                    }
                }
            }
        }
    }

    /** Every animation cluster (base + each additive layer) except the active one. */
    private List<ReplayKeyframes> otherClusters()
    {
        Replay replay = this.getReplay();
        List<ReplayKeyframes> result = new ArrayList<>();

        if (replay == null)
        {
            return result;
        }

        ReplayKeyframes active = this.activeAnimation();

        if (replay.animation != active)
        {
            result.add(replay.animation);
        }

        for (ReplayLayer layer : replay.layers.getList())
        {
            if (layer.keyframes != active)
            {
                result.add(layer.keyframes);
            }
        }

        return result;
    }

    /** The channel driving a property: its embedded track (replay/clip props) or the active cluster's channel (form leaves). */
    private KeyframeChannel<?> channelOf(BaseKeyframeFactoryValue<?> property)
    {
        if (property.hasTrack())
        {
            return property.getTrack();
        }

        Replay replay = this.getReplay();

        return replay == null ? null : this.activeAnimation().get(FormUtils.getPropertyPath(property));
    }

    /**
     * Reconcile the dope sheets against the editor state: mark each stale when its own
     * inputs changed, build the one the current mode shows if it is stale, and show it.
     * A mode switch on its own rebuilds nothing — it only swaps which of the two is up.
     * Cheap compares when nothing changed — callable eagerly by code that operates on the
     * dope sheet right after a state write (mode switches handing over the timeline
     * viewport, viewport picking).
     */
    public void reconcile()
    {
        FilmEditorContext state = this.filmPanel.getEditorState();
        boolean replayMode = state.isReplayMode();
        Replay replay = state.getReplay();
        Clip clip = state.getCameraClip();
        Form formRoot = state.getForm();
        int tracks = state.tracksRevision();
        boolean tracksChanged = tracks != this.builtTracksRevision;

        this.replaySheetsDirty |= replay != this.builtReplay || formRoot != this.builtFormRoot || tracksChanged;
        this.clipSheetsDirty |= clip != this.builtClip || tracksChanged;

        this.builtReplay = replay;
        this.builtClip = clip;
        this.builtFormRoot = formRoot;
        this.builtTracksRevision = tracks;

        boolean built = this.buildSheets(replayMode);

        if (built || replayMode != this.builtReplayMode)
        {
            this.builtReplayMode = replayMode;

            this.showSheets(replayMode);
        }

        if (this.pendingReveal != null)
        {
            this.revealTrack(this.pendingReveal);
            this.pendingReveal = null;
        }
    }

    /**
     * Build the mode's dope sheet if it went stale, leaving the other one alone — a sheet
     * that nothing touched is never rebuilt, and one that went stale while hidden is rebuilt
     * when it next comes up rather than in the background. Reports whether it built.
     */
    private boolean buildSheets(boolean replayMode)
    {
        if (replayMode ? !this.replaySheetsDirty : !this.clipSheetsDirty)
        {
            return false;
        }

        if (replayMode)
        {
            this.replaySheetsDirty = false;

            this.buildReplaySheets();
        }
        else
        {
            this.clipSheetsDirty = false;

            this.buildClipSheets();
        }

        return true;
    }

    /** Bring the mode's dope sheet up and put the other away. */
    private void showSheets(boolean replayMode)
    {
        this.keyframeEditor = replayMode ? this.replaySheets : this.clipSheets;

        this.putSheetsAway(this.replaySheets, replayMode);
        this.putSheetsAway(this.clipSheets, !replayMode);

        this.layerBar.setVisible(replayMode && this.getReplay() != null);

        this.resize();
    }

    /**
     * Both flags, not just visibility: only rendering skips invisible elements, while input is
     * dispatched to every *enabled* child. Now that the two dope sheets coexist, the one that
     * is put away would otherwise keep taking clicks and keybinds out from under the one on
     * screen — they overlap, and its rows are still perfectly live.
     */
    private void putSheetsAway(UIKeyframeEditor editor, boolean shown)
    {
        if (editor != null)
        {
            editor.setVisible(shown);
            editor.setEnabled(shown);
        }
    }

    /**
     * Swap a freshly built dope sheet in for the one it replaces, carrying over what the old
     * one had: its time viewport (both are the same flavor, so the axis means the same thing)
     * and, through the channels, its selection. A first build has nothing to carry and starts
     * from a fresh view.
     */
    private UIKeyframeEditor replaceSheets(UIKeyframeEditor previous, UIKeyframeEditor editor)
    {
        if (editor != null)
        {
            if (previous != null)
            {
                /* The reopen resets the views, so the viewport hand-off goes after it */
                this.carryEditedTrack(previous, editor);
                editor.view.copyViewport(previous.view);
            }
            else
            {
                editor.view.resetView();
            }
        }

        if (previous != null)
        {
            previous.removeFromParent();
        }

        if (editor != null)
        {
            this.add(editor);
            this.restoreSelection(editor);
        }

        return editor;
    }

    /**
     * Keep the curve editor open across a rebuild: when the outgoing dope sheet was
     * editing a track and the fresh one has a row with the same id, reopen it there
     * and carry the graph's own view (the value axis, the transform component)
     * along. Rebuilds fire on every undo (see {@link UIFilmPanel#undo()}), so
     * without this the curve editor would fall back to the dope sheet on each one.
     * A track the rebuild dropped stays on the dope sheet.
     */
    private void carryEditedTrack(UIKeyframeEditor previous, UIKeyframeEditor editor)
    {
        if (!previous.view.isEditing())
        {
            return;
        }

        UIKeyframeSheet last = previous.view.getGraph().getLastSheet();
        UIKeyframeSheet sheet = last == null ? null : editor.view.getDopeSheet().getSheet(last.id);

        if (sheet == null || !UIKeyframes.canEditSheet(sheet))
        {
            return;
        }

        editor.view.editSheet(sheet);

        /* Field copy, not a save/restore round-trip: the fresh editor has no laid
         * out area yet, and a min/max view restore silently no-ops without one */
        if (previous.view.getGraph() instanceof UIKeyframeGraph old && editor.view.getGraph() instanceof UIKeyframeGraph fresh)
        {
            fresh.copyView(old);
        }
    }

    /**
     * Park the selection of the rows that are about to be destroyed, keyed by channel. A row
     * whose selection was emptied drops its entry, so clearing a selection sticks instead of
     * being resurrected by the next rebuild.
     */
    private void rememberSelection(UIKeyframeEditor editor)
    {
        if (editor == null)
        {
            return;
        }

        for (UIKeyframeSheet sheet : editor.view.getGraph().getSheets())
        {
            if (sheet.selection.hasAny())
            {
                this.savedSelection.put(sheet.channel, new ArrayList<>(sheet.selection.getSelected()));
            }
            else
            {
                this.savedSelection.remove(sheet.channel);
            }
        }
    }

    /**
     * Re-select, on the freshly built rows, what their channels had selected before. Keyframes
     * deleted in the meantime are skipped by the selection itself, which ignores ones no longer
     * in the channel.
     */
    private void restoreSelection(UIKeyframeEditor editor)
    {
        if (editor == null || this.savedSelection.isEmpty())
        {
            return;
        }

        for (UIKeyframeSheet sheet : editor.view.getGraph().getSheets())
        {
            List<Keyframe> keyframes = this.savedSelection.get(sheet.channel);

            if (keyframes != null)
            {
                for (Keyframe keyframe : keyframes)
                {
                    sheet.selection.add(keyframe);
                }
            }
        }
    }

    /**
     * Whether a row's track is what the property panels are editing right now — the
     * pose bone picked in the pose editor, the form transform on the General tab,
     * the anchor on its tab — so the dope sheet tints the row and the track being
     * posed is easy to find (see {@link UIKeyframes#highlighted}).
     */
    private boolean isEditedTrack(UIKeyframeSheet sheet)
    {
        if (sheet.property == null)
        {
            return false;
        }

        UIFilmFormEditor formEditor = this.filmPanel.getActiveFormEditor();

        return formEditor != null && sheet.property == formEditor.getEditedProperty();
    }

    /**
     * A property edit wrote {@code keyframe} into {@code channel} at the playhead
     * (see {@link FilmFormFieldBinding}): add it to its row's selection the way
     * Blender does — the selection the user built up stays, the edited keyframe
     * joins it. A channel created by this very edit has no row yet (the dope sheet
     * rebuilds on the next reconcile), so its keyframe is parked with the saved
     * selections that same rebuild restores from.
     */
    public void addEditedKeyframeToSelection(KeyframeChannel<?> channel, Keyframe<?> keyframe, boolean inserted)
    {
        if (this.replaySheets != null)
        {
            UIKeyframeSheet sheet = this.replaySheets.view.getDopeSheet().getSheet(keyframe);

            if (sheet != null)
            {
                sheet.addToSelection(keyframe, inserted);

                return;
            }
        }

        List<Keyframe> parked = this.savedSelection.computeIfAbsent(channel, (c) -> new ArrayList<>());

        if (!parked.contains(keyframe))
        {
            parked.add(keyframe);
        }
    }

    /**
     * The dope sheet row currently displaying this channel, searched across both
     * keyframe editors (replay rows and the picked clip's rows); null when no built
     * row shows it. Multi-edit fan-out targets its selection.
     */
    public UIKeyframeSheet findSheet(KeyframeChannel<?> channel)
    {
        UIKeyframeSheet sheet = this.findSheet(this.replaySheets, channel);

        return sheet != null ? sheet : this.findSheet(this.clipSheets, channel);
    }

    private UIKeyframeSheet findSheet(UIKeyframeEditor editor, KeyframeChannel<?> channel)
    {
        if (editor == null)
        {
            return null;
        }

        for (UIKeyframeSheet sheet : editor.view.getGraph().getSheets())
        {
            if (sheet.channel == channel)
            {
                return sheet;
            }
        }

        return null;
    }

    /** The picked camera clip's property tracks as plain dope sheet rows. */
    private void buildClipSheets()
    {
        UIKeyframeEditor previous = this.clipSheets;
        Clip clip = this.filmPanel.cameraEditor.getClip();

        this.rememberSelection(previous);

        if (clip == null || this.film == null)
        {
            this.clipSheets = this.replaceSheets(previous, null);

            return;
        }

        UIKeyframeEditor editor = new UIKeyframeEditor((consumer) -> new UIFilmKeyframes(this.filmPanel.cameraEditor, consumer));

        editor.full(this);
        editor.setUndoId("clip_keyframe_editor");
        editor.view.helpKey("film.timeline.keyframes");
        editor.view.rulerRenderer((context) -> renderRuler(context, editor.view, this.filmPanel.cameraEditor, this.film.camera, clip.tick.get()));
        editor.view.duration(() -> clip.duration.get());

        /* The editor exists even with no tracks: this is where the clip's first one gets added.
         * Both share one order and the sort is stable, so they come out in this order. */
        editor.view.context((menu) ->
        {
            menu.action(Icons.ADD, UIKeys.FILM_ADD_KEYFRAME, this::openAddKeyframeMenu).order(-2);

            UIKeyframeSheet sheet = editor.view.getGraph().getSheet(this.getContext().mouseY);

            if (sheet != null)
            {
                menu.action(Icons.REMOVE, UIKeys.FILM_PROPERTY_TRACK_REMOVE, Colors.NEGATIVE, () -> this.removeTrack(sheet)).order(-2);
            }
        });

        /* Colored and iconed off the property's own key, exactly like the replay rows: x is red,
         * y green, z blue whichever order the clip declares them in. Cycling a palette by row
         * index instead used to hand the same property a different color in every clip. */
        for (BaseKeyframeFactoryValue<?> leaf : UIFieldBinding.collectTracked(clip))
        {
            String label = relativeKey(clip, leaf);
            UIKeyframeSheet sheet = new UIKeyframeSheet(label, IKey.constant(label), getColor(label), false, leaf.getTrack(), leaf);

            editor.view.addSheet(sheet.icon(getIcon(label)));
        }

        this.clipSheets = this.replaceSheets(previous, editor);
    }

    /** The selected replay's tracks, partitioned into the collapsible sections. */
    private void buildReplaySheets()
    {
        UIKeyframeEditor previous = this.replaySheets;

        this.rememberSelection(previous);

        if (this.getReplay() == null)
        {
            this.replaySheets = this.replaceSheets(previous, null);

            return;
        }

        List<UIKeyframeSheet> sheets = new ArrayList<>();

        this.collectCuratedSheets(sheets);
        this.collectDisplaySheets(sheets);
        this.collectFormPropertySheets(sheets);
        this.collectIKSheets(sheets);
        this.collectPhysicsSheets(sheets);
        this.attachGhosts(sheets);

        /* Partition the gathered sheets into the collapsible sections, keeping enum order */
        Map<TimelineSection, List<UIKeyframeSheet>> sections = new LinkedHashMap<>();

        for (TimelineSection section : TimelineSection.values())
        {
            sections.put(section, new ArrayList<>());
        }

        for (UIKeyframeSheet sheet : sheets)
        {
            sections.get(sectionOf(sheet)).add(sheet);
        }

        /* The editor exists even with no tracks: the timeline's context menu is
         * where the first keyframe track gets added */
        {
            UIKeyframeEditor editor = new UIKeyframeEditor((consumer) -> new UIFilmKeyframes(this.filmPanel.cameraEditor, consumer).absolute(), this::focusPickedKeyframe);

            editor.relative(this).x(LAYER_BAR_WIDTH).y(0).w(1F, -LAYER_BAR_WIDTH).h(1F);
            editor.setUndoId("replay_keyframe_editor");

            this.layerBar.relative(this).xy(0, 0).w(LAYER_BAR_WIDTH).h(1F);
            editor.view.helpKey("film.timeline.keyframes");

            editor.view.rulerRenderer((context) -> renderRuler(context, editor.view, this.filmPanel.cameraEditor, this.film.camera, 0));
            editor.view.duration(() -> this.film.camera.calculateDuration());
            editor.view.missingTrack(this::pasteMissingTrack);
            editor.view.highlighted(this::isEditedTrack);
            editor.view.context(menu ->
            {
                UIKeyframeSheet sheet = editor.view.getGraph().getSheet(this.getContext().mouseY);

                /* Pinned above the keyframe editor's own actions (default order is -1). The
                 * timeline context menu removes the track under the cursor from the source: a
                 * replay property drops its embedded track, a form/model sub-track drops its
                 * channel from the replay's animation cluster. */
                /* These share one order, and the sort behind it is stable, so they come out in the
                 * order they go in here */
                menu.action(Icons.ADD, UIKeys.FILM_ADD_KEYFRAME, this::openAddKeyframeMenu).order(-2);

                if (sheet != null)
                {
                    menu.action(Icons.REMOVE, UIKeys.FILM_PROPERTY_TRACK_REMOVE, Colors.NEGATIVE, () -> this.removeTrack(sheet)).order(-2);
                }

                menu.action(Icons.SHIFT_FORWARD, UIKeys.FILM_INSERT_SPACE_TITLE, this::openInsertSpaceOverlay).order(-2);

                if (this.getReplay().form.get() instanceof ModelForm modelForm)
                {
                    /* Baking a model animation is offered on the pose tree's bone tracks */
                    if (sheet != null && sheet.property != null && sheet.property.getParent() instanceof ValuePoseTree)
                    {
                        Form sheetForm = FormUtils.getForm(sheet.property);
                        ModelForm poseModelForm = sheetForm instanceof ModelForm m ? m : modelForm;

                        menu.action(Icons.POSE, UIKeys.FILM_REPLAY_CONTEXT_ANIMATION_TO_KEYFRAMES, () ->
                        {
                            ModelInstance model = ModelFormRenderer.getModel(poseModelForm);

                            if (model != null)
                            {
                                UIOverlay.addOverlay(
                                    this.getContext(),
                                    new UIAnimationToPoseOverlayPanel(
                                        (animationKey, onlyKeyframes, length, step) ->
                                        {
                                            int current = this.filmPanel.getCursor();
                                            IEntity entity = this.filmPanel.getController().getCurrentEntity();

                                            UIReplaysEditorUtils.animationToBoneKeyframes(editor, this.getReplay(), poseModelForm, entity, current, animationKey, onlyKeyframes, length, step);
                                        },
                                    poseModelForm, sheet), 200, 197
                                );
                            }
                        });
                    }
                }

                if (UIReplaysEditorUtils.hasSelectedPoseKeyframes(editor.view.getDopeSheet()))
                {
                    menu.action(Icons.CONVERT, UIKeys.FILM_FLIP_POSE_KEYFRAMES, this::flipPoseKeyframes);
                }
            });

            /* Same element as the time-flip Ctrl + F: within one manager the longer combo
             * wins the match, so this doesn't get shadowed by it */
            editor.view.keys().register(Keys.KEYFRAMES_FLIP_POSE, this::flipPoseKeyframes).category(UIKeys.KEYFRAMES_KEYS_CATEGORY);

            /* Every non-empty section becomes one or more collapsible groups: a body
             * part's tracks split into their own "<Section> (<path>)" group instead of
             * mixing into the main form's, keeping the section's color and order. Each
             * group's collapsed state is remembered (persisted globally) on its own. */
            for (Map.Entry<TimelineSection, List<UIKeyframeSheet>> entry : sections.entrySet())
            {
                TimelineSection section = entry.getKey();
                UIKeyframeGroup group = null;
                String groupPath = null;

                for (UIKeyframeSheet sheet : entry.getValue())
                {
                    Form form = getSheetForm(sheet);
                    String path = form == null ? "" : FormUtils.getPath(form);

                    if (group == null || !path.equals(groupPath))
                    {
                        /* Add a group only once it's fully populated: addElement flattens the
                         * group's children into the sheet list at call time, so registering an
                         * empty group would leave its sheets out and break selection lookups. */
                        if (group != null)
                        {
                            editor.view.addElement(group);
                        }

                        group = this.createSectionGroup(section, path);
                        groupPath = path;
                    }

                    group.add(sheet);
                }

                if (group != null)
                {
                    editor.view.addElement(group);
                }
            }

            this.replaySheets = this.replaceSheets(previous, editor);
        }
    }

    /**
     * Build a collapsible dope-sheet group for one section and form. The main form uses the plain
     * section label (e.g. "Pose"); a body part gets its own group tagged with its path (e.g.
     * "Pose (0)"), keeping the section's color, with its collapse state remembered separately.
     */
    private UIKeyframeGroup createSectionGroup(TimelineSection section, String path)
    {
        boolean bodyPart = !path.isEmpty();
        IKey label = bodyPart ? IKey.constant("%s (%s)").format(section.label, IKey.constant(path)) : section.label;
        UIKeyframeGroup group = new UIKeyframeGroup(label, section.color);

        group.collapsed = false;
        group.rememberAs("replay_timeline_" + section.id + (bodyPart ? "_" + path : ""));

        return group;
    }

    /**
     * Take in a pasted track the timeline has no row for. Form animation lives
     * in the replay's cluster, so its channel can be attached on demand - which
     * is what lets a whole pose be pasted onto a replay that has no bone tracks
     * yet. The leaf is materialized first: a form that was never posed has no
     * bone child to resolve the path against.
     */
    private boolean pasteMissingTrack(String id, UIKeyframes.PastedKeyframes pasted, float offset)
    {
        Replay replay = this.getReplay();

        if (replay == null)
        {
            return false;
        }

        Form root = replay.form.get();

        if (!(FormUtils.getOrCreateValue(root, id) instanceof BaseKeyframeFactoryValue<?> property) || property.getFactory() != pasted.factory)
        {
            return false;
        }

        KeyframeChannel channel = this.filmPanel.getEditorState().getActiveAnimation(property).getOrCreate(root, id);

        if (channel == null)
        {
            return false;
        }

        BaseValue.edit(channel, (c) -> UIKeyframes.pasteKeyframesTo(c, pasted, offset));

        this.filmPanel.getEditorState().markTracksChanged();

        return true;
    }

    /**
     * Remove the keyframe track of the row under the cursor from the source,
     * mirroring the two {@link UIKeys#FILM_PROPERTY_TRACK_REMOVE} paths of the
     * field bindings. A form or model sub-track (its owning form resolves through
     * the sheet's form or the property's ancestry) lives in the replay's animation
     * cluster keyed by the sheet id, so it drops via {@link ReplayKeyframes#removeChannel};
     * a replay-level property (position, equipment, name tag, ...) keeps an embedded
     * track it drops via {@link BaseKeyframeFactoryValue#removeTrack}.
     *
     * <p>Serves both dope sheets: a camera clip's property has no owning form either, so it
     * takes the embedded-track path unchanged.</p>
     */
    private void removeTrack(UIKeyframeSheet sheet)
    {
        if (sheet == null)
        {
            return;
        }

        Form form = sheet.form != null ? sheet.form : (sheet.property == null ? null : FormUtils.getForm(sheet.property));

        if (form != null)
        {
            ReplayKeyframes animation = this.filmPanel.getEditorState().getActiveAnimation();

            if (animation != null)
            {
                BaseValue.edit(animation, (a) -> a.removeChannel(form, sheet.id));
            }
        }
        else if (sheet.property instanceof BaseKeyframeFactoryValue<?> property)
        {
            BaseValue.edit(property, BaseKeyframeFactoryValue::removeTrack);
        }

        this.filmPanel.getEditorState().markTracksChanged();
    }

    /**
     * Prompt for an amount and insert that many ticks of empty space at the playhead across the
     * whole film — every replay's keyframe tracks and the camera clips ripple forward together.
     */
    private void openInsertSpaceOverlay()
    {
        if (this.film == null)
        {
            return;
        }

        UINumberOverlayPanel overlay = new UINumberOverlayPanel(UIKeys.FILM_INSERT_SPACE_TITLE, UIKeys.FILM_INSERT_SPACE_DESCRIPTION, (amount) ->
        {
            UIReplaysEditorUtils.insertSpace(this.film, this.filmPanel.getCursor(), amount.intValue());
            this.filmPanel.getEditorState().markTracksChanged();
        });

        overlay.value.limit(1).integer().setValue(1D);

        UIOverlay.addOverlay(this.getContext(), overlay);
    }

    private void collectCuratedSheets(List<UIKeyframeSheet> sheets)
    {
        for (String key : ReplayProperties.CURATED_PROPERTIES)
        {
            BaseValue value = this.getReplay().props.get(key);

            if (value instanceof BaseKeyframeFactoryValue<?> property && property.hasTrack())
            {
                sheets.add(new UIKeyframeSheet(key, IKey.constant(key), getColor(key), false, property.getTrack(), property).icon(ICONS.get(key)));
            }
        }
    }

    /** The replay-level display properties (name tag, shadow) that have tracks. */
    private void collectDisplaySheets(List<UIKeyframeSheet> sheets)
    {
        for (BaseKeyframeFactoryValue<?> property : this.getReplay().getDisplayProperties())
        {
            if (property.hasTrack())
            {
                String key = relativeKey(this.getReplay(), property);

                sheets.add(new UIKeyframeSheet(key, IKey.constant(key), getColor(key), false, property.getTrack(), property).icon(getIcon(key)));
            }
        }
    }

    private void collectFormPropertySheets(List<UIKeyframeSheet> sheets)
    {
        this.collectFormSheets(sheets, this.getReplay().form.get());
    }

    /** Collect a form's animated property sheets (leaves with tracks), then its model sub-tracks, then recurse into body parts. */
    private void collectFormSheets(List<UIKeyframeSheet> sheets, Form form)
    {
        if (form == null)
        {
            return;
        }

        List<UIKeyframeSheet> formSheets = new ArrayList<>();
        boolean nested = form.getParentForm() != null;

        for (BaseValue value : form.getAll())
        {
            /* There is no need to animate body part anchor properties */
            if (!value.isVisible() || (nested && value.getId().equals("anchor")))
            {
                continue;
            }

            if (value instanceof BaseKeyframeFactoryValue<?> property)
            {
                String key = FormUtils.getPropertyPath(property);
                KeyframeChannel channel = this.activeAnimation().get(key);

                if (channel != null)
                {
                    UIKeyframeSheet sheet = new UIKeyframeSheet(key, IKey.constant(key), getColor(key), false, channel, property);

                    formSheets.add(sheet.icon(getIcon(key)));
                }
            }
        }

        this.flushForm(sheets, formSheets, form);

        for (BodyPart part : form.parts.getAllTyped())
        {
            this.collectFormSheets(sheets, part.getForm());
        }
    }

    /** IK tracks live in their own category; they are not form properties, so collect them by walking the form tree. */
    private void collectIKSheets(List<UIKeyframeSheet> sheets)
    {
        this.collectIKSheets(sheets, this.getReplay().form.get());
    }

    private void collectIKSheets(List<UIKeyframeSheet> sheets, Form form)
    {
        if (form == null)
        {
            return;
        }

        if (form instanceof ModelForm modelForm)
        {
            UIReplaysEditorUtils.addIKControlSheet(modelForm, this.activeAnimation(), sheets);
            UIReplaysEditorUtils.addIKTargetSheets(modelForm, this.activeAnimation(), sheets);
            UIReplaysEditorUtils.addPoleTargetSheets(modelForm, this.activeAnimation(), sheets);
        }

        for (BodyPart part : form.parts.getAllTyped())
        {
            this.collectIKSheets(sheets, part.getForm());
        }
    }

    /** Physics tracks live in their own category; like IK they are not form properties, so collect them by walking the form tree. */
    private void collectPhysicsSheets(List<UIKeyframeSheet> sheets)
    {
        this.collectPhysicsSheets(sheets, this.getReplay().form.get());
    }

    private void collectPhysicsSheets(List<UIKeyframeSheet> sheets, Form form)
    {
        if (form == null)
        {
            return;
        }

        if (form instanceof ModelForm modelForm)
        {
            UIReplaysEditorUtils.addPhysicsControlSheet(modelForm, this.activeAnimation(), sheets);
            UIReplaysEditorUtils.addWindControlSheet(modelForm, this.activeAnimation(), sheets);
            UIReplaysEditorUtils.addPhysicsTargetSheets(modelForm, this.activeAnimation(), sheets);
        }

        for (BodyPart part : form.parts.getAllTyped())
        {
            this.collectPhysicsSheets(sheets, part.getForm());
        }
    }

    private void flushForm(List<UIKeyframeSheet> sheets, List<UIKeyframeSheet> formSheets, Form form)
    {
        List<UIKeyframeSheet> orderedFormSheets = new ArrayList<>(formSheets);
        formSheets.clear();

        if (form instanceof ModelForm modelForm)
        {
            List<UIKeyframeSheet> materialSheets = new ArrayList<>();
            UIReplaysEditorUtils.addMaterialTextureSheets(modelForm, this.activeAnimation(), materialSheets);
            orderedFormSheets.addAll(materialSheets);

            List<UIKeyframeSheet> boneSheets = new ArrayList<>();
            Map<String, Integer> depthBySheetId = new HashMap<>();
            UIReplaysEditorUtils.addBoneTrackSheets(modelForm, this.activeAnimation(), boneSheets, depthBySheetId);

            /* Bone rows keep their hierarchy depth as label indentation */
            for (UIKeyframeSheet boneSheet : boneSheets)
            {
                Integer depth = depthBySheetId.get(boneSheet.id);

                boneSheet.indent(depth == null ? 0 : depth);
            }

            orderedFormSheets.addAll(boneSheets);
        }

        sheets.addAll(orderedFormSheets);
    }

    public void pickForm(Form form, String bone)
    {
        this.pickFormBone(form, bone, false);
    }

    /**
     * Picking a model bone in the viewport is a pose edit; unfold the Pose
     * section so the picked bone's row is actually on screen.
     */
    private void pickFormBone(Form form, String bone, boolean insert)
    {
        if (form instanceof ModelForm modelForm && bone != null && !bone.isEmpty())
        {
            /* Tracks are opt-in: an insert-click on a bone without one attaches
             * it (seeded at the playhead), making the bone's row appear */
            if (insert)
            {
                ValuePoseTransform property = modelForm.pose.getOrCreateBone(bone);
                Replay replay = this.getReplay();
                String key = FormUtils.getPropertyPath(property);

                if (replay != null && !this.activeAnimation().has(key))
                {
                    UIReplaysEditorUtils.attachFormTrack(this.filmPanel, replay, property, null);
                    this.filmPanel.getEditorState().markTracksChanged();
                }
            }

            /* Scroll to the bone's row (once the reconcile below rebuilt the sheet) */
            ValuePoseTransform boneProperty = modelForm.pose.getBone(bone);

            if (boneProperty != null)
            {
                this.pendingReveal = boneProperty;
            }
        }

        /* The pick below operates on the dope sheet directly, so it must be fresh
         * (a track might have just been attached) */
        this.reconcile();

        UIReplaysEditorUtils.pickForm(this.keyframeEditor, this.filmPanel, form, bone, insert);

        /* The pick also focuses the picked (sub)form and bone in the inline form
         * editor below the replay properties. */
        UIFilmFormEditor formEditor = this.filmPanel.getActiveFormEditor();

        if (formEditor != null)
        {
            formEditor.pickFormBone(form, bone);
        }
    }

    /**
     * Clicking a keyframe in the dope sheet (without dragging it) brings up the form
     * properties tab that edits the clicked track - the bone's pose, the anchor, IK,
     * physics, and so on - so the timeline and the property editor stay in sync.
     */
    private void focusPickedKeyframe(Keyframe keyframe)
    {
        if (keyframe == null || this.keyframeEditor == null)
        {
            return;
        }

        UIKeyframeSheet sheet = this.keyframeEditor.view.getGraph().getSheet(keyframe);

        if (sheet != null)
        {
            this.filmPanel.parameters.focusSheet(sheet);
        }
    }

    public boolean clickViewport(UIContext context, Area area)
    {
        if (this.filmPanel.isFlying() && area.isInside(context))
        {
            if (context.mouseButton == 0 && this.filmPanel.getController().orbit.enabled)
            {
                this.filmPanel.getController().orbit.start(context);

                return true;
            }
            if (context.mouseButton == 2)
            {
                this.filmPanel.dashboard.orbit.start(2, context.mouseX, context.mouseY);

                return true;
            }
        }

        if (this.filmPanel.isFlying())
        {
            return false;
        }

        if (area.isInside(context) && context.mouseButton == 2 && this.filmPanel.getController().orbit.enabled)
        {
            this.filmPanel.getController().orbit.start(context);

            return true;
        }

        /* In the camera editor a right click opens the viewport menu, and it takes the click
         * whether or not anything ended up on that menu: it must never reach the form pick below,
         * which would select a limb and — a right click being that pick's insert gesture — drop a
         * keyframe on it. */
        if (context.mouseButton == 1 && !this.filmPanel.isReplayMode())
        {
            this.showViewportContextMenu(context, area);

            return true;
        }

        StencilFormFramebuffer stencil = this.filmPanel.getController().getStencil();

        /* In orbit mode left-drag rotates the camera anywhere, even over a form.
         * The form selection is deferred to release, so a click still selects but a
         * drag orbits instead of being swallowed by the form under the cursor. */
        if (area.isInside(context) && context.mouseButton == 0 && this.filmPanel.getController().orbit.enabled)
        {
            this.pendingPick = stencil.hasPicked() ? stencil.getPicked() : null;
            this.filmPanel.getController().orbit.start(context);

            return true;
        }

        if (stencil.hasPicked())
        {
            Pair<Form, String> pair = stencil.getPicked();

            if (pair != null && (context.mouseButton < 2 || (context.mouseButton == 2 && Window.isCtrlPressed())))
            {
                if (!this.filmPanel.isReplayMode())
                {
                    this.filmPanel.showPanel(this);
                }

                if (UIReplaysEditorUtils.pickFormWithOffers(context, pair, this::pickFormBone))
                {
                    return true;
                }
            }
        }
        else if (context.mouseButton == 1 && this.isVisible())
        {
            return this.showViewportContextMenu(context, area);
        }

        return false;
    }

    /**
     * The viewport's right-click menu. In the camera editor it leads with whatever the clip being
     * edited wants to aim at the world — reading a dolly zoom's focus distance off the depth
     * buffer, ray tracing a look clip's target — handing over the clicked point as normalized
     * viewport coordinates (0 to 1, top-left origin) so those land where the user aimed instead of
     * in the center of the frame. Both modes then get the replay placement actions, whenever the
     * click lands on a block.
     *
     * Returns whether a menu was actually put up, so a click that offers nothing keeps propagating.
     */
    private boolean showViewportContextMenu(UIContext context, Area area)
    {
        ContextMenuManager manager = new ContextMenuManager();

        this.fillReplayPlacementActions(manager, context, area);

        if (!this.filmPanel.isReplayMode())
        {
            this.fillClipActions(manager, context, area);
        }

        UIContextMenu menu = manager.create();

        if (menu == null)
        {
            return false;
        }

        context.replaceContextMenu(menu);

        return true;
    }

    private void fillClipActions(ContextMenuManager menu, UIContext context, Area area)
    {
        UIClip clip = this.filmPanel.parameters.getClipPanel();

        if (clip == null || area.w <= 0 || area.h <= 0)
        {
            return;
        }

        float u = (context.mouseX - area.x) / (float) area.w;
        float v = (context.mouseY - area.y) / (float) area.h;

        clip.fillViewportContextMenu(menu, u, v);
    }

    /**
     * Placing a replay where the click landed: on the block itself, or snapped to the block's
     * center and axis-aligned while Shift is held. Adds nothing when the ray misses.
     */
    private void fillReplayPlacementActions(ContextMenuManager menu, UIContext context, Area area)
    {
        World world = MinecraftClient.getInstance().world;
        Camera camera = this.filmPanel.getCamera();

        BlockHitResult blockHitResult = RayTracing.rayTrace(
            world,
            RayTracing.fromVector3d(camera.position),
            RayTracing.fromVector3f(
                CameraUtils.getMouseDirection(camera.projection, camera.view, context.mouseX, context.mouseY, area.x, area.y, area.w, area.h)
            ),
            256F
        );

        if (blockHitResult.getType() == HitResult.Type.MISS)
        {
            return;
        }

        Vector3d vec = new Vector3d(blockHitResult.getPos().x, blockHitResult.getPos().y, blockHitResult.getPos().z);
        boolean shift = Window.isShiftPressed();

        if (shift)
        {
            vec = new Vector3d(Math.floor(vec.x) + 0.5D, Math.round(vec.y), Math.floor(vec.z) + 0.5D);
        }

        final Vector3d finalVec = vec;
        float pitch = 0F;
        float yaw = shift ? 0F : MathUtils.toDeg(camera.rotation.y);

        menu.action(Icons.ADD, UIKeys.FILM_REPLAY_CONTEXT_ADD, () -> this.replaysList.replays.addReplay(finalVec, pitch, yaw));
        menu.action(Icons.POINTER, UIKeys.FILM_REPLAY_CONTEXT_MOVE_HERE, () -> this.moveReplay(finalVec.x, finalVec.y, finalVec.z));
    }

    public void releaseViewport(UIContext context, boolean dragged)
    {
        Pair<Form, String> pending = this.pendingPick;

        this.pendingPick = null;

        if (pending == null || dragged || context.mouseButton != 0)
        {
            return;
        }

        if (!this.filmPanel.isReplayMode())
        {
            this.filmPanel.showPanel(this);
        }

        UIReplaysEditorUtils.pickFormWithOffers(context, pending, this::pickFormBone);
    }

    public void close()
    {
        if (this.film != null)
        {
            lastFilm = this.film.getId();
            Replay r = this.getReplay();

            lastReplay = r == null ? 0 : this.film.replays.getList().indexOf(r);
        }
    }

    public void teleport()
    {
        if (this.filmPanel.getData() == null)
        {
            return;
        }

        Replay replay = this.getReplay();

        if (replay != null)
        {
            int tick = this.filmPanel.getCursor();
            Point relative = this.filmPanel.getData().relativeCoordinates.get();
            double x = replay.props.x.evaluateAt(tick) + relative.x;
            double y = replay.props.y.evaluateAt(tick) + relative.y;
            double z = replay.props.z.evaluateAt(tick) + relative.z;
            float yaw = replay.props.yaw.evaluateAt(tick).floatValue();
            float headYaw = replay.props.headYaw.evaluateAt(tick).floatValue();
            float bodyYaw = replay.props.bodyYaw.evaluateAt(tick).floatValue();
            float pitch = replay.props.pitch.evaluateAt(tick).floatValue();
            ClientPlayerEntity player = MinecraftClient.getInstance().player;

            PlayerUtils.teleport(x, y, z, headYaw, pitch);
            player.setYaw(yaw);
            player.setHeadYaw(headYaw);
            player.setBodyYaw(bodyYaw);
            player.setPitch(pitch);
        }
    }

    @Override
    public void render(UIContext context)
    {
        this.reconcile();
        this.refreshLayerBar();

        if (this.layerBar.isVisible())
        {
            context.batcher.box(this.layerBar.area.x, this.layerBar.area.y, this.layerBar.area.ex(), this.layerBar.area.ey(), BBSColors.a25());

            /* The separator line sits in the margin gap above the collapse/expand buttons */
            int dividerY = this.collapseGroups.area.y - 5;

            context.batcher.box(this.layerBar.area.x + 4, dividerY, this.layerBar.area.ex() - 4, dividerY + 1, BBSColors.a100());
        }

        super.render(context);
    }

    @Override
    public void applyUndoData(MapType data)
    {
        super.applyUndoData(data);

        List<Integer> selection = DataStorageUtils.intListFromData(data.getList("selection"));
        List<Integer> currentIndices = this.replaysList.replays.getCurrentIndices();

        this.setReplay(CollectionUtils.getSafe(this.film.replays.getList(), data.getInt("replay")), true, OrbitReaction.KEEP);

        currentIndices.clear();
        currentIndices.addAll(selection);
        this.replaysList.replays.update();
    }

    @Override
    public void collectUndoData(MapType data)
    {
        super.collectUndoData(data);

        int index = this.film.replays.getList().indexOf(this.getReplay());

        data.putInt("replay", index);
        data.put("selection", DataStorageUtils.intListToData(this.replaysList.replays.getCurrentIndices()));
    }

    /**
     * How the orbit camera should react when the selected replay is set.
     */
    public enum OrbitReaction
    {
        /** Reset the orbit camera to its default position. */
        RESET,
        /** Treat it as a user switching replays — teleport the pivot onto the replay if the setting allows. */
        SWITCH,
        /** Leave the orbit camera untouched (used when restoring selection during undo/redo). */
        KEEP
    }
}
