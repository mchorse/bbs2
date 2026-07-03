package mchorse.bbs_mod.utils.resources;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.resources.Link;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Multiple resource location class
 * 
 * This bad boy allows constructing a single texture out of several 
 * {@link Link}s. It doesn't really make sense for other
 * types of resources beside pictures.
 */
public class MultiLink extends Link implements IWritableLink
{
    public List<FilteredLink> children = new ArrayList<>();

    public static MultiLink from(BaseType data)
    {
        ListType list = BaseType.isList(data) ? (ListType) data : null;

        if (list == null || list.size() == 0)
        {
            return null;
        }

        MultiLink multi = new MultiLink();

        try
        {
            multi.fromData(data);

            return multi;
        }
        catch (Exception e)
        {}

        return null;
    }

    public MultiLink(String resourceName)
    {
        this();
        this.children.add(new FilteredLink(LinkUtils.create(resourceName)));
    }

    public MultiLink(String resourceDomainIn, String resourcePathIn)
    {
        this();
        this.children.add(new FilteredLink(LinkUtils.create(resourceDomainIn, resourcePathIn)));
    }

    public MultiLink()
    {
        super("multi", "texture");
    }

    /**
     * Snapshot this multi-link's identity from its current children. A multi-link is used
     * as a texture cache key, so this must be called after its children change for the edit
     * to take effect (a fresh texture then gets built for the new identity). The hash is
     * derived purely from the children, staying consistent with {@link #equals(Object)}.
     */
    public void recalculateId()
    {
        this.hash = this.children.hashCode();
    }

    @Override
    public boolean equals(Object obj)
    {
        if (obj instanceof MultiLink)
        {
            MultiLink multi = (MultiLink) obj;

            return Objects.equals(this.children, multi.children);
        }

        return super.equals(obj);
    }

    @Override
    public int hashCode()
    {
        if (this.hash == null)
        {
            this.recalculateId();
        }

        return this.hash;
    }

    @Override
    public BaseType toData()
    {
        ListType list = new ListType();

        for (FilteredLink child : this.children)
        {
            BaseType element = child.toData();

            if (element != null)
            {
                list.add(element);
            }
        }

        return list;
    }

    @Override
    public void fromData(BaseType element)
    {
        ListType array = (ListType) element;

        for (int i = 0; i < array.size(); i++)
        {
            FilteredLink location = FilteredLink.from(array.get(i));

            if (location != null)
            {
                this.children.add(location);
            }
        }
    }

    @Override
    public Link copy()
    {
        MultiLink newMulti = new MultiLink();

        for (FilteredLink child : this.children)
        {
            newMulti.children.add(child.copy());
        }

        return newMulti;
    }
}