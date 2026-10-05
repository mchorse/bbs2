package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.utils.CollectionUtils;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.modifiers.EntityClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.Replays;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.AnchorForm;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.math.IExpression;
import mchorse.bbs_mod.math.MathBuilder;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.resources.GifFrames;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueForm;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.replays.overlays.UIProcessReplaysOverlayPanel;
import mchorse.bbs_mod.ui.forms.UIFormPalette;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.context.UIContextMenu;
import mchorse.bbs_mod.ui.framework.elements.context.UISimpleBarContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.framework.elements.input.list.UISearchList;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIFolderOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UINumberOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockEntityList;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.context.UICrudContextMenu;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.NaturalOrderComparator;
import mchorse.bbs_mod.utils.RayTracing;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.Transform;
import mchorse.bbs_mod.utils.presets.PresetManager;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * This GUI is responsible for drawing replays available in the director thing
 */
public class UIReplayList extends UIList<ReplayListEntry>
{
    private static String LAST_OFFSET = "0";

    public UIFilmPanel panel;
    private final Consumer<Form> formConsumer;

    /** Category names whose replay rows are hidden (headers stay visible). */
    private final Set<String> collapsedCategories = new HashSet<>();

    /** Set while building the context menu when the cursor is on a category folder row. */
    private String contextFolderCategoryName;

    public UIReplayList(Consumer<List<Replay>> callback, Consumer<Form> formConsumer, UIFilmPanel panel)
    {
        super((entries) -> callback.accept(replaysFromEntries(entries)));

        this.formConsumer = formConsumer;
        this.panel = panel;

        this.multi().sorting();
        this.context((menu) ->
        {
            Film film = this.panel.getData();
            boolean hasSelection = this.hasReplaySelection();
            MapType copyReplay = Window.getClipboardMap("_CopyReplay");
            UISimpleBarContextMenu bar = new UISimpleBarContextMenu();
            UICrudContextMenu crud = UICrudContextMenu.attach(bar)
                .add(UIKeys.SCENE_REPLAYS_CONTEXT_ADD, this::addReplay);

            if (hasSelection)
            {
                boolean shift = Window.isShiftPressed();

                crud.dupe(UIKeys.SCENE_REPLAYS_CONTEXT_DUPE, () ->
                {
                    if (Window.isShiftPressed() || shift)
                    {
                        this.dupeReplay();
                    }
                    else
                    {
                        UINumberOverlayPanel numberPanel = new UINumberOverlayPanel(UIKeys.SCENE_REPLAYS_CONTEXT_DUPE, UIKeys.SCENE_REPLAYS_CONTEXT_DUPE_DESCRIPTION, (n) ->
                        {
                            for (int i = 0; i < n; i++)
                            {
                                this.dupeReplay();
                            }
                        });

                        numberPanel.value.limit(1).integer();
                        numberPanel.value.setValue(1D);

                        UIOverlay.addOverlay(this.getContext(), numberPanel);
                    }
                });
                crud.remove(UIKeys.SCENE_REPLAYS_CONTEXT_REMOVE, this::removeReplay);
                bar.icon(Icons.COPY, this::copyReplay).tooltip(UIKeys.SCENE_REPLAYS_CONTEXT_COPY);
            }

            if (copyReplay != null)
            {
                bar.icon(Icons.PASTE, () -> this.pasteReplay(copyReplay)).tooltip(UIKeys.SCENE_REPLAYS_CONTEXT_PASTE);
            }

            menu.custom(bar);

            if (film != null)
            {
                menu.action(Icons.FOLDER, UIKeys.SCENE_REPLAYS_CONTEXT_ADD_CATEGORY, this::openAddCategoryOverlay);
            }

            if (film != null && this.contextFolderCategoryName != null)
            {
                String cat = this.contextFolderCategoryName;

                menu.action(Icons.TRASH, UIKeys.SCENE_REPLAYS_CONTEXT_REMOVE_CATEGORY, () -> this.removeReplayCategory(cat));
            }

            if (film != null)
            {
                int duration = film.camera.calculateDuration();

                if (duration > 0)
                {
                    menu.action(Icons.PLAY, UIKeys.SCENE_REPLAYS_CONTEXT_FROM_CAMERA, () -> this.fromCamera(duration));
                }
            }

            menu.action(Icons.BLOCK, UIKeys.SCENE_REPLAYS_CONTEXT_FROM_MODEL_BLOCK, this::fromModelBlock);

            if (hasSelection)
            {
                MapType data = Window.getClipboardMap("_CopyKeyframes");

                if (film != null && this.hasReplayCategoryNames())
                {
                    menu.action(Icons.SHIFT_TO, UIKeys.SCENE_REPLAYS_CONTEXT_MOVE_TO_CATEGORY, this::openMoveToCategoryContextMenu);
                }

                menu.action(Icons.ALL_DIRECTIONS, UIKeys.SCENE_REPLAYS_CONTEXT_PROCESS, this::processReplays);
                menu.action(Icons.TIME, UIKeys.SCENE_REPLAYS_CONTEXT_OFFSET_TIME, this::offsetTimeReplays);

                if (this.getSelectedReplays().size() > 1)
                {
                    menu.action(Icons.MATERIAL, UIKeys.SCENE_REPLAYS_CONTEXT_RANDOM_TEXTURES, this::openRandomTexturesOverlay);
                }

                if (data != null)
                {
                    menu.action(Icons.PASTE, UIKeys.SCENE_REPLAYS_CONTEXT_PASTE_KEYFRAMES, () -> this.pasteToReplays(data));
                }
            }
        });

        this.keys().register(Keys.DELETE, this::removeReplay)
            .inside()
            .label(UIKeys.SCENE_REPLAYS_CONTEXT_REMOVE)
            .active(this::hasReplaySelection)
            .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys().register(Keys.COPY, this::copyReplay)
            .inside()
            .label(UIKeys.SCENE_REPLAYS_CONTEXT_COPY)
            .active(this::hasReplaySelection)
            .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys().register(Keys.PASTE, () ->
        {
            MapType data = Window.getClipboardMap("_CopyReplay");
            if (data != null)
            {
                this.pasteReplay(data);
            }
        }).inside()
            .label(UIKeys.SCENE_REPLAYS_CONTEXT_PASTE)
            .active(() -> this.panel != null && this.panel.getData() != null)
            .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys().register(Keys.REPLAYS_DUPE, this::dupeReplay)
            .inside()
            .label(UIKeys.SCENE_REPLAYS_CONTEXT_DUPE)
            .active(this::hasReplaySelection)
            .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys().register(Keys.REPLAYS_SELECT_ALL, this::selectAllReplays)
            .inside()
            .category(UIKeys.FILM_REPLAY_TITLE);
        this.keys().register(Keys.FORMS_EDIT, () ->
        {
            /* Form editing happens in the form category tabs */
            if (this.getSelectedReplayFirst() != null)
            {
                this.panel.parameters.focusFormTab(null);
            }
        }).inside()
            .category(UIKeys.FILM_REPLAY_TITLE);
    }

    private void selectAllReplays()
    {
        if (!this.multi)
        {
            return;
        }

        this.current.clear();

        for (int i = 0; i < this.list.size(); i++)
        {
            ReplayListEntry e = this.list.get(i);

            if (e.isReplay())
            {
                this.current.add(i);
            }
        }

        if (this.callback != null && !this.current.isEmpty())
        {
            this.callback.accept(this.getCurrent());
        }
    }

    @Override
    public UIContextMenu createContextMenu(UIContext context)
    {
        this.contextFolderCategoryName = null;

        int idx = this.getIndexAtCursor(context);

        if (this.exists(idx))
        {
            ReplayListEntry e = this.list.get(idx);

            if (e.isFolder())
            {
                String cat = Replay.normalizeCategory(e.folderName);

                if (!cat.isEmpty())
                {
                    this.contextFolderCategoryName = cat;
                }
            }
        }

        try
        {
            return super.createContextMenu(context);
        }
        finally
        {
            this.contextFolderCategoryName = null;
        }
    }

    /**
     * Remove a category from the film and move all replays in it to root.
     */
    private void removeReplayCategory(String normalizedName)
    {
        Film film = this.panel.getData();

        if (film == null || normalizedName.isEmpty())
        {
            return;
        }

        Set<String> names = new HashSet<>(film.replayCategoryNames.get());

        names.remove(normalizedName);
        film.replayCategoryNames.set(names);

        for (Replay r : film.replays.getList())
        {
            if (normalizedName.equals(Replay.normalizeCategory(r.category.get())))
            {
                r.category.set("");
            }
        }

        this.collapsedCategories.remove(normalizedName);
        this.refreshReplayList();
        this.updateFilmEditor();
    }

    private static List<Replay> replaysFromEntries(List<ReplayListEntry> entries)
    {
        List<Replay> out = new ArrayList<>();

        for (ReplayListEntry e : entries)
        {
            if (e.isReplay())
            {
                out.add(e.replay);
            }
        }

        return out;
    }

    /**
     * Ensure the replay row is visible and selected (expands its category if needed).
     */
    public void scrollToReplay(Replay replay)
    {
        if (replay == null)
        {
            return;
        }

        String cat = Replay.normalizeCategory(replay.category.get());

        if (!cat.isEmpty())
        {
            this.collapsedCategories.remove(cat);
        }

        this.refreshReplayList();

        for (int i = 0; i < this.list.size(); i++)
        {
            ReplayListEntry e = this.list.get(i);

            if (e.isReplay() && e.replay == replay)
            {
                this.pick(i);
                this.scroll.setScroll(i * this.scroll.scrollItemSize);

                return;
            }
        }
    }

    private void restoreReplaySelection(List<Replay> replays)
    {
        this.current.clear();

        for (Replay r : replays)
        {
            for (int i = 0; i < this.list.size(); i++)
            {
                ReplayListEntry e = this.list.get(i);

                if (e.isReplay() && e.replay == r)
                {
                    this.addIndex(i);

                    break;
                }
            }
        }

        if (this.callback != null && !this.current.isEmpty())
        {
            this.callback.accept(this.getCurrent());
        }
    }

    public List<Replay> getSelectedReplays()
    {
        List<Replay> out = new ArrayList<>();

        for (int i : this.current)
        {
            if (this.exists(i))
            {
                ReplayListEntry e = this.list.get(i);

                if (e.isReplay())
                {
                    out.add(e.replay);
                }
            }
        }

        return out;
    }

    public Replay getSelectedReplayFirst()
    {
        for (int i : this.current)
        {
            if (this.exists(i))
            {
                ReplayListEntry e = this.list.get(i);

                if (e.isReplay())
                {
                    return e.replay;
                }
            }
        }

        return null;
    }

    public boolean hasReplaySelection()
    {
        return this.getSelectedReplayFirst() != null;
    }

    /**
     * Selected replays in current visible list order.
     */
    public List<Replay> getSelectedReplaysInViewOrder()
    {
        List<Replay> out = new ArrayList<>();

        for (int i = 0; i < this.list.size(); i++)
        {
            if (!this.current.contains(i))
            {
                continue;
            }

            ReplayListEntry e = this.list.get(i);

            if (e.isReplay())
            {
                out.add(e.replay);
            }
        }

        return out;
    }

    /**
     * Replay index in currently visible replay rows (folder rows ignored).
     */
    public int getVisibleReplayIndex(Replay replay)
    {
        int index = 0;

        for (ReplayListEntry e : this.list)
        {
            if (!e.isReplay())
            {
                continue;
            }

            if (e.replay == replay)
            {
                return index;
            }

            index += 1;
        }

        return -1;
    }

    public void refreshReplayList()
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            this.clear();

            return;
        }

        TreeSet<String> categories = this.collectCategoryNames(film);

        this.collapsedCategories.removeIf((name) -> !categories.contains(name));

        List<Replay> all = film.replays.getList();
        List<ReplayListEntry> entries = new ArrayList<>();
        int indent = 12;

        for (String c : categories)
        {
            entries.add(ReplayListEntry.folder(c));

            if (!this.collapsedCategories.contains(c))
            {
                for (Replay r : all)
                {
                    if (c.equals(Replay.normalizeCategory(r.category.get())))
                    {
                        entries.add(ReplayListEntry.replay(r, indent));
                    }
                }
            }
        }

        for (Replay r : all)
        {
            if (Replay.normalizeCategory(r.category.get()).isEmpty())
            {
                entries.add(ReplayListEntry.replay(r));
            }
        }

        this.setList(entries);
    }

    /**
     * All category folder names: explicit empty folders plus names used by replays.
     */
    private TreeSet<String> collectCategoryNames(Film film)
    {
        TreeSet<String> categories = new TreeSet<>((a, b) -> NaturalOrderComparator.compare(true, a, b));

        for (String s : film.replayCategoryNames.get())
        {
            String c = Replay.normalizeCategory(s);

            if (!c.isEmpty())
            {
                categories.add(c);
            }
        }

        for (Replay r : film.replays.getList())
        {
            String c = Replay.normalizeCategory(r.category.get());

            if (!c.isEmpty())
            {
                categories.add(c);
            }
        }

        return categories;
    }

    private boolean hasReplayCategoryNames()
    {
        Film film = this.panel.getData();

        return film != null && !this.collectCategoryNames(film).isEmpty();
    }

    /**
     * Update {@link Replay#category} and uncollapse the folder; does not refresh the list (for use before index-based ops).
     */
    private void assignReplayCategoryValue(Replay replay, String rawCategory)
    {
        String cat = Replay.normalizeCategory(rawCategory);

        replay.category.set(cat);

        if (!cat.isEmpty())
        {
            this.collapsedCategories.remove(cat);
        }
    }

    private void openAddCategoryOverlay()
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        UITextbox box = new UITextbox(1000, (s) -> {});
        box.setText("");
        box.placeholder(UIKeys.SCENE_REPLAYS_ADD_CATEGORY_PLACEHOLDER);

        UIConfirmOverlayPanel panel = new UIConfirmOverlayPanel(UIKeys.SCENE_REPLAYS_ADD_CATEGORY_TITLE, UIKeys.SCENE_REPLAYS_ADD_CATEGORY_DESCRIPTION, (ok) ->
        {
            if (!ok)
            {
                return;
            }

            String cat = Replay.normalizeCategory(box.getText());

            if (cat.isEmpty())
            {
                return;
            }

            Set<String> names = new HashSet<>(film.replayCategoryNames.get());

            names.add(cat);
            film.replayCategoryNames.set(names);
            this.collapsedCategories.remove(cat);
            this.refreshReplayList();
            this.updateFilmEditor();
        });

        box.relative(panel.confirm).y(-1F, -5).w(1F).h(20);
        panel.confirm.w(1F, -10);
        panel.content.add(box);

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    /**
     * Second context menu: pick target category (replaces main replay context menu).
     */
    private void openMoveToCategoryContextMenu()
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        List<Replay> selected = new ArrayList<>(this.getSelectedReplays());

        if (selected.isEmpty())
        {
            return;
        }

        UIContext context = this.getContext();

        if (context == null)
        {
            return;
        }

        context.replaceContextMenu((add) ->
        {
            add.action(Icons.ARROW_DOWN, UIKeys.SCENE_REPLAYS_CATEGORY_NONE, () -> this.applyReplayCategory(selected, ""));

            for (String c : this.collectCategoryNames(film))
            {
                final String cat = c;

                add.action(Icons.FOLDER, IKey.constant(cat), () -> this.applyReplayCategory(selected, cat));
            }
        });
    }

    private void applyReplayCategory(List<Replay> selected, String rawCategory)
    {
        String cat = Replay.normalizeCategory(rawCategory);

        for (Replay r : selected)
        {
            r.category.set(cat);
        }

        if (!cat.isEmpty())
        {
            this.collapsedCategories.remove(cat);
        }

        this.refreshReplayList();
        this.restoreReplaySelection(selected);
        this.updateFilmEditor();
    }

    @Override
    public boolean isSelected()
    {
        return this.hasReplaySelection();
    }

    @Override
    protected boolean sortElements()
    {
        return false;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.isFiltering())
        {
            return super.subMouseClicked(context);
        }

        if (this.scroll.mouseClicked(context))
        {
            return true;
        }

        if (this.area.isInside(context) && context.mouseButton == 0)
        {
            int index = this.scroll.getIndex(context.mouseX, context.mouseY);

            if (this.exists(index))
            {
                ReplayListEntry entry = this.list.get(index);

                if (entry.isFolder())
                {
                    String name = Replay.normalizeCategory(entry.folderName);

                    if (this.collapsedCategories.contains(name))
                    {
                        this.collapsedCategories.remove(name);
                    }
                    else
                    {
                        this.collapsedCategories.add(name);
                    }

                    List<Replay> keep = new ArrayList<>(this.getSelectedReplays());
                    this.refreshReplayList();
                    this.restoreReplaySelection(keep);
                    this.update();

                    return true;
                }

                this.applySelectionOnClick(index);

                if (this.sorting && entry.isReplay() && this.current.size() == 1)
                {
                    this.dragging = index;
                    this.dragTime = System.currentTimeMillis();
                }

                if (this.callback != null)
                {
                    this.callback.accept(this.getCurrent());

                    return true;
                }
            }
        }

        return super.subMouseClicked(context);
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        if (this.sorting && !this.isFiltering())
        {
            if (this.isDragging())
            {
                int index = this.scroll.getIndex(context.mouseX, context.mouseY);
                if (index == -2)
                {
                    ReplayListEntry dragged = this.list.get(this.dragging);

                    if (dragged.isReplay())
                    {
                        this.applyReplayCategory(CollectionUtils.immutableList(dragged.replay), "");
                    }
                }
                else if (index != this.dragging && this.exists(index))
                {
                    ReplayListEntry a = this.list.get(this.dragging);
                    ReplayListEntry b = this.list.get(index);

                    if (a.isReplay() && b.isFolder())
                    {
                        this.dropReplaysOntoCategory(index);
                    }
                    else if (a.isReplay() && b.isReplay())
                    {
                        this.handleSwap(this.dragging, index);
                    }
                }
            }

            this.dragging = -1;
        }

        this.scroll.mouseReleased(context);

        return super.subMouseReleased(context);
    }

    /** Drag a replay row onto a category header to assign that category. */
    private void dropReplaysOntoCategory(int folderIndex)
    {
        ReplayListEntry folderEntry = this.list.get(folderIndex);

        if (!folderEntry.isFolder())
        {
            return;
        }

        ReplayListEntry draggedEntry = this.list.get(this.dragging);

        if (!draggedEntry.isReplay())
        {
            return;
        }

        this.applyReplayCategory(CollectionUtils.immutableList(draggedEntry.replay), folderEntry.folderName);
    }

    @Override
    protected void handleSwap(int from, int to)
    {
        Film data = this.panel.getData();
        Replays replays = data.replays;
        List<Replay> all = replays.getList();

        ReplayListEntry ef = this.list.get(from);
        ReplayListEntry et = this.list.get(to);

        if (!ef.isReplay() || !et.isReplay())
        {
            return;
        }

        this.assignReplayCategoryValue(ef.replay, et.replay.category.get());

        int globalFrom = all.indexOf(ef.replay);
        int globalTo = all.indexOf(et.replay);

        if (globalFrom < 0 || globalTo < 0)
        {
            return;
        }

        Replay value = all.get(globalFrom);

        data.preNotify(IValueListener.FLAG_UNMERGEABLE);

        replays.remove(value);
        replays.add(globalTo, value);
        replays.sync();

        for (Replay replay : replays.getList())
        {
            Anchor anchor = replay.anchor.getOriginalValue();

            anchor.replay = MathUtils.remapIndex(anchor.replay, globalFrom, globalTo);

            if (replay.anchor.hasTrack())
            {
                for (Keyframe<Anchor> keyframe : replay.anchor.getTrack().getKeyframes())
                {
                    keyframe.getValue().replay = MathUtils.remapIndex(keyframe.getValue().replay, globalFrom, globalTo);
                }
            }

            replay.anchor.setRuntimeValue(null);

            if (replay.form.get() == null)
            {
                continue;
            }

            for (Map.Entry<String, KeyframeChannel> entry : replay.animation.channels.entrySet())
            {
                KeyframeChannel<Anchor> keyframeChannel = (KeyframeChannel<Anchor>) (KeyframeChannel) entry.getValue();

                if (keyframeChannel.getFactory() != KeyframeFactories.ANCHOR)
                {
                    continue;
                }

                for (Keyframe<Anchor> keyframe : keyframeChannel.getKeyframes())
                {
                    keyframe.getValue().replay = MathUtils.remapIndex(keyframe.getValue().replay, globalFrom, globalTo);
                }

                if (FormUtils.getValue(replay.form.get(), entry.getKey()) instanceof BaseKeyframeFactoryValue<?> leaf && leaf.getOriginalValue() instanceof Anchor target)
                {
                    target.replay = MathUtils.remapIndex(target.replay, globalFrom, globalTo);
                }
            }
        }

        for (Clip clip : data.camera.get())
        {
            if (clip instanceof EntityClip entityClip)
            {
                entityClip.selector.set(MathUtils.remapIndex(entityClip.selector.get(), globalFrom, globalTo));
            }
        }

        data.postNotify(IValueListener.FLAG_UNMERGEABLE);

        this.refreshReplayList();
        this.updateFilmEditor();

        for (int i = 0; i < this.list.size(); i++)
        {
            ReplayListEntry e = this.list.get(i);

            if (e.isReplay() && e.replay == value)
            {
                this.pick(i);

                break;
            }
        }
    }

    private void pasteToReplays(MapType data)
    {
        UIReplaysEditor replayEditor = this.panel.replayEditor;
        List<Replay> selectedReplays = replayEditor.replaysList.replays.getSelectedReplays();

        if (data == null)
        {
            return;
        }

        /* Read straight off the clipboard rather than through the copy/paste
         * controller, so the preset conversion layer is applied here by hand */
        Map<String, UIKeyframes.PastedKeyframes> parsedKeyframes = UIKeyframes.parseKeyframes(PresetManager.KEYFRAMES.convert(data));

        if (parsedKeyframes.isEmpty())
        {
            return;
        }

        UINumberOverlayPanel offsetPanel = new UINumberOverlayPanel(UIKeys.SCENE_REPLAYS_CONTEXT_PASTE_KEYFRAMES_TITLE, UIKeys.SCENE_REPLAYS_CONTEXT_PASTE_KEYFRAMES_DESCRIPTION, (n) ->
        {
            int tick = this.panel.getCursor();

            for (Replay replay : selectedReplays)
            {
                int randomOffset = (int) (n.intValue() * Math.random());

                for (Map.Entry<String, UIKeyframes.PastedKeyframes> entry : parsedKeyframes.entrySet())
                {
                    String id = entry.getKey();
                    UIKeyframes.PastedKeyframes pastedKeyframes = entry.getValue();
                    KeyframeChannel channel = null;

                    if (replay.props.get(id) instanceof BaseKeyframeFactoryValue<?> property && property.getFactory() == pastedKeyframes.factory)
                    {
                        channel = property.createTrack();
                    }
                    if (channel == null && FormUtils.getOrCreateValue(replay.form.get(), id) instanceof BaseKeyframeFactoryValue<?> formProperty && formProperty.getFactory() == pastedKeyframes.factory)
                    {
                        channel = replay.animation.getOrCreate(replay.form.get(), id);
                    }

                    if (channel == null)
                    {
                        continue;
                    }

                    float min = Integer.MAX_VALUE;

                    for (Keyframe kf : pastedKeyframes.keyframes)
                    {
                        min = Math.min(kf.getTick(), min);
                    }

                    for (Keyframe kf : pastedKeyframes.keyframes)
                    {
                        float finalTick = tick + (kf.getTick() - min) + randomOffset;
                        int idx = channel.insert(finalTick, kf.getValue());
                        Keyframe inserted = channel.get(idx);

                        inserted.copy(kf);
                        inserted.setTick(finalTick);
                    }

                    channel.sort();
                }
            }
        });

        UIOverlay.addOverlay(this.getContext(), offsetPanel);
    }

    private void openRandomTexturesOverlay()
    {
        List<Replay> selected = new ArrayList<>(this.getSelectedReplays());

        if (selected.size() < 2)
        {
            return;
        }

        UIFolderOverlayPanel panel = new UIFolderOverlayPanel(UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_TITLE, UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_DESCRIPTION, (folder) ->
        {
            this.applyRandomTextures(folder, selected, this.getContext());
        }).confirmLabel(UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_APPLY);

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private void applyRandomTextures(Link folder, List<Replay> replays, UIContext context)
    {
        if (folder == null || folder.source.isEmpty())
        {
            context.notifyError(UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_ERROR);

            return;
        }

        List<Link> textures = this.collectTextures(folder);

        if (textures.isEmpty())
        {
            context.notifyError(UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_ERROR);

            return;
        }

        int applied = 0;
        Random random = new Random();

        for (Replay replay : replays)
        {
            Form form = replay.form.get();

            if (form == null)
            {
                continue;
            }

            Form copy = FormUtils.copy(form);
            BaseValue property = FormUtils.getProperty(copy, "texture");

            if (property instanceof ValueLink valueLink)
            {
                valueLink.set(textures.get(random.nextInt(textures.size())));
                replay.form.set(copy);
                applied += 1;
            }
        }

        if (applied == 0)
        {
            context.notifyError(UIKeys.SCENE_REPLAYS_RANDOM_TEXTURES_ERROR);

            return;
        }

        this.updateFilmEditor();
    }

    private List<Link> collectTextures(Link folder)
    {
        List<Link> textures = new ArrayList<>();

        for (Link link : BBSMod.getProvider().getLinksFromPath(folder, false))
        {
            if (!link.path.endsWith("/") && (link.path.endsWith(".png") || GifFrames.isGif(link)))
            {
                textures.add(link);
            }
        }

        return textures;
    }

    private void processReplays()
    {
        Replay first = this.getSelectedReplayFirst();

        if (first == null)
        {
            return;
        }

        UIProcessReplaysOverlayPanel panel = new UIProcessReplaysOverlayPanel(this, first);

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private void offsetTimeReplays()
    {
        Replay first = this.getSelectedReplayFirst();

        if (first == null)
        {
            return;
        }

        UITextbox tick = new UITextbox((t) -> LAST_OFFSET = t);
        UIConfirmOverlayPanel panel = new UIConfirmOverlayPanel(UIKeys.SCENE_REPLAYS_CONTEXT_OFFSET_TIME_TITLE, UIKeys.SCENE_REPLAYS_CONTEXT_OFFSET_TIME_DESCRIPTION, (b) ->
        {
            if (b)
            {
                MathBuilder builder = new MathBuilder();
                int min = Integer.MAX_VALUE;

                builder.register("i");
                builder.register("o");

                IExpression parse = null;

                try
                {
                    parse = builder.parse(tick.getText());
                }
                catch (Exception e)
                {}

                List<Replay> selected = this.getSelectedReplaysInViewOrder();

                for (Replay replay : selected)
                {
                    int visibleI = this.getVisibleReplayIndex(replay);

                    if (visibleI < 0)
                    {
                        continue;
                    }

                    min = Math.min(min, visibleI);
                }

                if (min == Integer.MAX_VALUE)
                {
                    return;
                }

                for (Replay replay : selected)
                {
                    int visibleI = this.getVisibleReplayIndex(replay);

                    if (visibleI < 0)
                    {
                        continue;
                    }

                    builder.variables.get("i").set(visibleI);
                    builder.variables.get("o").set(visibleI - min);

                    float tickv = parse == null ? 0F : (float) parse.doubleValue();

                    BaseValue.edit(replay, (r) -> r.shift(tickv));
                }
            }
        });

        tick.setText(LAST_OFFSET);
        tick.tooltip(UIKeys.SCENE_REPLAYS_CONTEXT_OFFSET_TIME_EXPRESSION_TOOLTIP);
        tick.relative(panel.confirm).y(-1F, -5).w(1F).h(20);

        panel.confirm.w(1F, -10);
        panel.content.add(tick);

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    public void copyReplay()
    {
        MapType replays = new MapType();
        ListType replayList = new ListType();

        replays.put("replays", replayList);

        for (Replay replay : this.getSelectedReplays())
        {
            replayList.add(replay.toData());
        }

        Window.setClipboard(replays, "_CopyReplay");
    }

    public void pasteReplay(MapType data)
    {
        Film film = this.panel.getData();
        ListType replays = data.getList("replays");
        Replay last = null;

        for (BaseType replayType : replays)
        {
            Replay replay = film.replays.addReplay();

            BaseValue.edit(replay, (r) -> r.fromData(replayType));
            replay.category.set("");

            last = replay;
        }

        if (last != null)
        {
            this.refreshReplayList();
            this.update();
            this.panel.replayEditor.setReplay(last);
            this.scrollToReplay(last);
            this.updateFilmEditor();
        }
    }

    public void openFormEditor(ValueForm form, boolean editing, Consumer<Form> consumer)
    {
        UIElement target = this.panel;

        if (this.getRoot() != null)
        {
            target = this.getParentContainer();
        }
        UIFormPalette palette = UIFormPalette.open(target, editing, FormUtils.copy(form.get()), (f) ->
        {
            for (Replay replay : this.getSelectedReplays())
            {
                replay.form.set(FormUtils.copy(f));
            }

            this.updateFilmEditor();

            if (consumer != null)
            {
                consumer.accept(f);
            }
            else if (this.formConsumer != null)
            {
                this.formConsumer.accept(f);
            }
        });

        palette.updatable();
    }

    public void addReplay()
    {
        World world = Minecraft.getMinecraft().world;
        Camera camera = this.panel.getCamera();

        RayTraceResult blockHitResult = RayTracing.rayTrace(world, camera, 64F);
        Vec3d p = blockHitResult.hitVec;
        Vector3d position = new Vector3d(p.x, p.y, p.z);

        if (blockHitResult.typeOfHit == RayTraceResult.Type.MISS)
        {
            position.set(camera.getLookDirection()).mul(5F).add(camera.position);
        }

        this.addReplay(position, camera.rotation.x, camera.rotation.y + MathUtils.PI);
    }

    private void fromCamera(int duration)
    {
        Position position = new Position();
        Clips camera = this.panel.getData().camera;
        CameraClipContext context = new CameraClipContext();

        Film film = this.panel.getData();
        Replay replay = film.replays.addReplay();

        replay.category.set("");

        context.clips = camera;

        for (int i = 0; i < duration; i++)
        {
            context.clipData.clear();
            context.setup(i, 0F);

            for (Clip clip : context.clips.getClips(i))
            {
                context.apply(clip, position);
            }

            context.currentLayer = 0;

            float yaw = position.angle.yaw - 180;

            replay.props.x.createTrack().insert(i, position.point.x);
            replay.props.y.createTrack().insert(i, position.point.y);
            replay.props.z.createTrack().insert(i, position.point.z);
            replay.props.yaw.createTrack().insert(i, (double) yaw);
            replay.props.headYaw.createTrack().insert(i, (double) yaw);
            replay.props.bodyYaw.createTrack().insert(i, (double) yaw);
            replay.props.pitch.createTrack().insert(i, (double) position.angle.pitch);
        }

        this.refreshReplayList();
        this.update();
        this.panel.replayEditor.setReplay(replay);
        this.scrollToReplay(replay);
        this.updateFilmEditor();

        this.openFormEditor(replay.form, false, null);
    }

    private void fromModelBlock()
    {
        ArrayList<ModelBlockEntity> modelBlocks = new ArrayList<>(BBSRendering.capturedModelBlocks);
        UIModelBlockEntityList list = new UIModelBlockEntityList(null)
        {
            @Override
            protected String elementToString(UIContext context, int i, ModelBlockEntity element)
            {
                return element.getName();
            }
        };
        UISearchList<ModelBlockEntity> search = new UISearchList<>(list);
        UIConfirmOverlayPanel panel = new UIConfirmOverlayPanel(UIKeys.SCENE_REPLAYS_CONTEXT_FROM_MODEL_BLOCK_TITLE, IKey.EMPTY, (b) ->
        {
            if (b)
            {
                ModelBlockEntity modelBlock = list.getCurrentFirst();

                if (modelBlock != null)
                {
                    this.fromModelBlock(modelBlock);
                }
            }
        });

        modelBlocks.removeIf((modelBlock) -> !modelBlock.getProperties().isEnabled());
        modelBlocks.sort(Comparator.comparing(ModelBlockEntity::getName));

        for (ModelBlockEntity modelBlock : modelBlocks)
        {
            list.add(modelBlock);
        }

        list.background();
        panel.autoHeight(false);
        panel.message.setVisible(false);
        panel.confirm.w(1F, -UIConstants.SCROLL_PADDING * 2);
        search.relative(panel.content).xy(UIConstants.SCROLL_PADDING, UIConstants.SCROLL_PADDING).w(1F, -UIConstants.SCROLL_PADDING * 2).hTo(panel.confirm.area, -UIConstants.SCROLL_PADDING);
        panel.content.add(search);

        UIOverlay.addOverlay(this.getContext(), panel, 240, 300);
    }

    private void fromModelBlock(ModelBlockEntity modelBlock)
    {
        if (!modelBlock.getProperties().isEnabled())
        {
            return;
        }

        Film film = this.panel.getData();
        Replay replay = film.replays.addReplay();

        replay.category.set("");

        BlockPos blockPos = modelBlock.getPos();
        ModelProperties properties = modelBlock.getProperties();
        Transform transform = properties.getTransform().copy();
        Point relative = film.relativeCoordinates.get();
        double x = blockPos.getX() + transform.translate.x + 0.5D - relative.x;
        double y = blockPos.getY() + transform.translate.y - relative.y;
        double z = blockPos.getZ() + transform.translate.z + 0.5D - relative.z;

        transform.translate.set(0, 0, 0);

        replay.shadow.set(properties.isShadow());
        replay.form.set(FormUtils.copy(properties.getForm()));
        replay.props.x.set(x);
        replay.props.y.set(y);
        replay.props.z.set(z);

        if (!transform.isDefault())
        {
            if (
                transform.rotate.x == 0 && transform.rotate.z == 0 &&
                transform.scale.x == 1 && transform.scale.y == 1 && transform.scale.z == 1
            ) {
                double yaw = -Math.toDegrees(transform.rotate.y);

                replay.props.yaw.set(yaw);
                replay.props.headYaw.set(yaw);
                replay.props.bodyYaw.set(yaw);
            }
            else
            {
                AnchorForm form = new AnchorForm();
                BodyPart part = new BodyPart("");

                part.setForm(replay.form.get());
                form.transform.set(transform);
                form.parts.addBodyPart(part);

                replay.form.set(form);
            }
        }

        this.refreshReplayList();
        this.update();
        this.panel.replayEditor.setReplay(replay);
        this.scrollToReplay(replay);
        this.updateFilmEditor();

        properties.setEnabled(false);
        ClientNetwork.sendModelBlockForm(blockPos, modelBlock);
    }

    public void addReplay(Vector3d position, float pitch, float yaw)
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        Replay replay = film.replays.addReplay();
        Point relative = film.relativeCoordinates.get();

        replay.category.set("");
        replay.props.x.set(position.x - relative.x);
        replay.props.y.set(position.y - relative.y);
        replay.props.z.set(position.z - relative.z);

        replay.props.pitch.set((double) pitch);
        replay.props.yaw.set((double) yaw);
        replay.props.headYaw.set((double) yaw);
        replay.props.bodyYaw.set((double) yaw);

        this.refreshReplayList();
        this.update();
        this.panel.replayEditor.setReplay(replay);
        this.scrollToReplay(replay);
        this.updateFilmEditor();

        this.openFormEditor(replay.form, false, null);
    }

    public void updateFilmEditor()
    {
        this.panel.getController().createEntities();
        this.panel.getEditorState().markTracksChanged();
    }

    public void dupeReplay()
    {
        if (!this.hasReplaySelection())
        {
            return;
        }

        Replay last = null;

        for (Replay replay : this.getSelectedReplays())
        {
            Film film = this.panel.getData();
            Replay newReplay = film.replays.addReplay();

            newReplay.copy(replay);

            last = newReplay;
        }

        if (last != null)
        {
            this.refreshReplayList();
            this.update();
            this.panel.replayEditor.setReplay(last);
            this.scrollToReplay(last);
            this.updateFilmEditor();
        }
    }

    public void removeReplay()
    {
        if (!this.hasReplaySelection())
        {
            return;
        }

        Film film = this.panel.getData();
        List<Replay> removing = new ArrayList<>(this.getSelectedReplays());
        Replay focus = removing.get(0);
        int globalFocus = film.replays.getList().indexOf(focus);

        for (Replay replay : removing)
        {
            film.replays.remove(replay);
        }

        List<Replay> remaining = film.replays.getList();

        this.refreshReplayList();
        this.update();

        if (remaining.isEmpty())
        {
            this.panel.replayEditor.setReplay(null);
        }
        else
        {
            int idx = MathUtils.clamp(globalFocus, 0, remaining.size() - 1);
            Replay next = remaining.get(idx);

            this.panel.replayEditor.setReplay(next);
            this.scrollToReplay(next);
        }

        this.updateFilmEditor();
    }

    @Override
    protected String elementToString(UIContext context, int i, ReplayListEntry element)
    {
        if (element.isFolder())
        {
            return element.folderName;
        }

        int w = this.area.w - 20 - element.indent;

        return context.batcher.getFont().limitToWidth(element.replay.getName(), w);
    }

    @Override
    protected void renderElementPart(UIContext context, ReplayListEntry element, int i, int x, int y, boolean hover, boolean selected)
    {
        if (element.isFolder())
        {
            boolean collapsed = this.collapsedCategories.contains(Replay.normalizeCategory(element.folderName));

            context.batcher.icon(collapsed ? Icons.ARROW_RIGHT : Icons.ARROW_DOWN, x, y);

            super.renderElementPart(context, element, i, x + 12, y, hover, selected);

            return;
        }

        x += element.indent;

        Replay replay = element.replay;

        if (replay.enabled.get())
        {
            super.renderElementPart(context, element, i, x, y, hover, selected);
        }
        else
        {
            context.batcher.textShadow(this.elementToString(context, i, element), x + 4, y + (this.scroll.scrollItemSize - context.batcher.getFont().getHeight()) / 2, hover ? Colors.mulRGB(Colors.HIGHLIGHT, 0.75F) : Colors.GRAY);
        }

        Form form = replay.form.get();

        if (form != null)
        {
            int formX = x + this.area.w - 30;

            context.batcher.clip(formX, y, 40, 20, context);

            int formY = y - 10;

            FormUtilsClient.renderUI(form, context, formX, formY, formX + 40, formY + 40);

            context.batcher.unclip(context);

            if (replay.fp.get())
            {
                context.batcher.outlinedIcon(Icons.ARROW_UP, formX, formY + 20, 0.5F, 0.5F);
            }
        }
    }
}
