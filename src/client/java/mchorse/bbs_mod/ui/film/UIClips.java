package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.clips.ClipFactoryData;
import mchorse.bbs_mod.camera.clips.overwrite.MovementClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.window.BBSInput;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.clips.renderer.IUIClipRenderer;
import mchorse.bbs_mod.ui.film.clips.renderer.UIClipRenderers;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.context.UISimpleBarContextMenu;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Scale;
import mchorse.bbs_mod.ui.utils.Scroll;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.TimelineSnap;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.context.UICrudContextMenu;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.presets.UICopyPasteController;
import mchorse.bbs_mod.ui.utils.presets.UIPresetContextMenu;
import mchorse.bbs_mod.ui.utils.renderers.TimelineRulerRenderer;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.clips.Envelope;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.factory.IFactory;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.presets.PresetManager;
import org.joml.Vector3i;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

public class UIClips extends UIElement
{
    public static final IKey KEYS_CATEGORY = UIKeys.CAMERA_EDITOR_KEYS_CLIPS_TITLE;

    private static final int MARGIN = 10;
    private static final int LAYER_HEIGHT_MIN = 12;
    private static final int LAYER_HEIGHT_MAX = 48;
    private static final int MIN_LAYERS = 20;
    private static final int LAYER_HEADROOM = 5;
    private static final int FADE_HANDLE = 4;
    private static final int SNAP_THRESHOLD = 10;
    private static final int REPLAY_LINKS_GROUP = 1;

    private static final Area CLIP_AREA = new Area();

    /* Main objects */
    private IUIClipsDelegate delegate;
    private Clips clips;
    private IFactory<Clip, ClipFactoryData> factory;

    /* Navigation */
    public Scale scale = new Scale(this.area, ScrollDirection.HORIZONTAL);
    public Scroll vertical = new Scroll(new Area());

    private boolean canGrab;
    private boolean grabbing;
    private boolean scrubbing;
    private boolean scrolling;
    private boolean zoomScrolling;
    private int lastX;
    private int lastY;
    private int initialX;
    private int initialY;
    private int grabMode;

    /* Looping */
    public int loopMin = 0;
    public int loopMax = 0;
    private int selectingLoop = -1;

    /* Selection */
    private boolean selecting;
    private List<Integer> selection = new ArrayList<>();
    private List<Integer> selectionBase = new ArrayList<>();

    private Vector3i addPreview;
    private int layers;
    private boolean centerScrollOnRender;

    private UIClipRenderers renderers = new UIClipRenderers();

    private List<Clip> grabbedClips = Collections.emptyList();
    private List<Clip> otherClips = Collections.emptyList();
    private Set<Integer> snappingPoints = new HashSet<>();
    private List<Vector3i> grabbedData = new ArrayList<>();

    /* Scaling */
    private boolean scaling;
    private int scalingAnchor;
    private double scalingTick;
    private float scaleFactor = 1F;
    private List<Clip> scaledClips = Collections.emptyList();
    private List<Vector3i> scaledData = new ArrayList<>();

    private UICopyPasteController copyPasteController;

    private int layerHeight = 20;

    private Supplier<Integer> duration;
    private final UITimelineMarkers markers = new UITimelineMarkers(() -> this.delegate == null ? null : this.delegate.getFilm(), this.scale);

    public static void renderCursor(UIContext context, String label, Area area, int x)
    {
        /* Draw the marker */
        FontRenderer font = context.batcher.getFont();
        int width = font.getWidth(label) + 3;
        int color = BBSSettings.primaryColor.get();

        context.batcher.box(x, area.y, x + 1, area.ey(), color | Colors.A100);

        /* Move the tick line left, so it won't overflow the timeline */
        if (x + 1 + width > area.ex())
        {
            x -= width + 1;
        }

        /* Draw the tick label */
        context.batcher.textCard(label, x + 3, area.ey() - 2 - font.getHeight(), Colors.WHITE, Colors.setA(color, 0.78F), 2);
    }

    public UIClips(IUIClipsDelegate delegate, IFactory<Clip, ClipFactoryData> factory)
    {
        super();

        this.vertical.smoothScrolling(() -> !BBSSettings.scrollingDisableSmoothnessInEditors.get());
        this.vertical.wheelScrollStep(this::getLayerHeight);

        this.copyPasteController = new UICopyPasteController(PresetManager.CLIPS, "_CopyClips")
            .supplier(this::copyClips)
            .consumer(this::pasteClips)
            .canCopy(() -> this.delegate.getClip() != null);

        this.delegate = delegate;
        this.factory = factory;

        this.context((menu) ->
        {
            UIContext context = this.getContext();
            int mouseX = context.mouseX;
            int mouseY = context.mouseY;
            boolean hasSelected = this.delegate.getClip() != null;

            UISimpleBarContextMenu bar = new UISimpleBarContextMenu();

            if (this.fromLayerY(mouseY) >= 0)
            {
                UICrudContextMenu crud = UICrudContextMenu.attach(bar)
                    .add(UIKeys.CAMERA_TIMELINE_CONTEXT_ADD, () -> this.showAdds(mouseX, mouseY));

                if (hasSelected)
                {
                    crud.remove(UIKeys.CAMERA_TIMELINE_CONTEXT_REMOVE_CLIPS, this::removeSelected);
                    menu.action(Icons.CUT, UIKeys.CAMERA_TIMELINE_CONTEXT_CUT, this::cut);
                    menu.action(Icons.MOVE_TO, UIKeys.CAMERA_TIMELINE_CONTEXT_SHIFT, this::shiftToCursor);
                    menu.action(Icons.SHIFT_TO, UIKeys.CAMERA_TIMELINE_CONTEXT_SHIFT_DURATION, this::shiftDurationToCursor);
                }

                menu.action(Icons.EXCHANGE, UIKeys.CAMERA_TIMELINE_CONTEXT_REORGANIZE, () -> this.clips.sortLayers());
            }

            UIPresetContextMenu.attach(bar, this.copyPasteController, mouseX, mouseY)
                .labels(UIKeys.CAMERA_TIMELINE_CONTEXT_COPY, UIKeys.CAMERA_TIMELINE_CONTEXT_PASTE);
            menu.custom(bar);

            this.addReplayLinkActions(menu);
        });

        Supplier<Boolean> canUseKeybinds = () -> !this.scaling && this.delegate.canUseKeybinds();
        Supplier<Boolean> canUseKeybindsSelected = () -> this.delegate.getClip() != null && canUseKeybinds.get();

        this.keys().register(Keys.KEYFRAMES_MAXIMIZE, this::resetView).category(KEYS_CATEGORY);
        this.keys().register(Keys.DESELECT, () -> this.pickClip(null)).category(KEYS_CATEGORY).active(canUseKeybindsSelected);
        /* Scoped to the clips timeline: the dope sheet's own Alt + A adds a keyframe track, and
         * only one element gets to consume a key press, so without the gate whichever of the two
         * the tree walk reaches first would win no matter where the mouse is */
        this.keys().register(Keys.ADD_ON_TOP, this::showAddsOnTop).inside().category(KEYS_CATEGORY).active(canUseKeybindsSelected);
        this.keys().register(Keys.ADD_AT_CURSOR, this::showAddsAtCursor).inside().category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.ADD_AT_TICK, this::showAddsAtTick).inside().category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.COPY, () ->
        {
            if (this.copyPasteController.copy()) UIUtils.playClick();
        }).category(KEYS_CATEGORY).active(canUseKeybindsSelected);
        this.keys().register(Keys.PASTE, () ->
        {
            UIContext context = this.getContext();

            if (this.copyPasteController.paste(context.mouseX, context.mouseY)) UIUtils.playClick();
        }).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.PRESETS, () ->
        {
            UIContext context = this.getContext();

            if (this.copyPasteController.canPreviewPresets())
            {
                this.copyPasteController.openPresets(context, context.mouseX, context.mouseY);
                UIUtils.playClick();
            }
        }).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_CUT, this::cut).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_SCALE_TIME, this::scaleTime).inside().category(KEYS_CATEGORY).active(() -> this.scaling || canUseKeybindsSelected.get());
        this.keys().register(Keys.CLIP_SHIFT, this::shiftToCursor).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_DURATION, this::shiftDurationToCursor).strict().category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.DELETE, this::removeSelected).label(UIKeys.CAMERA_TIMELINE_CONTEXT_REMOVE_CLIPS).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_ENABLE, this::toggleEnabled).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_SELECT_ALL, this::selectAll).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_SELECT_TRACK, this::selectTrack).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_SELECT_TRACK_BEFORE, this::selectTrackBefore).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_SELECT_TRACK_AFTER, this::selectTrackAfter).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_SELECT_AFTER, this::selectAfter).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.CLIP_SELECT_BEFORE, this::selectBefore).category(KEYS_CATEGORY).active(canUseKeybinds);
        this.keys().register(Keys.FADE_IN, () ->
        {
            Clip clip = this.delegate.getClip();
            int tick = Math.max(0, this.delegate.getCursor() - clip.tick.get());

            clip.envelope.fadeIn.set((float) tick);
            this.delegate.fillData();
        }).category(KEYS_CATEGORY).active(canUseKeybindsSelected);
        this.keys().register(Keys.FADE_OUT, () ->
        {
            Clip clip = this.delegate.getClip();
            int tick = Math.max(0, clip.tick.get() + clip.duration.get() - this.delegate.getCursor());

            clip.envelope.fadeOut.set((float) tick);
            this.delegate.fillData();
        }).category(KEYS_CATEGORY).active(canUseKeybindsSelected);
    }

    public UIClipRenderers getRenderers()
    {
        return this.renderers;
    }

    public IFactory<Clip, ClipFactoryData> getFactory()
    {
        return this.factory;
    }

    public UIClips duration(Supplier<Integer> duration)
    {
        this.duration = duration;

        return this;
    }

    /** Total duration of the timeline in ticks, driving the ruler and out-of-range shading. */
    public int getDuration()
    {
        if (this.duration != null)
        {
            return this.duration.get();
        }

        return this.clips == null ? 0 : this.clips.calculateDuration();
    }

    public String getClipDisplayName(Clip clip)
    {
        if (!clip.title.get().isEmpty()) return clip.title.get();

        return this.renderers.get(clip).getDefaultLabel(this, clip);
    }

    /* Tools */

    private void showAdds(int mouseX, int mouseY)
    {
        UIContext context = this.getContext();

        context.replaceContextMenu((add) ->
        {
            add.action(Icons.CURSOR, UIKeys.CAMERA_TIMELINE_CONTEXT_ADD_AT_CURSOR, () -> this.showAddsAtCursor(context, mouseX, mouseY));
            add.action(Icons.SHIFT_TO, UIKeys.CAMERA_TIMELINE_CONTEXT_ADD_AT_TICK, () -> this.showAddsAtTick(context, mouseX, mouseY));

            if (this.delegate.getClip() != null)
            {
                add.action(Icons.UPLOAD, UIKeys.CAMERA_TIMELINE_CONTEXT_ADD_ON_TOP, this::showAddsOnTop);
            }

            if (this.factory.getKeys().contains(Link.bbs("movement")))
            {
                add.action(Icons.EDITOR, UIKeys.CAMERA_TIMELINE_CONTEXT_FROM_PLAYER_RECORDING, () -> this.fromReplay(mouseX, mouseY));
            }
        });
    }

    private void showAddsAtCursor()
    {
        UIContext context = this.getContext();

        this.showAddsAtCursor(context, context.mouseX, context.mouseY);
    }

    private void showAddsAtCursor(UIContext context, int mouseX, int mouseY)
    {
        this.showAddClips(context, this.checkSize(this.fromGraphX(mouseX), this.fromLayerY(mouseY), BBSSettings.getDefaultDuration()));
    }

    private void showAddsAtTick()
    {
        UIContext context = this.getContext();

        this.showAddsAtTick(context, context.mouseX, context.mouseY);
    }

    private void showAddsAtTick(UIContext context, int mouseX, int mouseY)
    {
        this.showAddClips(context, this.checkSize(this.delegate.getCursor(), this.fromLayerY(mouseY), BBSSettings.getDefaultDuration()));
    }

    private void showAddsOnTop()
    {
        Clip clip = this.delegate.getClip();
        UIContext context = this.getContext();

        this.showAddClips(context, this.checkSize(clip.tick.get(), clip.layer.get() + 1, clip.duration.get()));
    }

    private Vector3i checkSize(int tick, int layer, int duration)
    {
        for (Clip clip : this.clips.get())
        {
            if (clip.layer.get() == layer)
            {
                int l1 = clip.tick.get();
                int r1 = l1 + clip.duration.get();
                int l2 = tick;
                int r2 = l2 + duration;

                if (clip.isInside(tick, duration))
                {
                    if (l1 < r2 && r2 <= r1)
                    {
                        int diff = r2 - l1;

                        duration -= diff;
                    }
                    else if (l2 < r1 && r1 <= r2)
                    {
                        int diff = r1 - l2;

                        tick = r1;
                        duration -= diff;
                    }
                }
            }
        }

        if (duration <= 0)
        {
            return null;
        }

        return new Vector3i(tick, layer, duration);
    }

    private void showAddClips(UIContext context, Vector3i preview)
    {
        if (preview == null)
        {
            this.addPreview = null;

            this.getContext().notifyError(UIKeys.CAMERA_TIMELINE_CANT_FIT_NOTIFICATION);

            return;
        }

        context.replaceContextMenu((add) ->
        {
            add.autoKeys(UIKeys.CAMERA_TIMELINE_KEYS_CLIPS);

            for (Link type : this.factory.getKeys())
            {
                IKey typeKey = UIKeys.CAMERA_TIMELINE_CONTEXT_ADD_CLIP_TYPE.format(UIKeys.C_CLIP.get(type));
                ClipFactoryData data = this.factory.getData(type);

                add.action(data.icon, typeKey, data.color, () -> this.addClip(type, preview.x, preview.y, preview.z));
            }

            add.onClose((m) -> this.addPreview = null);
        });

        this.addPreview = preview;
    }

    private void addClip(Link type, int tick, int layer, int duration)
    {
        Clip clip = this.factory.create(type);

        if (clip instanceof CameraClip)
        {
            ((CameraClip) clip).fromCamera(this.delegate.getCamera());

            /* The camera is world space, while camera clips store positions
             * relative to the film's relative coordinates */
            Film film = this.delegate.getFilm();

            if (film != null)
            {
                Point relative = film.relativeCoordinates.get();

                clip.shift(-relative.x, -relative.y, -relative.z);
            }
        }

        this.addClip(clip, tick, layer, duration);
    }

    /**
     * Add a new clip of given type at mouse coordinates.
     */
    private void addClip(Clip clip, int tick, int layer, int duration)
    {
        clip.layer.set(layer);
        clip.tick.set(tick);
        clip.duration.set(duration);

        this.clips.addClip(clip);
        this.pickClip(clip);
    }

    private MapType copyClips()
    {
        MapType data = new MapType();
        ListType clips = new ListType();

        data.put("clips", clips);

        for (Clip clip : this.getClipsFromSelection())
        {
            clips.add(this.factory.toData(clip));
        }

        return data;
    }

    private void pasteClips(MapType data, int mouseX, int mouseY)
    {
        this.pasteClips(data, this.fromGraphX(mouseX));
    }

    /**
     * Paste given clip data to timeline.
     */
    private void pasteClips(MapType data, int tick)
    {
        this.clearSelection();

        ListType clipsList = data.getList("clips");
        List<Clip> newClips = new ArrayList<>();
        int min = Integer.MAX_VALUE;

        try
        {
            for (BaseType type : clipsList)
            {
                MapType typeMap = type.asMap();
                Clip clip = this.factory.fromData(typeMap);

                min = Math.min(min, clip.tick.get());

                newClips.add(clip);
            }

            for (Clip clip : newClips)
            {
                clip.tick.set(tick + (clip.tick.get() - min));
                clip.layer.set(this.clips.findFreeLayer(clip));
                this.clips.addClip(clip);
                this.addSelected(clip);
            }

            this.pickLastSelectedClip();
        }
        catch (Exception e)
        {
            e.printStackTrace();

            this.getContext().notifyError(UIKeys.CAMERA_TIMELINE_INCOMPATIBLE_PASTE);
        }
    }

    /**
     * Breakdown currently selected clip into two.
     */
    private void cut()
    {
        List<Clip> selectedClips = this.isSelecting() ? this.getClipsFromSelection() : new ArrayList<>(this.clips.get());
        Clip original = this.delegate.getClip();
        int offset = this.delegate.getCursor();

        this.clips.preNotify();

        for (Clip clip : selectedClips)
        {
            if (!clip.isInside(offset))
            {
                continue;
            }

            Clip copy = clip.breakDown(offset - clip.tick.get());

            if (copy != null)
            {
                clip.duration.set(clip.duration.get() - copy.duration.get());
                copy.tick.set(copy.tick.get() + clip.duration.get());
                this.clips.addClip(copy);
                this.addSelected(copy);
                this.inheritReplayLinks(clip, copy);
            }
        }

        this.clips.postNotify();

        this.addSelected(original);
    }

    private void addReplayLinkActions(ContextMenuManager menu)
    {
        Film film = this.delegate.getFilm();

        if (film == null || this.clips != film.camera)
        {
            return;
        }

        List<Replay> replays = this.delegate.getSelectedReplays();
        List<Clip> clips = this.getClipsFromSelection();

        if (!replays.isEmpty() && !clips.isEmpty())
        {
            menu.action(Icons.LINK, UIKeys.CAMERA_TIMELINE_CONTEXT_LINK_REPLAYS, () -> replays.forEach((replay) -> replay.showInCameraClips(clips))).group(REPLAY_LINKS_GROUP);
        }

        if (replays.stream().anyMatch((replay) -> clips.stream().anyMatch(replay::isShownInCameraClip)))
        {
            menu.action(Icons.TRASH, UIKeys.CAMERA_TIMELINE_CONTEXT_UNLINK_REPLAYS, () -> replays.forEach((replay) -> replay.hideFromCameraClips(clips))).group(REPLAY_LINKS_GROUP);
        }
    }

    private void inheritReplayLinks(Clip original, Clip part)
    {
        Film film = this.delegate.getFilm();

        if (film != null && this.clips == film.camera)
        {
            for (Replay replay : film.replays.getList())
            {
                replay.inheritCameraClip(original, part);
            }
        }
    }

    private void fromReplay(int mouseX, int mouseY)
    {
        Film film = this.delegate.getFilm();

        this.getContext().replaceContextMenu((menu) ->
        {
            for (Replay replay : film.replays.getList())
            {
                Form form = replay.form.get();

                menu.action(Icons.EDITOR, IKey.constant(form == null ? "-" : form.getFormIdOrName()), () ->
                {
                    MovementClip clip = new MovementClip();

                    /* Bake the replay's recorded motion into the camera clip's
                     * channels (yaw offset by 180 so the camera faces the same
                     * way the recording did) */
                    this.bakeChannel(clip.x, replay.props.x, 0D);
                    this.bakeChannel(clip.y, replay.props.y, 0D);
                    this.bakeChannel(clip.z, replay.props.z, 0D);
                    this.bakeChannel(clip.yaw, replay.props.headYaw, 180D);
                    this.bakeChannel(clip.pitch, replay.props.pitch, 0D);
                    clip.fov.set(50D);

                    this.addClip(clip, this.fromGraphX(mouseX), this.fromLayerY(mouseY), this.replayMotionLength(replay));
                });
            }
        });
    }

    /**
     * Bake a replay coordinate channel into a movement clip channel (same value
     * type, so the whole track copies verbatim), applying a constant offset.
     */
    private void bakeChannel(ValueDouble target, ValueDouble source, double offset)
    {
        if (source.isAnimated())
        {
            KeyframeChannel<Double> track = target.createTrack();

            track.copyKeyframes(source.getTrack());

            if (offset != 0D)
            {
                for (Keyframe<Double> keyframe : track.getKeyframes())
                {
                    keyframe.setValue(keyframe.getValue() + offset);
                }
            }
        }
        else
        {
            target.set(source.get() + offset);
        }
    }

    /**
     * The length (in ticks) of a replay's recorded position/rotation, used as
     * the created camera clip's duration.
     */
    private int replayMotionLength(Replay replay)
    {
        float length = 0F;

        for (ValueDouble property : new ValueDouble[] {replay.props.x, replay.props.y, replay.props.z, replay.props.headYaw, replay.props.pitch})
        {
            if (property.isAnimated())
            {
                for (Keyframe<Double> keyframe : property.getTrack().getKeyframes())
                {
                    length = Math.max(length, keyframe.getTick());
                }
            }
        }

        return length > 0F ? (int) length : BBSSettings.getDefaultDuration();
    }

    /**
     * Move clips to cursor.
     */
    private void shiftToCursor()
    {
        List<Clip> clips = this.getClipsFromSelection();

        if (clips.isEmpty())
        {
            return;
        }

        int min = Integer.MAX_VALUE;

        for (Clip clip : clips)
        {
            min = Math.min(min, clip.tick.get());
        }

        int diff = this.delegate.getCursor() - min;

        for (Clip clip : clips)
        {
            clip.tick.set(clip.tick.get() + diff);
        }

        this.delegate.fillData();
    }

    /**
     * Move duration of currently selected clip(s) to cursor.
     */
    private void shiftDurationToCursor()
    {
        List<Clip> clips = this.getClipsFromSelection();

        if (clips.isEmpty())
        {
            return;
        }

        for (Clip clip : clips)
        {
            int offset = clip.tick.get();

            if (this.delegate.getCursor() > offset)
            {
                clip.duration.set(this.delegate.getCursor() - offset);
            }
            else if (this.delegate.getCursor() < offset + clip.duration.get())
            {
                clip.tick.set(this.delegate.getCursor());
                clip.duration.set(clip.duration.get() + offset - this.delegate.getCursor());
            }
        }

        this.delegate.fillData();
    }

    private void scaleTime()
    {
        if (this.scaling)
        {
            this.scaling = false;

            return;
        }

        List<Clip> clips = this.getClipsFromSelection();

        if (clips.isEmpty())
        {
            return;
        }

        this.scaling = true;
        this.scaleFactor = 1F;
        this.scaledClips = clips;
        this.scaledData.clear();
        this.scalingAnchor = Integer.MAX_VALUE;
        this.scalingTick = this.scale.from(this.getContext().mouseX);

        for (Clip clip : clips)
        {
            this.scaledData.add(new Vector3i(clip.tick.get(), clip.layer.get(), clip.duration.get()));
            this.scalingAnchor = Math.min(this.scalingAnchor, clip.tick.get());
        }
    }

    private void cancelScaling()
    {
        this.scaling = false;

        for (int i = 0; i < this.scaledClips.size(); i++)
        {
            Clip clip = this.scaledClips.get(i);
            Vector3i data = this.scaledData.get(i);

            clip.tick.set(data.x());
            clip.duration.set(data.z());
        }

        this.delegate.fillData();
    }

    private void applyScaling(int mouseX)
    {
        double span = this.scalingTick - this.scalingAnchor;

        if (Math.abs(span) < 0.0001D)
        {
            return;
        }

        float ratio = (float) Math.max(0D, (this.scale.from(mouseX) - this.scalingAnchor) / span);

        if (ratio == this.scaleFactor)
        {
            return;
        }

        this.scaleFactor = ratio;

        for (int i = 0; i < this.scaledClips.size(); i++)
        {
            Clip clip = this.scaledClips.get(i);
            Vector3i data = this.scaledData.get(i);
            int start = this.scalingAnchor + Math.round((data.x() - this.scalingAnchor) * ratio);
            int end = this.scalingAnchor + Math.round((data.x() + data.z() - this.scalingAnchor) * ratio);

            clip.tick.set(start);
            clip.duration.set(Math.max(1, end - start));
        }

        this.delegate.fillData();
    }

    private int getScaledSpan()
    {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;

        for (Clip clip : this.scaledClips)
        {
            min = Math.min(min, clip.tick.get());
            max = Math.max(max, clip.tick.get() + clip.duration.get());
        }

        return max - min;
    }

    /**
     * Remove currently selected camera clip(s) from the camera work.
     */
    private void removeSelected()
    {
        List<Clip> selectedClips = this.getClipsFromSelection();

        if (selectedClips.isEmpty())
        {
            return;
        }

        for (Clip clip : selectedClips)
        {
            this.clips.remove(clip);
        }

        this.pickClip(null);
    }

    /**
     * Toggle enabled option of all selected clips
     */
    private void toggleEnabled()
    {
        List<Clip> clips = this.getClipsFromSelection();

        if (clips.isEmpty())
        {
            return;
        }

        for (Clip clip : clips)
        {
            clip.enabled.set(!clip.enabled.get());
        }

        this.delegate.fillData();
    }

    private void selectBefore()
    {
        int i = 0;

        this.clearSelection();

        for (Clip clip : this.clips.get())
        {
            if (clip.tick.get() < this.delegate.getCursor())
            {
                this.selection.add(i);
            }

            i += 1;
        }

        this.delegate.pickClip(this.selection.isEmpty() ? null : this.clips.get(this.selection.get(0)));
    }

    private void selectAll()
    {
        this.clearSelection();

        for (Clip clip : this.clips.get())
        {
            this.addSelected(clip);
        }

        this.pickLastSelectedClip();
    }

    private void selectTrack()
    {
        Clip clip = this.delegate.getClip();
        int layer = this.fromLayerY(this.getContext().mouseY);

        if (layer < 0 && clip != null)
        {
            layer = clip.layer.get();
        }

        if (layer < 0)
        {
            return;
        }

        this.clearSelection();

        for (Clip c : this.clips.get())
        {
            if (c.layer.get() == layer)
            {
                this.addSelected(c);
            }
        }

        this.pickLastSelectedClip();
    }

    /**
     * Like {@link #selectBefore()} but only clips on the layer under the mouse (same rules as {@link #selectTrack()}).
     */
    private void selectTrackBefore()
    {
        Clip clip = this.delegate.getClip();
        int layer = this.fromLayerY(this.getContext().mouseY);

        if (layer < 0 && clip != null)
        {
            layer = clip.layer.get();
        }

        if (layer < 0)
        {
            return;
        }

        int cursor = this.delegate.getCursor();
        int i = 0;

        this.clearSelection();

        for (Clip c : this.clips.get())
        {
            if (c.layer.get() == layer && c.tick.get() < cursor)
            {
                this.selection.add(i);
            }

            i += 1;
        }

        this.delegate.pickClip(this.selection.isEmpty() ? null : this.clips.get(this.selection.get(0)));
    }

    /**
     * Like {@link #selectAfter()} but only clips on the layer under the mouse (same rules as {@link #selectTrack()}).
     */
    private void selectTrackAfter()
    {
        Clip clip = this.delegate.getClip();
        int layer = this.fromLayerY(this.getContext().mouseY);

        if (layer < 0 && clip != null)
        {
            layer = clip.layer.get();
        }

        if (layer < 0)
        {
            return;
        }

        int cursor = this.delegate.getCursor();
        int i = 0;

        this.clearSelection();

        for (Clip c : this.clips.get())
        {
            if (c.layer.get() == layer && c.tick.get() + c.duration.get() > cursor)
            {
                this.selection.add(i);
            }

            i += 1;
        }

        this.delegate.pickClip(this.selection.isEmpty() ? null : this.clips.get(this.selection.get(0)));
    }

    private void selectAfter()
    {
        int i = 0;

        this.clearSelection();

        for (Clip clip : this.clips.get())
        {
            if (clip.tick.get() + clip.duration.get() > this.delegate.getCursor())
            {
                this.selection.add(i);
            }

            i += 1;
        }

        this.delegate.pickClip(this.selection.isEmpty() ? null : this.clips.get(this.selection.get(0)));
    }

    /* Selection */

    private boolean isSelecting()
    {
        return !this.selection.isEmpty();
    }

    public List<Integer> getSelection()
    {
        return Collections.unmodifiableList(this.selection);
    }

    public List<Clip> getClipsFromSelection()
    {
        List<Clip> clips = new ArrayList<>();

        for (int index : this.selection)
        {
            Clip clip = this.clips.get(index);

            if (clip != null)
            {
                clips.add(clip);
            }
        }

        return clips;
    }

    public Clip getLastSelectedClip()
    {
        if (!this.isSelecting())
        {
            return null;
        }

        return this.clips.get(this.selection.get(this.selection.size() - 1));
    }

    public void setSelection(List<Integer> selection)
    {
        this.clearSelection();
        this.selection.addAll(selection);
    }

    public void clearSelection()
    {
        this.selection.clear();
    }

    public void pickClip(Clip clip)
    {
        this.setSelected(clip);
        this.delegate.pickClip(clip);
    }

    private void pickLastSelectedClip()
    {
        this.delegate.pickClip(this.getLastSelectedClip());
    }

    public void setSelected(Clip clip)
    {
        this.clearSelection();
        this.addSelected(clip);
    }

    public void addSelected(Clip clip)
    {
        int index = this.clips.getIndex(clip);

        if (index >= 0)
        {
            this.selection.remove((Integer) index);
            this.selection.add(index);
        }
    }

    public boolean hasSelected(int clip)
    {
        return this.selection.contains(clip);
    }

    /* Getters and setters */

    public Clips getClips()
    {
        return this.clips;
    }

    public void setClips(Clips clips)
    {
        this.clips = clips;
        this.addPreview = null;
        this.scaling = false;

        this.centerScrollOnRender = true;
        this.clearSelection();

        this.resetView();
    }

    private void centerScroll()
    {
        if (this.clips == null)
        {
            return;
        }

        List<Clip> list = this.clips.get();

        if (list.isEmpty())
        {
            this.vertical.scrollToEnd();
            this.vertical.updateTarget();

            return;
        }

        int minLayer = Integer.MAX_VALUE;
        int maxLayer = 0;

        for (Clip clip : list)
        {
            int layer = clip.layer.get();

            minLayer = Math.min(minLayer, layer);
            maxLayer = Math.max(maxLayer, layer);
        }

        /* The on-screen Y of layer L is (bottom - (L+1)*h + scrollSize - viewportH
         * - scroll); putting the occupied band [minLayer, maxLayer] centre at the
         * viewport centre resolves to this scroll value (setScroll clamps it). */
        double scroll = this.vertical.scrollSize - (this.vertical.area.h + this.getLayerHeight() * (minLayer + maxLayer + 1)) / 2.0;

        this.vertical.setScroll(scroll);
        this.vertical.updateTarget();
    }

    private void resetView()
    {
        this.scale.anchor(0F);

        if (clips != null)
        {
            int duration = this.getDuration();

            if (duration > 0)
            {
                this.scale.view(0, duration);
            }
            else
            {
                this.scale.set(0, 1);
            }
        }
    }

    public int fromLayerY(int mouseY)
    {
        int bottom = this.area.ey() - MARGIN;

        if (mouseY > bottom)
        {
            return -1;
        }

        mouseY -= this.getScroll();

        return (bottom - mouseY) / this.getLayerHeight();
    }

    public int toLayerY(int layer)
    {
        int h = this.getLayerHeight();

        return this.area.ey() - MARGIN - (layer + 1) * h + this.getScroll();
    }

    private int getScroll()
    {
        if (this.vertical.scrollSize < this.vertical.area.h)
        {
            return 0;
        }

        return this.vertical.scrollSize - this.vertical.area.h - (int) this.vertical.getScroll();
    }

    private int getLayerHeight()
    {
        return this.layerHeight;
    }

    public void updateLayers()
    {
        int top = 0;
        if (this.clips != null)
        {
            for (Clip clip : this.clips.get())
            {
                top = Math.max(top, clip.layer.get() + 1);
            }
        }
        this.layers = Math.max(MIN_LAYERS, top + LAYER_HEADROOM);
    }

    public int fromGraphX(int mouseX)
    {
        return (int) Math.round(this.scale.from(mouseX));
    }

    public int toGraphX(int value)
    {
        return (int) (this.scale.to(value));
    }

    public void setLoopMin()
    {
        this.loopMin = this.delegate.getCursor();
    }

    public void setLoopMax()
    {
        this.loopMax = this.delegate.getCursor();
    }

    private void verifyLoopMinMax()
    {
        int min = this.loopMin;
        int max = this.loopMax;

        this.loopMin = Math.min(min, max);
        this.loopMax = Math.max(min, max);
    }

    /* Handling user input */

    @Override
    protected void afterResizeApplied()
    {
        super.afterResizeApplied();

        this.vertical.area.copy(this.area);
        this.vertical.area.h -= MARGIN;
    }

    public void updateScrollSize()
    {
        this.updateLayers();

        this.vertical.scrollSize = this.clips == null ? 0 : this.layers * this.getLayerHeight();
        this.vertical.clamp();
    }

    private void setMouse(int x, int y)
    {
        this.lastX = this.initialX = x;
        this.lastY = this.initialY = y;
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (this.area.isInside(context))
        {
            /* A click must hit what is displayed, not a view that is still zooming */
            this.scale.stopZoom();
        }

        if (this.scaling)
        {
            this.scaling = false;

            return true;
        }

        if (this.markers.mouseClicked(context))
        {
            return true;
        }

        if (this.vertical.mouseClicked(context))
        {
            return true;
        }

        if (this.area.isInside(context))
        {
            int mouseX = context.mouseX;
            int mouseY = context.mouseY;
            boolean ctrl = Window.isCtrlPressed();
            boolean shift = Window.isShiftPressed();
            boolean alt = Window.isAltPressed();

            if (context.mouseButton == 0 && this.handleLeftClick(context, mouseX, mouseY, ctrl, shift, alt))
            {
                return true;
            }
            else if (context.mouseButton == 1 && this.handleRightClick(mouseX, mouseY, ctrl, shift, alt))
            {
                return true;
            }
            else if (context.mouseButton == 2 && this.handleMiddleClick(mouseX, mouseY, ctrl, shift, alt))
            {
                return true;
            }
        }

        return super.subMouseClicked(context);
    }

    private boolean handleLeftClick(UIContext context, int mouseX, int mouseY, boolean ctrl, boolean shift, boolean alt)
    {
        int tick = (int) Math.floor(this.scale.from(mouseX));
        int layerIndex = this.fromLayerY(mouseY);
        Clip original = this.delegate.getClip();
        Clip clip = this.clips.getClipAt(tick, layerIndex);

        if (clip != null)
        {
            if (clip != original)
            {
                if (shift || this.selection.contains(this.clips.getIndex(clip)))
                {
                    this.addSelected(clip);

                    Clip last = this.getLastSelectedClip();

                    if (last != original)
                    {
                        this.delegate.pickClip(last);
                    }
                }
                else
                {
                    this.delegate.pickClip(clip);
                    this.setSelected(clip);
                }
            }

            this.grabMode = this.getClipHandle(clip, context, this.getLayerHeight());
            this.canGrab = false;
            this.grabbing = true;
            this.grabbedClips = this.getClipsFromSelection();
            this.otherClips = new ArrayList<>(this.clips.get());
            this.otherClips.removeIf(this.grabbedClips::contains);
            this.snappingPoints.clear();
            this.snappingPoints.add(this.delegate.getCursor());

            if (BBSSettings.editorSnapToMarkers.get())
            {
                /* TODO: generalize this code. Check also other places getMult() */
                int mult = this.scale.getMult() * 2;
                int start = (int) this.scale.getMinValue();
                int end = (int) this.scale.getMaxValue();
                int max = Integer.MAX_VALUE;

                start -= start % mult;
                end -= end % mult;

                start = MathUtils.clamp(start, 0, max);
                end = MathUtils.clamp(end, mult, max);

                for (int j = start; j <= end; j += mult)
                {
                    this.snappingPoints.add(j);
                }
            }
            else
            {
                this.snappingPoints.add(0);
            }

            for (Clip otherClip : this.otherClips)
            {
                this.snappingPoints.add(otherClip.tick.get());
                this.snappingPoints.add(otherClip.tick.get() + otherClip.duration.get());
            }

            this.setMouse(mouseX, mouseY);

            for (Clip selectedClip : this.getClipsFromSelection())
            {
                this.grabbedData.add(new Vector3i(selectedClip.tick.get(), selectedClip.layer.get(), selectedClip.duration.get()));
            }

            return true;
        }

        if (shift)
        {
            this.selecting = true;
            this.selectionBase = new ArrayList<>(this.selection);

            this.setMouse(mouseX, mouseY);

            return true;
        }
        else if (alt)
        {
            this.selectingLoop = 0;
            this.loopMin = this.fromGraphX(mouseX);
            this.verifyLoopMinMax();
        }
        else
        {
            this.scrubbing = true;
            this.delegate.setCursor(this.fromGraphX(mouseX));

            return true;
        }

        return false;
    }

    private boolean handleRightClick(int mouseX, int mouseY, boolean ctrl, boolean shift, boolean alt)
    {
        if (alt)
        {
            boolean same = this.loopMin == this.loopMax;

            this.selectingLoop = 1;
            this.loopMax = this.fromGraphX(mouseX);

            if (same)
            {
                this.loopMin = this.loopMax;
            }
            else
            {
                this.verifyLoopMinMax();
            }

            return true;
        }

        return false;
    }

    private boolean handleMiddleClick(int mouseX, int mouseY, boolean ctrl, boolean shift, boolean alt)
    {
        if (alt)
        {
            this.loopMin = this.loopMax = 0;
        }
        else
        {
            this.scrolling = true;
            this.zoomScrolling = ctrl;
            this.setMouse(mouseX, mouseY);

            return true;
        }

        return false;
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        if (this.area.isInside(context) && !this.scrolling)
        {
            if (context.mouseWheelHorizontal != 0D)
            {
                this.scale.setShift(this.scale.getShift() - (25F * BBSSettings.scrollingSensitivityHorizontal.get() * context.mouseWheelHorizontal) / this.scale.getZoom());
            }
            else if (Window.isAltPressed() && context.mouseWheel != 0D)
            {
                if (this.isSelecting())
                {
                    this.moveSelectedBy((int) Math.copySign(1, context.mouseWheel));
                }
                else
                {
                    int step = (int) Math.copySign(2, context.mouseWheel);
                    this.layerHeight = MathUtils.clamp(this.layerHeight + step, LAYER_HEIGHT_MIN, LAYER_HEIGHT_MAX);
                }
            }
            else if (Window.isShiftPressed() && !Window.isCtrlPressed())
            {
                this.vertical.mouseScroll(context);
            }
            else if (context.mouseWheel != 0D)
            {
                this.scale.animateZoom(Scale.getAnchorX(context, this.area), context.mouseWheel, Scale.getWheelZoomSpeed());
            }

            return true;
        }

        return super.subMouseScrolled(context);
    }

    private void moveSelectedBy(int dx)
    {
        List<Clip> selected = this.getClipsFromSelection();

        if (selected.isEmpty())
        {
            return;
        }

        List<Vector3i> data = new ArrayList<>(selected.size());

        for (Clip clip : selected)
        {
            data.add(new Vector3i(clip.tick.get(), clip.layer.get(), clip.duration.get()));
        }

        List<Clip> others = new ArrayList<>(this.clips.get());
        others.removeIf(selected::contains);

        int[] adjusted = this.resolveCollisions(others, data, dx, 0);

        if (adjusted[0] == 0)
        {
            return;
        }

        for (int i = 0; i < selected.size(); i++)
        {
            Vector3i clipData = data.get(i);

            this.setClipData(selected.get(i), clipData.x() + adjusted[0], clipData.y(), clipData.z());
        }

        this.delegate.fillData();
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        if (this.markers.mouseReleased(context))
        {
            return true;
        }

        this.vertical.mouseReleased(context);

        if (this.selecting)
        {
            this.pickLastSelectedClip();
            this.selectionBase.clear();
        }

        this.grabMode = 0;
        this.grabbing = false;
        this.selecting = false;
        this.scrubbing = false;
        this.scrolling = false;
        this.zoomScrolling = false;
        this.selectingLoop = -1;

        this.grabbedClips = Collections.emptyList();
        this.otherClips = Collections.emptyList();
        this.snappingPoints.clear();
        this.grabbedData.clear();

        return super.subMouseReleased(context);
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (this.scaling && context.isPressed(BBSInput.KEY_ESCAPE))
        {
            this.cancelScaling();

            return true;
        }

        return super.subKeyPressed(context);
    }

    @Override
    public void render(UIContext context)
    {
        if (this.grabbing || this.scrubbing || this.scrolling || this.selecting || this.scaling || this.selectingLoop >= 0 || this.markers.isDragging())
        {
            this.scale.stopZoom();
        }
        else
        {
            this.scale.updateZoom();
        }

        this.updateScrollSize();

        if (this.centerScrollOnRender)
        {
            this.centerScrollOnRender = false;
            this.centerScroll();
        }

        if (this.clips != null)
        {
            this.markers.drag(context);
            this.vertical.drag(context);
            this.handleInput(context.mouseX, context.mouseY);
            this.handleScrolling(context.mouseX, context.mouseY);
            this.renderCameraWork(context);
        }

        super.render(context);
    }

    private void handleInput(int mouseX, int mouseY)
    {
        if (this.scaling)
        {
            this.applyScaling(mouseX);
        }
        else if (this.scrubbing)
        {
            this.delegate.setCursor(this.getScrubTick(mouseX));
        }
        else if (this.selectingLoop == 0)
        {
            this.loopMin = MathUtils.clamp(this.fromGraphX(mouseX), 0, this.loopMax);
        }
        else if (this.selectingLoop == 1)
        {
            this.loopMax = MathUtils.clamp(this.fromGraphX(mouseX), this.loopMin, Integer.MAX_VALUE);
        }
        else if (this.selecting)
        {
            Area selection = new Area();

            selection.setPoints(this.lastX, this.lastY, mouseX, mouseY);
            this.captureSelection(selection);
        }
        else if (this.grabbing)
        {
            if (this.canGrab)
            {
                this.dragClips(mouseX, mouseY);

                this.lastX = mouseX;
                this.lastY = mouseY;
            }
            else if (Math.abs(mouseX - this.initialX) > 1 || Math.abs(mouseY - this.initialY) > 1 || Window.isAltPressed())
            {
                this.canGrab = true;
            }
        }
    }

    private void dragClips(int mouseX, int mouseY)
    {
        List<Clip> others = Window.isAltPressed() ? Collections.emptyList() : this.otherClips;
        int dx = this.fromGraphX(mouseX) - this.fromGraphX(this.initialX);
        int dy = this.fromLayerY(mouseY) - this.fromLayerY(this.initialY);

        if (this.grabMode == 0) this.moveClips(others, dx, dy);
        else if (this.grabMode == 1) this.dragLeftEdge(others, dx, dy);
        else if (this.grabMode == 2) this.dragRightEdge(others, dx, dy);
        else if (this.grabMode == 3) this.dragFade(mouseX, true);
        else if (this.grabMode == 4) this.dragFade(mouseX, false);

        this.delegate.fillData();
    }

    private void moveClips(List<Clip> others, int dx, int dy)
    {
        dx += this.snapMove(this.grabbedData, dx);

        int[] adjusted = this.resolveCollisions(others, this.grabbedData, dx, dy);

        for (int i = 0; i < this.grabbedClips.size(); i++)
        {
            Vector3i v = this.grabbedData.get(i);

            this.setClipData(this.grabbedClips.get(i), v.x() + adjusted[0], v.y() + adjusted[1], v.z());
        }
    }

    private void dragLeftEdge(List<Clip> others, int dx, int dy)
    {
        Vector3i data = grabbedData.get(grabbedData.size() - 1);
        Clip clip = grabbedClips.get(grabbedClips.size() - 1);
        int tick = data.x();
        int end = tick + data.z();
        int minLeft = others.stream()
            .filter((o) -> this.sameLayer(o, clip) && o.tick.get() + o.duration.get() <= tick)
            .mapToInt((o) -> o.tick.get() + o.duration.get())
            .max()
            .orElse(0);
        int newTick = Math.min(Math.max(minLeft, this.snap(tick + dx)), end - 1);

        this.setClipData(clip, newTick, data.y(), end - newTick);
    }

    private void dragRightEdge(List<Clip> others, int dx, int dy)
    {
        Vector3i data = grabbedData.get(grabbedData.size() - 1);
        Clip clip = grabbedClips.get(grabbedClips.size() - 1);
        int tick = data.x();
        int duration = data.z();
        int newDuration = duration + dx;
        int snapped = this.snap(tick + newDuration);
        int maxRight = others.stream()
            .filter((o) -> this.sameLayer(o, clip) && o.tick.get() >= tick + duration)
            .mapToInt((o) -> o.tick.get())
            .min()
            .orElse(Integer.MAX_VALUE);

        newDuration = snapped - tick;

        if (tick + newDuration >= maxRight)
        {
            newDuration = maxRight - tick;
        }

        if (newDuration < 1)
        {
            newDuration = 1;
        }

        this.setClipData(clip, tick, data.y(), newDuration);
    }

    private void dragFade(int mouseX, boolean fadeIn)
    {
        Clip clip = this.grabbedClips.get(this.grabbedClips.size() - 1);
        Envelope envelope = clip.envelope;
        int mode = envelope.mode.get();
        int duration = clip.duration.get();
        int local = this.fromGraphX(mouseX) - clip.tick.get();

        if (fadeIn)
        {
            if (mode == 1)
            {
                envelope.fadeIn.set(local >= duration ? 0F : (float) MathUtils.clamp(local, 1, Math.max(1, duration - 1)));
            }
            else
            {
                int max = duration - Math.round(envelope.fadeOut.get());

                envelope.fadeIn.set((float) MathUtils.clamp(local, 0, Math.max(0, max)));
            }
        }
        else
        {
            if (mode == 2)
            {
                envelope.fadeOut.set(local <= 0 ? 0F : (float) MathUtils.clamp(duration - local, 1, Math.max(1, duration - 1)));
            }
            else
            {
                int max = duration - Math.round(envelope.fadeIn.get());

                envelope.fadeOut.set((float) MathUtils.clamp(duration - local, 0, Math.max(0, max)));
            }
        }
    }

    /**
     * Compute the extra tick offset that snaps the dragged selection onto the nearest snapping
     * point, NLE-style: the start and end of <em>every</em> moved clip is a snap candidate, and
     * whichever boundary ends up closest (in pixels, within {@link #SNAP_THRESHOLD}) to a snapping
     * point wins. The result is added on top of {@code dx} so the whole selection slides onto that
     * point. Returns 0 when snapping is suppressed (Alt) or nothing is close enough.
     */
    private int snapMove(List<Vector3i> data, int dx)
    {
        if (Window.isAltPressed())
        {
            return 0;
        }

        int offset = 0;
        int closest = SNAP_THRESHOLD + 1;

        for (Vector3i v : data)
        {
            for (int edge : new int[]{v.x() + dx, v.x() + dx + v.z()})
            {
                int edgeX = this.toGraphX(edge);

                for (int point : this.snappingPoints)
                {
                    int distance = Math.abs(edgeX - this.toGraphX(point));

                    if (distance < closest)
                    {
                        closest = distance;
                        offset = point - edge;
                    }
                }
            }
        }

        return offset;
    }

    private int[] resolveCollisions(List<Clip> others, List<Vector3i> data, int dx, int dy)
    {
        if (this.collisionExists(others, data, 0, 0))
        {
            return new int[]{dx, dy};
        }

        int dir = 0;

        while (this.collisionExists(others, data, dx, dy))
        {
            if (dir % 2 == 0 && dx != 0) dx -= Integer.signum(dx);
            if (dir % 2 == 1 && dy != 0) dy -= Integer.signum(dy);

            dir += 1;
        }

        return new int[]{dx, dy};
    }

    private boolean collisionExists(List<Clip> others, List<Vector3i> data, int dx, int dy)
    {
        for (Vector3i v : data)
        {
            int newTick = v.x() + dx;
            int newLayer = v.y() + dy;
            int newDuration = v.z();

            if (newTick < 0 || newLayer < 0)
            {
                return true;
            }

            for (Clip other : others)
            {
                if (other.layer.get() == newLayer && other.isInside(newTick, newDuration))
                {
                    return true;
                }
            }
        }

        return false;
    }

    private boolean sameLayer(Clip a, Clip b)
    {
        return a.layer.get().equals(b.layer.get());
    }

    private void setClipData(Clip clip, int newTick, int newLayer, int newDuration)
    {
        if (clip.tick.get() != newTick && clip.duration.get() != newDuration)
        {
            clip.shiftLeft(newTick);
        }

        clip.tick.set(newTick);
        clip.duration.set(newDuration);
        clip.layer.set(newLayer);
    }

    private int getScrubTick(int mouseX)
    {
        int tick = this.fromGraphX(mouseX);

        if (!Window.isShiftPressed())
        {
            return tick;
        }

        TimelineSnap snap = new TimelineSnap((value) -> this.toGraphX((int) value), mouseX, tick);

        this.markers.addSnapPoints(snap);

        for (Clip clip : this.clips.get())
        {
            snap.add(clip.tick.get());
            snap.add(clip.tick.get() + clip.duration.get());
        }

        return (int) snap.get();
    }

    private int snap(int tick)
    {
        if (Window.isAltPressed())
        {
            return tick;
        }

        int tickX = this.toGraphX(tick);
        int closest = tick;
        int diff = SNAP_THRESHOLD + 1;

        for (int point : this.snappingPoints)
        {
            int distance = Math.abs(tickX - this.toGraphX(point));

            if (distance < diff)
            {
                closest = point;
                diff = distance;
            }
        }

        return closest;
    }

    private void captureSelection(Area area)
    {
        /* The box runs every frame, so start from the selection that existed before the drag */
        this.setSelection(this.selectionBase);

        for (Clip clip : this.clips.get())
        {
            Area clipArea = new Area();

            int x = this.toGraphX(clip.tick.get());
            int y = this.toLayerY(clip.layer.get());

            clipArea.set(x, y, this.toGraphX(clip.tick.get() + clip.duration.get()) - x, this.getLayerHeight());

            if (area.intersects(clipArea))
            {
                this.addSelected(clip);
            }
        }
    }

    private void handleScrolling(int mouseX, int mouseY)
    {
        if (this.scrolling)
        {
            if (this.zoomScrolling)
            {
                /* Ctrl + middle drag zooms the time around the press point, right zooms in */
                this.scale.zoomByDrag(this.initialX, mouseX - this.lastX);
            }
            else
            {
                this.scale.setShift(this.scale.getShift() - (mouseX - this.lastX) / this.scale.getZoom());
                this.vertical.scrollBy(this.lastY - mouseY);
                this.vertical.clamp();
            }

            this.lastX = mouseX;
            this.lastY = mouseY;

            this.scale.setShift(this.scale.getShift());
            this.scale.calculateMultiplier();
        }
    }

    /**
     * Render camera work (layers, clips, envelope previews, looping region, cursor, etc.)
     */
    private void renderCameraWork(UIContext context)
    {
        Batcher2D batcher = context.batcher;
        Area area = this.area;
        int h = this.getLayerHeight();
        int leftEdge = this.toGraphX(0);
        int rightEdge = this.toGraphX(this.getDuration());
        int rulerBottom = TimelineRulerRenderer.getRulerBottom(area);

        area.render(batcher, BBSColors.a25());
        batcher.clip(this.vertical.area.x, rulerBottom, this.vertical.area.w, this.vertical.area.ey() - rulerBottom, context);

        for (int i = 0; i < this.layers; i++)
        {
            int ly = this.toLayerY(i);

            if (i % 2 != 0)
            {
                batcher.box(this.area.x, ly, this.area.ex(), ly + h, BBSColors.a50());
            }
        }
        if (leftEdge > this.area.x)
        {
            batcher.box(this.area.x, rulerBottom, Math.min(leftEdge, this.area.ex()), this.area.ey(), BBSColors.color(BBSColors.a25(), Colors.A75));
        }

        if (rightEdge < this.area.ex())
        {
            batcher.box(Math.max(rightEdge, this.area.x), rulerBottom, this.area.ex(), this.area.ey(), BBSColors.color(BBSColors.a25(), Colors.A75));
        }

        batcher.unclip(context);
        batcher.clip(this.area, context);

        this.renderTickMarkers(context, area.y, area.h);

        batcher.unclip(context);
        batcher.clip(this.vertical.area.x, rulerBottom, this.vertical.area.w, this.vertical.area.ey() - rulerBottom, context);

        if (BBSSettings.editorTimelineGrid.get())
        {
            TimelineRulerRenderer.renderGrid(
                context,
                area,
                rulerBottom,
                (int) this.scale.getMinValue(),
                this.getDuration(),
                this::toGraphX,
                TimeUtils::formatTime
            );
        }

        List<Clip> clips = this.clips.get();

        for (int i = 0, c = clips.size(); i < c; i++)
        {
            Clip clip = clips.get(i);
            IUIClipRenderer renderer = this.renderers.get(clip);

            Area clipArea = this.getClipArea(clip, CLIP_AREA, h);
            boolean selected = this.hasSelected(i);

            clipArea.y += 1;
            clipArea.h -= 2;

            renderer.renderClip(context, this, clip, clipArea, selected, this.delegate.getClip() == clip);

            if (this.delegate.isClipHighlighted(clip))
            {
                context.batcher.box(clipArea.x + 1, clipArea.ey() - 3, clipArea.ex() - 1, clipArea.ey() - 1, Colors.A100 | BBSSettings.primaryColor.get());
            }

            int clipHandle = this.getClipHandle(clip, context, h);
            int color = this.grabMode != 0 ? Colors.WHITE : Colors.A50;

            if (clipHandle == 1 || (selected && this.grabMode == 1))
            {
                context.batcher.icon(Icons.CLIP_HANLDE_LEFT, color, clipArea.x, clipArea.y + 10, 0F, 0.5F);
            }
            else if (clipHandle == 2 || (selected && this.grabMode == 2))
            {
                context.batcher.icon(Icons.CLIP_HANLDE_RIGHT, color, clipArea.ex(), clipArea.y + 10, 1F, 0.5F);
            }

            this.renderFadeHandles(context, clip, clipArea, clipHandle);
        }

        this.renderAddPreview(context, h);
        this.renderLoopingRegion(context, area.y);

        batcher.unclip(context);
        batcher.clip(this.area, context);

        this.markers.render(context);

        String label = TimeUtils.formatTime(this.delegate.getCursor()) + "/" + TimeUtils.formatTime(this.getDuration());

        renderCursor(context, label, area, this.toGraphX(this.delegate.getCursor()));
        this.renderSelection(context);

        batcher.unclip(context);
        batcher.clip(this.vertical.area, context);

        this.vertical.renderScrollbar(batcher);

        batcher.unclip(context);

        if (this.scaling)
        {
            String card = String.format(Locale.ENGLISH, "x%.2f, %s", this.scaleFactor, TimeUtils.formatTime(this.getScaledSpan()));

            batcher.textCard(card,context.mouseX + 12, context.mouseY + 12, Colors.WHITE, Colors.A50);
        }
    }

    private Area getClipArea(Clip clip, Area area, int h)
    {
        int tick = clip.tick.get();
        int x = this.toGraphX(tick);
        int y = this.toLayerY(clip.layer.get());
        int w = this.toGraphX(tick + clip.duration.get()) - x;

        area.set(x, y, w, h);

        return area;
    }

    private int getClipHandle(Clip clip, UIContext context, int h)
    {
        Area clipArea = this.getClipArea(clip, CLIP_AREA, h);
        int separation = Math.min(clipArea.w / 2, 5);

        if (clipArea.isInside(context))
        {
            if (Window.isCtrlPressed())
            {
                return 0;
            }

            int fade = this.getFadeHandle(clip, clipArea, context.mouseX, context.mouseY);

            if (fade != 0)
            {
                return fade;
            }

            if (context.mouseX - clipArea.x < separation)
            {
                return 1;
            }
            else if (context.mouseX - clipArea.ex() >= -separation)
            {
                return 2;
            }

            return 0;
        }

        return -1;
    }

    /**
     * Detect whether the mouse hovers near one of the clip's fade points (fade-in at tick
     * {@code fadeIn}, fade-out at {@code duration - fadeOut}). Returns 3 for fade-in, 4 for
     * fade-out, 0 otherwise. Only the active mode's points are pickable (normal = both, fade in
     * = start, fade out = end; keyframes mode has none).
     */
    private int getFadeHandle(Clip clip, Area clipArea, int mouseX, int mouseY)
    {
        Envelope envelope = clip.envelope;
        int mode = envelope.mode.get();

        /* Only the lower half is a fade hit zone, so the top half stays free for moving/resizing. */
        if (clipArea.w <= 10 || !envelope.enabled.get() || mode == 3 || mouseY < clipArea.y + clipArea.h / 2)
        {
            return 0;
        }

        int tick = clip.tick.get();
        int duration = clip.duration.get();

        if (mode == 0 || mode == 1)
        {
            int x = this.fadeTickX(clipArea, tick + Math.round(envelope.getStartDuration(duration)));

            if (Math.abs(mouseX - x) <= FADE_HANDLE)
            {
                return 3;
            }
        }

        if (mode == 0 || mode == 2)
        {
            int x = this.fadeTickX(clipArea, tick + Math.round(envelope.getEndDuration(duration)));

            if (Math.abs(mouseX - x) <= FADE_HANDLE)
            {
                return 4;
            }
        }

        return 0;
    }

    /**
     * Render the envelope's fade in/out points as tick markers in the clip's lower half, shown
     * whenever they're editable so the user can see where to grab them. Same availability rules as
     * {@link #getFadeHandle}.
     */
    private void renderFadeHandles(UIContext context, Clip clip, Area clipArea, int clipHandle)
    {
        Envelope envelope = clip.envelope;
        int mode = envelope.mode.get();

        if (clipArea.w <= 10 || !envelope.enabled.get() || mode == 3)
        {
            return;
        }

        int tick = clip.tick.get();
        int duration = clip.duration.get();
        boolean dragged = this.isFadeDragClip(clip);

        if (mode == 0 || mode == 1)
        {
            boolean lit = clipHandle == 3 || (dragged && this.grabMode == 3);

            this.renderFadeTick(context, clipArea, tick + Math.round(envelope.getStartDuration(duration)), lit);
        }

        if (mode == 0 || mode == 2)
        {
            boolean lit = clipHandle == 4 || (dragged && this.grabMode == 4);

            this.renderFadeTick(context, clipArea, tick + Math.round(envelope.getEndDuration(duration)), lit);
        }
    }

    /** Whether {@code clip} is the one whose fade point is currently being dragged. */
    private boolean isFadeDragClip(Clip clip)
    {
        return (this.grabMode == 3 || this.grabMode == 4)
            && !this.grabbedClips.isEmpty()
            && this.grabbedClips.get(this.grabbedClips.size() - 1) == clip;
    }

    /**
     * Render a single fade point as a thin vertical tick in the clip's lower half, inset a couple
     * of pixels from the bottom. Lit ({@code active}) when hovered or dragged, dim otherwise.
     */
    private void renderFadeTick(UIContext context, Area clipArea, int tick, boolean active)
    {
        int x = this.fadeTickX(clipArea, tick);

        context.batcher.box(x, clipArea.y + clipArea.h / 2, x + 1, clipArea.ey() - 2, active ? Colors.WHITE : Colors.A50);
    }

    /**
     * On-screen X of a fade point, clamped to stay just inside the clip's borders so it remains
     * visible (and grabbable) even when the value sits at or beyond the clip edges. Shared by the
     * renderer and {@link #getFadeHandle} so the marker and its hit zone always line up.
     */
    private int fadeTickX(Area clipArea, int tick)
    {
        return MathUtils.clamp(this.toGraphX(tick), clipArea.x + 1, clipArea.ex() - 2);
    }

    private void renderAddPreview(UIContext context, int h)
    {
        if (this.addPreview == null)
        {
            return;
        }

        int x = this.toGraphX(this.addPreview.x);
        int y = this.toLayerY(this.addPreview.y);
        int d = this.toGraphX(this.addPreview.x + this.addPreview.z);

        context.batcher.outline(x, y, d, y + h, Colors.WHITE);
    }

    /**
     * Render tick markers that help orient within camera work.
     */
    private void renderTickMarkers(UIContext context, int y, int h)
    {
        int start = (int) this.scale.getMinValue();
        int duration = this.getDuration();

        TimelineRulerRenderer.render(
            context,
            this.area,
            start,
            duration,
            this::toGraphX,
            TimeUtils::formatTime
        );
    }

    /**
     * Render selection box.
     */
    private void renderSelection(UIContext context)
    {
        if (this.selecting)
        {
            context.batcher.normalizedBox(this.lastX, this.lastY, context.mouseX, context.mouseY, BBSColors.accentOverlay(Colors.A25));
        }
    }

    /**
     * Render looping region
     */
    private void renderLoopingRegion(UIContext context, int y)
    {
        if (this.loopMin == this.loopMax)
        {
            return;
        }

        int min = Math.min(this.loopMin, this.loopMax);
        int max = Math.max(this.loopMin, this.loopMax);

        int minX = this.toGraphX(min);
        int maxX = this.toGraphX(max);

        renderLoopingRegion(context, minX, maxX, y, this.area.ey(), this.area, BBSSettings.editorLoop.get() ? 1F : 0.4F);
    }

    public static void renderLoopingRegion(UIContext context, int minX, int maxX, int y, int ey, Area area, float alpha)
    {
        if (maxX < minX)
        {
            int tmp = minX;

            minX = maxX;
            maxX = tmp;
        }

        if (maxX < area.x + 1 || minX >= area.ex() - 1)
        {
            return;
        }

        minX = MathUtils.clamp(minX, area.x + 1, area.ex() - 1);
        maxX = MathUtils.clamp(maxX, area.x + 1, area.ex() - 1);

        int color = Colors.mulRGB(0xff88ffff, alpha);

        context.batcher.gradientVBox(minX, y, maxX, ey, Colors.mulRGB(0x0000ffff, alpha), Colors.mulRGB(0xaa0088ff, alpha));
        context.batcher.box(minX, y, minX + 1, ey, color);
        context.batcher.box(maxX - 1, y, maxX, ey, color);
    }

    private interface ClipTransformStrategy
    {
        public void apply(List<Clip> others, List<Clip> grabbedClips, List<Vector3i> grabbedData, int dx, int dy);
    }
}
