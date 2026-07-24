package mchorse.bbs_mod.utils.iris;

import java.util.List;
import java.util.Map;

/**
 * Neutral, Iris-free snapshot of a shader pack's options menu.
 *
 * <p>Built by {@link IrisUtils#buildShaderMenu()} from Iris' {@code OptionMenuContainer}, this model
 * lets the BBS UI mirror the layout and UX of the Iris shader-options menu (screens, columns,
 * sliders, toggles, sub-page links, profiles) without dragging Iris classes into the UI layer. Each
 * option cell also carries a {@link Cell#curvable} flag, cross-referenced against
 * {@link ShaderCurves#variableMap}, so the picker can tell animatable options apart from context.</p>
 */
public class ShaderMenu
{
    /** Sentinel id of the root screen (Iris' main screen has no key). */
    public static final String MAIN_SCREEN = "";

    public final Screen mainScreen;
    public final Map<String, Screen> subScreens;

    public ShaderMenu(Screen mainScreen, Map<String, Screen> subScreens)
    {
        this.mainScreen = mainScreen;
        this.subScreens = subScreens;
    }

    /**
     * Resolve a screen by id. {@code null}/empty/{@link #MAIN_SCREEN} returns the root screen; any
     * other id is looked up among the sub-screens (may return {@code null}).
     */
    public Screen getScreen(String id)
    {
        if (id == null || id.isEmpty())
        {
            return this.mainScreen;
        }

        return this.subScreens.get(id);
    }

    public enum CellType
    {
        EMPTY, OPTION, LINK, PROFILE
    }

    /**
     * A single screen: an ordered list of {@link Cell cells} laid out across {@link #columnCount}
     * columns, mirroring the order Iris uses (including {@link CellType#EMPTY} separators).
     */
    public static class Screen
    {
        public final String id;
        public final int columnCount;
        public final List<Cell> cells;

        public Screen(String id, int columnCount, List<Cell> cells)
        {
            this.id = id;
            this.columnCount = columnCount;
            this.cells = cells;
        }
    }

    /**
     * A single menu cell. Field relevance depends on {@link #type}; use the static factories.
     */
    public static class Cell
    {
        public final CellType type;

        /* OPTION */
        public final String optionId;
        public final boolean slider;
        public final boolean booleanOption;
        public final boolean curvable;
        public final String currentValue;

        /* LINK */
        public final String targetScreenId;

        /* PROFILE */
        public final String profileName;

        private Cell(CellType type, String optionId, boolean slider, boolean booleanOption, boolean curvable, String currentValue, String targetScreenId, String profileName)
        {
            this.type = type;
            this.optionId = optionId;
            this.slider = slider;
            this.booleanOption = booleanOption;
            this.curvable = curvable;
            this.currentValue = currentValue;
            this.targetScreenId = targetScreenId;
            this.profileName = profileName;
        }

        public static Cell empty()
        {
            return new Cell(CellType.EMPTY, null, false, false, false, null, null, null);
        }

        public static Cell option(String optionId, boolean slider, boolean booleanOption, boolean curvable, String currentValue)
        {
            return new Cell(CellType.OPTION, optionId, slider, booleanOption, curvable, currentValue, null, null);
        }

        public static Cell link(String targetScreenId)
        {
            return new Cell(CellType.LINK, null, false, false, false, null, targetScreenId, null);
        }

        public static Cell profile(String profileName)
        {
            return new Cell(CellType.PROFILE, null, false, false, false, null, null, profileName);
        }
    }
}
