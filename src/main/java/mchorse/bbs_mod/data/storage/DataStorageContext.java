package mchorse.bbs_mod.data.storage;

import java.util.HashMap;
import java.util.Map;

public class DataStorageContext
{
    protected Map<String, Integer> keyMap;
    protected Map<Integer, String> intMap;
    protected int index;
    protected KeyType type = KeyType.BYTE;

    public String getKey(int index)
    {
        return this.intMap == null ? null : this.intMap.get(index);
    }

    public int getIndex(String key)
    {
        return this.keyMap == null ? -1 : this.keyMap.get(key);
    }

    public void put(String key)
    {
        if (this.keyMap == null)
        {
            this.keyMap = new HashMap<>();
        }

        if (!this.keyMap.containsKey(key))
        {
            this.keyMap.put(key, this.index);
            this.index += 1;
        }
    }
}