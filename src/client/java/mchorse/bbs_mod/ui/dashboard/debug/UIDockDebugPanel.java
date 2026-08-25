package mchorse.bbs_mod.ui.dashboard.debug;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.ui.layout.EditorLayoutNode;
import mchorse.bbs_mod.settings.values.ui.layout.EditorLayoutUtils;
import mchorse.bbs_mod.settings.values.ui.layout.StackNode;
import mchorse.bbs_mod.settings.values.ui.layout.SplitterNode;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.dashboard.utils.UILayoutCoordinator;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.layout.ILayoutSource;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.presets.UICopyPasteController;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.presets.PresetManager;
import mchorse.bbs_mod.graphics.window.Window;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Dockable-layout sandbox (dev): four quote panels, default single {@link StackNode}.
 * Unlock the layout (top-right) to drag tabs into splits; RMB lock for presets/reset.
 */
public class UIDockDebugPanel extends UIElement
{
    private static final String[] PANEL_IDS = { "q1", "q2", "q3", "q4" };

    private static final String[] QUOTES = {
        "The code is more what you'd call guidelines than actual rules.",
        "It compiles? Ship it. (We can always hotswap later.)",
        "There are only two hard things: cache invalidation and naming things.",
        "Make it work, make it right, make it fast — in that order."
    };

    private static final PresetManager PRESETS = new PresetManager(BBSMod.getSettingsPath("presets/debug_layouts"));

    private final UIElement editor = new UIElement();
    private final UILayoutCoordinator layoutCoordinator;
    private final MemoryLayoutSource layoutSource = new MemoryLayoutSource();

    public UIDockDebugPanel()
    {
        super();

        this.editor.full(this);

        this.layoutCoordinator = new UILayoutCoordinator(this, this.editor)
            .source(this.layoutSource)
            .gate(() -> true)
            .addPanel(PANEL_IDS[0], this.quotePanel(QUOTES[0]), Icons.BOOKMARK, IKey.constant("Quote 1"))
            .addPanel(PANEL_IDS[1], this.quotePanel(QUOTES[1]), Icons.BUBBLE, IKey.constant("Quote 2"))
            .addPanel(PANEL_IDS[2], this.quotePanel(QUOTES[2]), Icons.CODE, IKey.constant("Quote 3"))
            .addPanel(PANEL_IDS[3], this.quotePanel(QUOTES[3]), Icons.HELP, IKey.constant("Quote 4"))
            .presets(new UICopyPasteController(PRESETS, "_CopyDebugDockLayout")
                .supplier(this::getLayoutPresetData)
                .consumer(this::applyLayoutFromPreset))
            .reset(this::resetLayout);

        this.layoutCoordinator.mount();

        UIIcon lock = this.layoutCoordinator.getLayoutLock();
        lock.relative(this).x(1F, -24).y(4).wh(20, 20);
        lock.tooltip(IKey.constant("Lock / unlock layout (RMB: presets, reset)"));

        this.add(this.editor, lock);

        this.keys().register(Keys.FILM_CONTROLLER_CYCLE_TABS, () ->
        {
            if (this.layoutCoordinator.cycleDockStackTab(Window.isShiftPressed() ? -1 : 1))
            {
                UIUtils.playClick();
            }
        });
    }

    private UIElement quotePanel(String quote)
    {
        UIElement shell = new UIElement();
        UILabel label = UI.label(IKey.constant(quote))
            .color(Colors.WHITE)
            .labelAnchor(0.5F, 0.5F);

        label.full(shell);
        shell.add(label);

        return shell;
    }

    private MapType getLayoutPresetData()
    {
        MapType data = new MapType();

        data.put("debug_layout", this.layoutCoordinator.getLayoutRoot().toData());

        return data;
    }

    private void applyLayoutFromPreset(MapType data, int mouseX, int mouseY)
    {
        BaseType layoutData = data.get("debug_layout");

        if (layoutData == null)
        {
            return;
        }

        this.layoutCoordinator.applyLayoutRoot(EditorLayoutUtils.fromData(layoutData));
    }

    private void resetLayout()
    {
        this.layoutCoordinator.resetLayout();
    }

    @Override
    public void resize()
    {
        super.resize();

        if (this.layoutCoordinator != null)
        {
            this.layoutCoordinator.relayout();
        }
    }

    /**
     * In-memory layout root for the demo (not written to BBS settings).
     * Default: all four quote panels in one tab stack.
     */
    private static class MemoryLayoutSource implements ILayoutSource
    {
        private final BaseValue value = new ValueBoolean("debug_dock_layout", false);
        private EditorLayoutNode root = defaultRoot();
        private final List<SplitterNode> splitters = new ArrayList<>();

        private static EditorLayoutNode defaultRoot()
        {
            return new StackNode(Arrays.asList(PANEL_IDS), PANEL_IDS[0]);
        }

        {
            EditorLayoutUtils.collectSplitters(this.root, this.splitters);
        }

        @Override
        public BaseValue value()
        {
            return this.value;
        }

        @Override
        public EditorLayoutNode getRoot()
        {
            return this.root;
        }

        @Override
        public void setRoot(EditorLayoutNode root)
        {
            this.root = root == null ? defaultRoot() : root;
            this.splitters.clear();
            EditorLayoutUtils.collectSplitters(this.root, this.splitters);
        }

        @Override
        public List<SplitterNode> getSplitters()
        {
            return this.splitters;
        }

        @Override
        public List<SplitterNode> getSplittersForWrite()
        {
            return this.splitters;
        }

        @Override
        public EditorLayoutNode getDefault()
        {
            return defaultRoot();
        }
    }
}
