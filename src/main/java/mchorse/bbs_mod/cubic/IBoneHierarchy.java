package mchorse.bbs_mod.cubic;

import mchorse.bbs_mod.utils.NaturalOrderComparator;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public interface IBoneHierarchy
{
    public Collection<String> getRootGroupKeys();

    public Collection<String> getDirectChildrenKeys(String key);

    public String getParentGroupKey(String key);

    public default List<String> getGroupKeysInHierarchyOrder()
    {
        List<String> out = new ArrayList<>();

        for (String root : this.getRootGroupKeys())
        {
            this.collectGroupAndDescendants(root, out);
        }

        return out;
    }

    public default List<String> getSortedGroupKeysInHierarchyOrder()
    {
        List<String> out = new ArrayList<>();
        List<String> roots = new ArrayList<>(this.getRootGroupKeys());

        roots.sort((a, b) -> NaturalOrderComparator.compare(true, a, b));

        for (String root : roots)
        {
            this.collectGroupAndDescendantsSorted(root, out);
        }

        return out;
    }

    default void collectGroupAndDescendantsSorted(String name, List<String> out)
    {
        out.add(name);

        List<String> children = new ArrayList<>(this.getDirectChildrenKeys(name));

        children.sort((a, b) -> NaturalOrderComparator.compare(true, a, b));

        for (String child : children)
        {
            this.collectGroupAndDescendantsSorted(child, out);
        }
    }

    public default String getGroupDisplayName(String key)
    {
        return key;
    }

    default void collectGroupAndDescendants(String name, List<String> out)
    {
        out.add(name);
        for (String child : this.getDirectChildrenKeys(name))
        {
            this.collectGroupAndDescendants(child, out);
        }
    }

    public default Collection<String> getAllChildrenKeys(String key)
    {
        List<String> children = new ArrayList<>();

        for (String child : this.getDirectChildrenKeys(key))
        {
            this.collectGroupAndDescendants(child, children);
        }

        return children;
    }

    public default Collection<String> getAdjacentGroups(String key)
    {
        String parent = this.getParentGroupKey(key);

        return parent == null || parent.isEmpty() ? this.getRootGroupKeys() : this.getDirectChildrenKeys(parent);
    }

    public default Collection<String> getHierarchyGroups(String key)
    {
        List<String> groups = new ArrayList<>();

        while (key != null && !key.isEmpty())
        {
            groups.add(key);
            key = this.getParentGroupKey(key);
        }

        return groups;
    }
}
