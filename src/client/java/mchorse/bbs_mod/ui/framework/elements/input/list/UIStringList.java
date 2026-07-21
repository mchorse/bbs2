package mchorse.bbs_mod.ui.framework.elements.input.list;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.NaturalOrderComparator;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

public class UIStringList extends UIList<String>
{
    public static final int DEFAULT_HEIGHT = UIConstants.LIST_ITEM_HEIGHT;

    /** Optional display transform (e.g. hierarchy-indented bone labels): affects only what is
     *  rendered and what the built-in filter matches — values, selection and callbacks keep
     *  the raw element. Null renders elements as they are. */
    private Function<String, String> displayNames;

    public UIStringList(Consumer<List<String>> callback)
    {
        super(callback);

        this.scroll.scrollItemSize = DEFAULT_HEIGHT;
    }

    public UIStringList displayNames(Function<String, String> displayNames)
    {
        this.displayNames = displayNames;

        return this;
    }

    @Override
    protected boolean sortElements()
    {
        this.list.sort((a, b) -> NaturalOrderComparator.compare(true, a, b));

        return true;
    }

    @Override
    protected String elementToString(UIContext context, int i, String element)
    {
        return this.displayNames == null ? element : this.displayNames.apply(element);
    }
}