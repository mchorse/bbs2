package mchorse.bbs_mod.ui.film.clips.shader;

import mchorse.bbs_mod.camera.clips.misc.CurveClip;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.clips.UICurveClip;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.resizers.layout.GridResizer;
import mchorse.bbs_mod.utils.optifine.ShaderMenu;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public class UIShaderOptionPicker extends UIOverlayPanel
{
    private static final int GRID_MARGIN = 4;
    private static final int GRID_PADDING = UIConstants.SCROLL_PADDING;
    private static final int COLUMN_WIDTH = 210;
    private static final int ICONS_WIDTH = 20;
    private static final int TITLE_HEIGHT = 20;
    private static final int MAX_WIDTH = 680;
    private static final int MIN_HEIGHT = 80;
    private static final int MAX_CONTENT_HEIGHT = 300;

    private final ShaderMenu menu;
    private final ShaderMenu.Screen builtInScreen;
    private final Map<String, String> lang;
    private final Set<String> addedCurveIds;
    private final Consumer<String> onAddCurveId;
    private final Runnable openLegacy;

    private final UIScrollView gridView;
    private final GridResizer gridResizer;
    private final UIIcon back;
    private final UIIcon builtIn;
    private final UIIcon legacy;

    private final Deque<ShaderMenu.Screen> stack = new ArrayDeque<>();

    private static ShaderMenu.Screen createBuiltInScreen()
    {
        List<ShaderMenu.Cell> cells = new ArrayList<>();

        for (String id : UICurveClip.BUILT_IN_CURVES)
        {
            cells.add(ShaderMenu.Cell.option(id, false, false, true, null));
        }

        return new ShaderMenu.Screen("", 1, cells);
    }

    public UIShaderOptionPicker(ShaderMenu menu, Map<String, String> lang, Set<String> addedCurveIds, Consumer<String> onAddCurveId, Runnable openLegacy)
    {
        super(UIKeys.CAMERA_PANELS_CURVE_SHADER_TITLE);

        this.menu = menu;
        this.builtInScreen = createBuiltInScreen();
        this.lang = lang;
        this.addedCurveIds = new HashSet<>(addedCurveIds);
        this.onAddCurveId = onAddCurveId;
        this.openLegacy = openLegacy;

        this.gridView = new UIScrollView();
        this.gridResizer = this.gridView.grid(GRID_MARGIN);
        this.gridResizer.padding(GRID_PADDING).height(UIShaderOptionCell.CELL_HEIGHT);
        this.gridView.scroll.scrollSpeed = 20;
        this.gridView.full(this.content);

        this.back = new UIIcon(Icons.MOVE_LEFT, (b) -> this.pop());
        this.back.tooltip(UIKeys.CAMERA_PANELS_CURVE_SHADER_BACK);
        this.builtIn = new UIIcon(Icons.CURVES, (b) -> this.pushScreen(this.builtInScreen));
        this.builtIn.tooltip(UIKeys.CAMERA_PANELS_CURVE_BUILT_IN);
        this.legacy = new UIIcon(Icons.LIST, (b) ->
        {
            this.close();
            this.openLegacy.run();
        });
        this.legacy.tooltip(UIKeys.CAMERA_PANELS_CURVE_SHADER_LEGACY);

        this.content.add(this.gridView);
        this.icons.add(this.back, this.builtIn, this.legacy);

        this.stack.push(menu == null ? this.builtInScreen : menu.mainScreen);
        this.rebuild();
    }

    private void pushScreen(ShaderMenu.Screen screen)
    {
        if (this.stack.peek() != screen)
        {
            this.stack.push(screen);
            this.rebuild();
        }
    }

    private void pop()
    {
        if (this.stack.size() > 1)
        {
            this.stack.pop();
            this.rebuild();
        }
    }

    private void rebuild()
    {
        ShaderMenu.Screen screen = this.stack.peek();

        this.gridView.removeAll();

        if (screen != null)
        {
            this.gridResizer.items(Math.max(1, screen.columnCount));

            for (ShaderMenu.Cell cell : screen.cells)
            {
                this.gridView.add(this.createCell(cell));
            }
        }

        this.title.label = this.screenTitle(screen);
        this.back.setVisible(this.stack.size() > 1);
        this.builtIn.setEnabled(screen != this.builtInScreen);
        this.gridView.scroll.scrollTo(0);

        if (this.hasParent())
        {
            this.h(this.preferredHeight(screen));
            this.getParent().resize();
        }
    }

    /* === Content-fit sizing (passed to UIOverlay.addOverlay by the caller) === */

    public int preferredWidth()
    {
        int columns = this.menu == null ? 2 : Math.max(1, this.menu.mainScreen.columnCount);
        int content = columns * COLUMN_WIDTH + (columns - 1) * GRID_MARGIN + GRID_PADDING * 2;

        return Math.min(MAX_WIDTH, content + ICONS_WIDTH);
    }

    public int preferredHeight()
    {
        return this.preferredHeight(this.stack.peek());
    }

    private int preferredHeight(ShaderMenu.Screen screen)
    {
        int columns = screen == null ? 1 : Math.max(1, screen.columnCount);
        int count = screen == null ? 0 : screen.cells.size();
        int rows = Math.max(1, (count + columns - 1) / columns);
        int content = rows * UIShaderOptionCell.CELL_HEIGHT + (rows - 1) * GRID_MARGIN + GRID_PADDING * 2;

        return Math.max(MIN_HEIGHT, TITLE_HEIGHT + Math.min(MAX_CONTENT_HEIGHT, content));
    }

    private UIShaderOptionCell createCell(ShaderMenu.Cell cell)
    {
        UIShaderOptionCell element = new UIShaderOptionCell(cell, this::onCellActivate);

        element.label(this.cellLabel(cell));
        element.value(this.cellValue(cell));

        if (cell.type == ShaderMenu.CellType.OPTION && cell.optionId != null)
        {
            element.added(this.addedCurveIds.contains(this.curveId(cell)));
        }

        return element;
    }

    private void onCellActivate(UIShaderOptionCell element)
    {
        ShaderMenu.Cell cell = element.cell;

        if (cell.type == ShaderMenu.CellType.LINK)
        {
            if (this.menu != null && cell.targetScreenId != null && this.menu.getScreen(cell.targetScreenId) != null)
            {
                this.pushScreen(this.menu.getScreen(cell.targetScreenId));
            }
        }
        else if (cell.type == ShaderMenu.CellType.OPTION && cell.curvable && cell.optionId != null)
        {
            String id = this.curveId(cell);

            if (this.addedCurveIds.add(id))
            {
                this.onAddCurveId.accept(id);
                element.added(true);
            }
        }
    }

    private String curveId(ShaderMenu.Cell cell)
    {
        return this.stack.peek() == this.builtInScreen ? cell.optionId : CurveClip.SHADER_CURVES_PREFIX + cell.optionId;
    }

    private IKey screenTitle(ShaderMenu.Screen screen)
    {
        if (screen == this.builtInScreen)
        {
            return UIKeys.CAMERA_PANELS_CURVE_BUILT_IN;
        }

        if (screen == null || screen.id.isEmpty())
        {
            return UIKeys.CAMERA_PANELS_CURVE_SHADER_TITLE;
        }

        return IKey.constant(this.lang.getOrDefault("screen." + screen.id, screen.id));
    }

    private String cellLabel(ShaderMenu.Cell cell)
    {
        if (this.stack.peek() == this.builtInScreen)
        {
            return UICurveClip.curveLabel(cell.optionId).get();
        }

        switch (cell.type)
        {
            case OPTION:
                return this.lang.getOrDefault("option." + cell.optionId, cell.optionId);
            case LINK:
                return this.lang.getOrDefault("screen." + cell.targetScreenId, cell.targetScreenId);
            case PROFILE:
                return UIKeys.CAMERA_PANELS_CURVE_SHADER_PROFILE.get();
            default:
                return "";
        }
    }

    private String cellValue(ShaderMenu.Cell cell)
    {
        if (this.stack.peek() == this.builtInScreen)
        {
            return "";
        }

        if (cell.type == ShaderMenu.CellType.PROFILE)
        {
            return cell.profileName == null
                ? UIKeys.CAMERA_PANELS_CURVE_SHADER_PROFILE_CUSTOM.get()
                : this.lang.getOrDefault("profile." + cell.profileName, cell.profileName);
        }

        if (cell.type != ShaderMenu.CellType.OPTION)
        {
            return "";
        }

        if (cell.booleanOption)
        {
            return ("true".equals(cell.currentValue) ? UIKeys.CAMERA_PANELS_CURVE_SHADER_ON : UIKeys.CAMERA_PANELS_CURVE_SHADER_OFF).get();
        }

        /* String option: prefix + localized value + suffix, mirroring Iris' StringElementWidget. */
        String value = cell.currentValue == null ? "" : cell.currentValue;
        String prefix = this.lang.getOrDefault("prefix." + cell.optionId, "");
        String suffix = this.lang.getOrDefault("suffix." + cell.optionId, "");
        String localized = this.lang.getOrDefault("value." + cell.optionId + "." + value, value);

        return prefix + localized + suffix;
    }
}
