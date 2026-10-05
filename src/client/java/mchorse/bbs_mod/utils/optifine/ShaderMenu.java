package mchorse.bbs_mod.utils.optifine;

import java.util.List;
import java.util.Map;

public class ShaderMenu
{
    public static final String MAIN_SCREEN = "";

    public final Screen mainScreen;
    public final Map<String, Screen> subScreens;

    public ShaderMenu(Screen mainScreen, Map<String, Screen> subScreens)
    {
        this.mainScreen = mainScreen;
        this.subScreens = subScreens;
    }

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
