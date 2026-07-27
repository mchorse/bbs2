package mchorse.bbs_mod.ui.dashboard.utils;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.ui.layout.EditorLayoutNode;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.layout.ILayoutSource;
import mchorse.bbs_mod.ui.framework.elements.layout.UIDockLayout;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.presets.UICopyPasteController;

import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * The layout-management chrome that data-dashboard panels share around a {@link UIDockLayout}:
 * the lock/unlock top-bar button (with its presets/reset context menu) and the copy/paste
 * presets controller. The panel supplies the dock's layout source, its panels, the presets
 * backend and the reset action (fluently); this owns the dock, the lock button and the menu.
 *
 * <p>Both the film editor (through {@code FilmLayoutCoordinator}, which adds its camera/replay
 * two-layout binding and separate-layouts toggle) and the particle editor use this, so the
 * dock/lock/presets boilerplate lives here once.</p>
 */
public class UILayoutCoordinator
{
    private final UIElement host;
    private final UIElement editor;
    private final UIDockLayout dock;

    /* Layout control: click toggles the lock, right-click opens presets/[extra]/reset */
    private final UIIcon layoutLock;

    private UICopyPasteController presets;
    private Runnable resetAction = () -> {};
    private Consumer<ContextMenuManager> extraMenuActions;

    /**
     * @param host   element used to resolve the {@link UIContext} for the presets overlay.
     * @param editor element the dock mounts into (usually the panel's editor area).
     */
    public UILayoutCoordinator(UIElement host, UIElement editor)
    {
        this.host = host;
        this.editor = editor;

        this.dock = new UIDockLayout();
        this.dock.full(editor);

        this.layoutLock = new UIIcon(() -> this.dock.isLocked() ? Icons.LOCKED : Icons.UNLOCKED, (b) -> this.dock.toggleLock());
        this.layoutLock.context(this::fillLayoutContextMenu);
    }

    /* Fluent configuration (mirrors the dock's own builder) */

    public UILayoutCoordinator source(ILayoutSource source)
    {
        this.dock.source(source);

        return this;
    }

    public UILayoutCoordinator gate(Supplier<Boolean> gate)
    {
        this.dock.gate(gate);

        return this;
    }

    public UILayoutCoordinator ensure(UnaryOperator<EditorLayoutNode> ensureFn)
    {
        this.dock.ensure(ensureFn);

        return this;
    }

    public UILayoutCoordinator onChanged(Runnable onChanged)
    {
        this.dock.onChanged(onChanged);

        return this;
    }

    public UILayoutCoordinator onSplitterDragEnd(Runnable onSplitterDragEnd)
    {
        this.dock.onSplitterDragEnd(onSplitterDragEnd);

        return this;
    }

    public UILayoutCoordinator addPanel(String id, UIElement panel, Icon icon, IKey label)
    {
        this.dock.addPanel(id, panel, icon, label);

        return this;
    }

    /** The presets controller backing the lock menu's "presets" action. */
    public UILayoutCoordinator presets(UICopyPasteController presets)
    {
        this.presets = presets;

        return this;
    }

    /** The lock menu's "reset" action (each panel resets its own layout backend). */
    public UILayoutCoordinator reset(Runnable resetAction)
    {
        this.resetAction = resetAction;

        return this;
    }

    /** Extra actions inserted into the lock menu between presets and reset (e.g. the film's separate-layouts toggle). */
    public UILayoutCoordinator extraMenu(Consumer<ContextMenuManager> extraMenuActions)
    {
        this.extraMenuActions = extraMenuActions;

        return this;
    }

    /**
     * Build the dock's element tree and attach it to the editor. Call this after the owner has
     * stored the coordinator, because {@link UIDockLayout#mount()} eagerly fires the
     * {@code onChanged} callback, which may route back through the owner into this coordinator.
     */
    public void mount()
    {
        this.dock.mount();
        this.editor.add(this.dock);
    }

    /* Runtime API */

    public UIIcon getLayoutLock()
    {
        return this.layoutLock;
    }

    public boolean isLocked()
    {
        return this.dock.isLocked();
    }

    /** The lock button's top-bar tooltip label (locked/unlocked). */
    public String getLockLabel()
    {
        return (this.dock.isLocked() ? UIKeys.FILM_LAYOUT_UNLOCK : UIKeys.FILM_LAYOUT_LOCK).get();
    }

    /** Recompute the dock flex tree (after a resize, layout switch or data load). */
    public void relayout()
    {
        this.dock.setupFlex(true);
    }

    public boolean cycleDockStackTab(int offset)
    {
        return this.dock.cycleDockStackTab(offset);
    }

    public void activatePanel(String id)
    {
        this.dock.activatePanel(id);
    }

    public boolean isPanelActive(String id)
    {
        return this.dock.isPanelActive(id);
    }

    public void refresh()
    {
        this.dock.refresh();
    }

    public void resetLayout()
    {
        this.dock.resetLayout();
    }

    public EditorLayoutNode getLayoutRoot()
    {
        return this.dock.getLayoutRoot();
    }

    public void applyLayoutRoot(EditorLayoutNode root)
    {
        this.dock.applyLayoutRoot(root);
    }

    /**
     * The lock/unlock button's context menu: the remaining layout actions (presets, any
     * panel-specific extras, reset) live here instead of as their own top-bar icons.
     */
    private void fillLayoutContextMenu(ContextMenuManager menu)
    {
        menu.action(Icons.LAYOUT, UIKeys.FILM_LAYOUT_PRESETS, this::openLayoutPresetsMenu);

        if (this.extraMenuActions != null)
        {
            this.extraMenuActions.accept(menu);
        }

        menu.action(Icons.REFRESH, UIKeys.FILM_LAYOUT_RESET, this.resetAction);
    }

    private void openLayoutPresetsMenu()
    {
        UIContext context = this.host.getContext();

        this.presets.openPresets(context, context.mouseX, context.mouseY);
    }
}
