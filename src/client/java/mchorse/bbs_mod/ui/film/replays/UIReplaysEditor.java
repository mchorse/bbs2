package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.SoundBuffer;
import mchorse.bbs_mod.audio.Waveform;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.CameraUtils;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.ik.ModelIKRuntime;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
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
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.settings.values.core.ValuePoseTransform;
import mchorse.bbs_mod.settings.values.core.ValuePoseTree;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanels;
import mchorse.bbs_mod.ui.film.UIClipsPanel;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.film.replays.overlays.UIAnimationToPoseOverlayPanel;
import mchorse.bbs_mod.ui.film.utils.keyframes.UIFilmKeyframes;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeGroup;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.UIKeyframeDopeSheet;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIListOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Scale;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.renderers.TimelineRulerRenderer;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.PlayerUtils;
import mchorse.bbs_mod.utils.RayTracing;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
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
import java.util.Objects;
import java.util.Set;

public class UIReplaysEditor extends UIElement
{
    private static final Map<String, Integer> COLORS = new HashMap<>();
    private static final Map<String, Icon> ICONS = new HashMap<>();
    private static String lastFilm = "";
    private static int lastReplay;

    public UIReplaysListPanel replaysList;
    public UIReplayPropertiesPanel replayProperties;

    /** Width of the left strip that pads the timeline and hosts the actions toggle. */
    private static final int BAR_WIDTH = 20;

    /* Keyframes */
    public UIKeyframeEditor keyframeEditor;

    /* Action clips share the timeline area; the bottom-left toggle switches to them. */
    private UIClipsPanel actionTimeline;
    private UIIcon actionsToggle;
    private UIRenderable actionsBackdrop;
    private boolean actionsMode;

    /* Clips */
    private UIFilmPanel filmPanel;
    private Film film;
    private Replay replay;
    private boolean settingReplay;
    private Pair<Form, String> pendingPick;
    private boolean timelineVisible = true;
    private boolean propertiesVisible = true;

    /** Collapsible dope sheet sections replacing the old category tabs; sheets are grouped by what they animate. */
    public enum TimelineSection
    {
        POSE("pose", L10n.lang("bbs.ui.film.replays.section.pose"), Colors.RED),
        POSITION_ROTATION("position_rotation", L10n.lang("bbs.ui.film.replays.section.position_rotation"), Colors.BLUE),
        STATES("states", L10n.lang("bbs.ui.film.replays.section.states"), Colors.YELLOW),
        INPUT("input", L10n.lang("bbs.ui.film.replays.section.input"), Colors.GREEN),
        EQUIPMENT("equipment", L10n.lang("bbs.ui.film.replays.section.equipment"), Colors.ORANGE),
        DISPLAY("display", L10n.lang("bbs.ui.film.replays.section.display"), Colors.WHITE & Colors.RGB),
        FORM("form", L10n.lang("bbs.ui.film.replays.section.form"), Colors.CYAN),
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
        putColors(Colors.MAGENTA, "bodyYaw", "actions", "settings");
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
        ICONS.put("headYaw", Icons.HORIZONTAL);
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

        context.batcher.clip(area.x, area.y, area.ex(), rulerBottom, context);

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

        /* Actions toggle, pinned to the bottom of the left strip that pads the timeline. */
        this.actionsToggle = new UIIcon(Icons.ACTION, b -> this.toggleActionsMode());
        this.actionsToggle.tooltip(UIKeys.FILM_REPLAY_ACTIONS_TIMELINE, Direction.RIGHT);
        this.actionsBackdrop = new UIRenderable((context) ->
        {
            if (!this.actionsToggle.isVisible())
            {
                return;
            }

            Area area = this.area;

            context.batcher.box(area.x, area.y, area.x + BAR_WIDTH, area.ey(), BBSColors.chromeSurface());

            if (this.actionsMode)
            {
                UIDashboardPanels.renderHighlight(context.batcher, this.actionsToggle.area, Direction.LEFT);
            }
        });
        this.layoutBottomToggles();

        this.add(this.actionsBackdrop, this.actionsToggle);
        this.markContainer();
    }

    public void setFilm(Film film)
    {
        this.film = film;
        this.filmPanel.getController().orbit.reset();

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
        return this.replay;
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
            this.replay = replay;

            if (orbit == OrbitReaction.RESET)
            {
                this.filmPanel.getController().orbit.reset();
            }
            else if (orbit == OrbitReaction.SWITCH && replay != null && BBSSettings.editorOrbitTeleportOnSwitch.get())
            {
                this.filmPanel.getController().orbit.teleportPivotToReplay();
            }

            this.replayProperties.setReplay(replay);
            this.filmPanel.actionEditor.setClips(replay == null ? null : replay.actions);
            this.updateChannelsList();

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
        if (this.replay != null)
        {
            Point relative = Film.getRelativeCoordinates(this.replay);

            UIFieldBinding.set(this.filmPanel, this.replay.props.x, x - relative.x);
            UIFieldBinding.set(this.filmPanel, this.replay.props.y, y - relative.y);
            UIFieldBinding.set(this.filmPanel, this.replay.props.z, z - relative.z);
        }
    }

    /**
     * Bring the timeline to a property's keyframe track (used by the property
     * panels' "edit track keyframes" action): shows this panel and opens the
     * track's curve view.
     */
    public void focusTrack(BaseKeyframeFactoryValue<?> property)
    {
        this.filmPanel.showPanel(this);
        this.setActionsMode(false);
        this.updateChannelsList();

        if (this.keyframeEditor == null || !property.hasTrack())
        {
            return;
        }

        for (UIKeyframeSheet sheet : this.keyframeEditor.view.getGraph().getSheets())
        {
            if (sheet.channel == property.getTrack())
            {
                this.keyframeEditor.view.getDopeSheet().reveal(sheet);
                this.keyframeEditor.view.editSheet(sheet);

                break;
            }
        }
    }

    public void updateChannelsList()
    {
        UIKeyframes lastEditor = this.keyframeEditor != null ? this.keyframeEditor.view : null;

        if (this.keyframeEditor != null)
        {
            this.keyframeEditor.removeFromParent();
            this.keyframeEditor = null;
        }

        if (this.replay == null)
        {
            return;
        }

        List<UIKeyframeSheet> sheets = new ArrayList<>();

        this.collectCuratedSheets(sheets);
        this.collectDisplaySheets(sheets);
        this.collectFormPropertySheets(sheets);
        this.collectIKSheets(sheets);
        this.collectPhysicsSheets(sheets);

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

        /* Separate different forms' runs of tracks within each section */
        for (List<UIKeyframeSheet> sectionSheets : sections.values())
        {
            Form lastForm = null;
            boolean first = true;

            for (UIKeyframeSheet sheet : sectionSheets)
            {
                Form form = sheet.property == null ? null : FormUtils.getForm(sheet.property);

                if (!first && !Objects.equals(lastForm, form))
                {
                    sheet.separator = true;
                }

                lastForm = form;
                first = false;
            }
        }

        /* The editor exists even with no tracks: the timeline's context menu is
         * where the first keyframe track gets added */
        {
            this.keyframeEditor = new UIKeyframeEditor((consumer) -> new UIFilmKeyframes(this.filmPanel.cameraEditor, consumer).absolute())
                .target(this.filmPanel.editArea)
                .editPanelTopOffset(this.filmPanel::getEditPanelTopOffsetPx);
            this.keyframeEditor.relative(this).x(BAR_WIDTH).y(0).w(1F, -BAR_WIDTH).h(1F);
            this.keyframeEditor.setUndoId("replay_keyframe_editor");
            /* On the view, since in actions mode only the view gets hidden */
            this.keyframeEditor.view.helpKey("film.timeline.keyframes");

            this.layoutBottomToggles();

            /* Reset */
            if (lastEditor != null)
            {
                this.keyframeEditor.view.copyViewport(lastEditor);
            }

            this.keyframeEditor.view.rulerRenderer((context) -> renderRuler(context, this.keyframeEditor.view, this.filmPanel.cameraEditor, this.film.camera, 0));
            this.keyframeEditor.view.duration(() -> this.film.camera.calculateDuration());
            this.keyframeEditor.view.context(menu ->
            {
                /* Pinned above the keyframe editor's own actions (default order is -1) */
                menu.action(Icons.ADD, UIKeys.FILM_PROPERTY_TRACK_ADD, this::openAddTrackOverlay).order(-2);

                if (this.replay.form.get() instanceof ModelForm modelForm)
                {
                    int mouseY = this.getContext().mouseY;
                    UIKeyframeSheet sheet = this.keyframeEditor.view.getGraph().getSheet(mouseY);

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

                                            UIReplaysEditorUtils.animationToBoneKeyframes(this.keyframeEditor, poseModelForm, entity, current, animationKey, onlyKeyframes, length, step);
                                        },
                                    poseModelForm, sheet), 200, 197
                                );
                            }
                        });
                    }

                    List<String> controllers = ModelIKRuntime.getControllers(ModelFormRenderer.getModel(modelForm));
                    if (!controllers.isEmpty())
                    {
                        menu.action(Icons.CLOSE, UIKeys.FILM_REPLAY_CONTEXT_CLEAR_IK, () ->
                        {
                            UIReplaysEditorUtils.clearIKTracks(this.replay, modelForm);
                            this.updateChannelsList();
                        });
                    }
                }
            });

            /* Every non-empty section becomes a collapsible group; the collapsed
             * state is remembered (session-only) under the section's id */
            for (Map.Entry<TimelineSection, List<UIKeyframeSheet>> entry : sections.entrySet())
            {
                if (entry.getValue().isEmpty())
                {
                    continue;
                }

                TimelineSection section = entry.getKey();
                UIKeyframeGroup group = new UIKeyframeGroup(section.label, section.color);

                group.collapsed = false;
                group.rememberAs("replay_timeline_" + section.id);

                for (UIKeyframeSheet sheet : entry.getValue())
                {
                    group.add(sheet);
                }

                this.keyframeEditor.view.addElement(group);
            }

            this.add(this.keyframeEditor);
            /* Actions toggle on top so it overlays the track names column. */
            this.bringBarToFront();
            this.updateTimelineModeVisibility();
        }

        this.resize();

        if (this.keyframeEditor != null && lastEditor == null)
        {
            this.keyframeEditor.view.resetView();
        }
    }

    /**
     * Offer every property the replay could animate but doesn't yet; picking
     * one attaches a keyframe track (seeded at the playhead so nothing visibly
     * changes) and its row appears on the timeline.
     */
    private void openAddTrackOverlay()
    {
        if (this.replay == null)
        {
            return;
        }

        List<UIReplaysEditorUtils.TrackCandidate> candidates = UIReplaysEditorUtils.collectReplayTrackCandidates(this.replay);

        candidates.removeIf(UIReplaysEditorUtils.TrackCandidate::hasTrack);

        if (candidates.isEmpty())
        {
            return;
        }

        Map<String, UIReplaysEditorUtils.TrackCandidate> byId = new HashMap<>();

        for (UIReplaysEditorUtils.TrackCandidate candidate : candidates)
        {
            byId.put(candidate.id, candidate);
        }

        UIListOverlayPanel overlay = new UIListOverlayPanel(UIKeys.FILM_PROPERTY_TRACK_ADD, (id) ->
        {
            UIReplaysEditorUtils.TrackCandidate candidate = byId.get(id);

            if (candidate != null)
            {
                UIFieldBinding.attachTrack(this.filmPanel, candidate.resolve.get(), candidate.seed);
                this.updateChannelsList();
            }
        });

        overlay.addValues(byId.keySet());
        overlay.list.list.sort();

        UIOverlay.addOverlay(this.getContext(), overlay);
    }

    private void collectCuratedSheets(List<UIKeyframeSheet> sheets)
    {
        for (String key : ReplayProperties.CURATED_PROPERTIES)
        {
            BaseValue value = this.replay.props.get(key);

            if (value instanceof BaseKeyframeFactoryValue<?> property && property.hasTrack())
            {
                sheets.add(new UIKeyframeSheet(key, IKey.constant(key), getColor(key), false, property.getTrack(), property).icon(ICONS.get(key)));
            }
        }
    }

    /** The replay-level display properties (name tag, shadow) that have tracks. */
    private void collectDisplaySheets(List<UIKeyframeSheet> sheets)
    {
        for (BaseKeyframeFactoryValue<?> property : this.replay.getDisplayProperties())
        {
            if (property.hasTrack())
            {
                String key = property.getId();

                sheets.add(new UIKeyframeSheet(key, IKey.constant(key), getColor(key), false, property.getTrack(), property).icon(ICONS.get(key)));
            }
        }
    }

    private void collectFormPropertySheets(List<UIKeyframeSheet> sheets)
    {
        this.collectFormSheets(sheets, this.replay.form.get());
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

            if (value instanceof BaseKeyframeFactoryValue<?> property && property.hasTrack())
            {
                String key = FormUtils.getPropertyPath(property);
                UIKeyframeSheet sheet = new UIKeyframeSheet(key, IKey.constant(form.getTrackName(key)), getColor(key), false, property.getTrack(), property);

                formSheets.add(sheet.icon(getIcon(key)));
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
        this.collectIKSheets(sheets, this.replay.form.get());
    }

    private void collectIKSheets(List<UIKeyframeSheet> sheets, Form form)
    {
        if (form == null)
        {
            return;
        }

        if (form instanceof ModelForm modelForm)
        {
            UIReplaysEditorUtils.addIKControlSheet(modelForm, sheets);
            UIReplaysEditorUtils.addIKTargetSheets(modelForm, sheets);
            UIReplaysEditorUtils.addPoleTargetSheets(modelForm, sheets);
        }

        for (BodyPart part : form.parts.getAllTyped())
        {
            this.collectIKSheets(sheets, part.getForm());
        }
    }

    /** Physics tracks live in their own category; like IK they are not form properties, so collect them by walking the form tree. */
    private void collectPhysicsSheets(List<UIKeyframeSheet> sheets)
    {
        this.collectPhysicsSheets(sheets, this.replay.form.get());
    }

    private void collectPhysicsSheets(List<UIKeyframeSheet> sheets, Form form)
    {
        if (form == null)
        {
            return;
        }

        if (form instanceof ModelForm modelForm)
        {
            UIReplaysEditorUtils.addPhysicsControlSheet(modelForm, sheets);
            UIReplaysEditorUtils.addWindControlSheet(modelForm, sheets);
            UIReplaysEditorUtils.addPhysicsTargetSheets(modelForm, sheets);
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
            UIReplaysEditorUtils.addMaterialTextureSheets(modelForm, materialSheets);
            orderedFormSheets.addAll(materialSheets);

            List<UIKeyframeSheet> boneSheets = new ArrayList<>();
            Map<String, Integer> depthBySheetId = new HashMap<>();
            UIReplaysEditorUtils.addBoneTrackSheets(modelForm, boneSheets, depthBySheetId);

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

    /**
     * Re-applies keyframe parameters panel position (e.g. after layout lock
     * toggle).
     */
    public void refreshEditPanelOffset()
    {
        if (this.keyframeEditor != null)
        {
            this.keyframeEditor.refreshEditPanelOffset();
        }

        if (this.replaysList != null)
        {
            this.replaysList.refreshEditPanelOffset();
        }

        if (this.replayProperties != null)
        {
            this.replayProperties.refreshEditPanelOffset();
        }
    }

    public void setTimelineVisible(boolean visible)
    {
        this.timelineVisible = visible;
        this.updateTimelineModeVisibility();
    }

    public void setPropertiesVisible(boolean visible)
    {
        this.propertiesVisible = visible;
        this.updateTimelineModeVisibility();
    }

    /** The action-clips timeline shares this editor's timeline area; the actions toggle switches to it. */
    public void attachActionTimeline(UIClipsPanel actionTimeline)
    {
        this.actionTimeline = actionTimeline;
        actionTimeline.relative(this).x(BAR_WIDTH).y(0).w(1F, -BAR_WIDTH).h(1F);
        this.add(actionTimeline);
        this.bringBarToFront();
        this.updateTimelineModeVisibility();
    }

    public boolean isActionsMode()
    {
        return this.actionsMode;
    }

    private void toggleActionsMode()
    {
        this.setActionsMode(!this.actionsMode);
    }

    public void setActionsMode(boolean actionsMode)
    {
        if (this.actionsMode == actionsMode)
        {
            return;
        }

        this.actionsMode = actionsMode;
        this.updateTimelineModeVisibility();
    }

    /**
     * Show either the keyframe timeline or the action-clips timeline in the same area;
     * their parameters share editArea, so only the active mode's panel is shown.
     */
    private void updateTimelineModeVisibility()
    {
        boolean keyframes = !this.actionsMode;

        if (this.keyframeEditor != null)
        {
            this.keyframeEditor.setTimelineVisible(this.timelineVisible && keyframes);
            this.keyframeEditor.setPropertiesVisible(this.propertiesVisible && keyframes);
        }

        if (this.actionTimeline != null)
        {
            this.actionTimeline.setVisible((this.timelineVisible || this.propertiesVisible) && this.actionsMode);
            this.actionTimeline.setTimelineVisible(this.timelineVisible && this.actionsMode);
            this.actionTimeline.setPropertiesVisible(this.propertiesVisible && this.actionsMode);
        }
    }

    /** Keep the actions toggle above the timelines. */
    private void bringBarToFront()
    {
        this.remove(this.actionsBackdrop);

        if (this.actionsToggle.getParent() != null)
        {
            this.actionsToggle.removeFromParent();
        }

        this.add(this.actionsBackdrop, this.actionsToggle);
    }

    /** Pin the actions toggle to the bottom of the left strip. */
    private void layoutBottomToggles()
    {
        this.actionsToggle.relative(this).x(0).y(1F, -20).wh(BAR_WIDTH, 20);
    }

    public void pickForm(Form form, String bone)
    {
        this.pickFormBone(form, bone, false);
    }

    /**
     * Picking a model bone in the viewport is a pose edit; leave actions mode and
     * unfold the Pose section so the picked bone's row is actually on screen.
     */
    private void pickFormBone(Form form, String bone, boolean insert)
    {
        if (form instanceof ModelForm modelForm && bone != null && !bone.isEmpty())
        {
            this.setActionsMode(false);

            /* Tracks are opt-in: an insert-click on a bone without one attaches
             * it (seeded at the playhead), making the bone's row appear */
            if (insert)
            {
                ValuePoseTransform property = modelForm.pose.getBone(bone);

                if (property == null || !property.hasTrack())
                {
                    UIFieldBinding.attachTrack(this.filmPanel, modelForm.pose.getOrCreateBone(bone));
                    this.updateChannelsList();
                }
            }

            this.revealBoneSheet(modelForm, bone);
        }

        UIReplaysEditorUtils.pickForm(this.keyframeEditor, this.filmPanel, form, bone, insert);
    }

    /** Expand the section holding the given bone's track so the pick has a visible row to land on. */
    private void revealBoneSheet(ModelForm modelForm, String bone)
    {
        ValuePoseTransform property = modelForm.pose.getBone(bone);

        if (property == null || this.keyframeEditor == null)
        {
            return;
        }

        for (UIKeyframeSheet sheet : this.keyframeEditor.view.getGraph().getSheets())
        {
            if (sheet.property == property)
            {
                this.keyframeEditor.view.getDopeSheet().reveal(sheet);

                break;
            }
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
                if (!this.isVisible())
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

            if (blockHitResult.getType() != HitResult.Type.MISS)
            {
                Vector3d vec = new Vector3d(blockHitResult.getPos().x, blockHitResult.getPos().y, blockHitResult.getPos().z);

                if (Window.isShiftPressed())
                {
                    vec = new Vector3d(Math.floor(vec.x) + 0.5D, Math.round(vec.y), Math.floor(vec.z) + 0.5D);
                }

                final Vector3d finalVec = vec;

                context.replaceContextMenu(menu ->
                {
                    float pitch = 0F;
                    float yaw = MathUtils.toDeg(camera.rotation.y);

                    menu.action(Icons.ADD, UIKeys.FILM_REPLAY_CONTEXT_ADD, () -> this.replaysList.replays.addReplay(finalVec, pitch, yaw));
                    menu.action(Icons.POINTER, UIKeys.FILM_REPLAY_CONTEXT_MOVE_HERE, () -> this.moveReplay(finalVec.x, finalVec.y, finalVec.z));
                });

                return true;
            }
        }

        return false;
    }

    public void releaseViewport(UIContext context, boolean dragged)
    {
        Pair<Form, String> pending = this.pendingPick;

        this.pendingPick = null;

        if (pending == null || dragged || context.mouseButton != 0)
        {
            return;
        }

        if (!this.isVisible())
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
        /* Hide the actions toggle while the "edit track" overlay is open */
        boolean notEditing = this.keyframeEditor == null || !this.keyframeEditor.view.isEditing();

        this.actionsToggle.setVisible(this.timelineVisible && notEditing);

        UIReplaysEditorUtils.configureFilmHotkeyDrag(this.filmPanel, context);

        super.render(context);
    }

    @Override
    public void resize()
    {
        super.resize();

        this.layoutBottomToggles();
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
