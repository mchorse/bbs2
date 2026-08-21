package mchorse.bbs_mod.data.storage;

import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class DataStorageWriteContext extends DataStorageContext
{
    public final DataOutputStream out;

    public DataStorageWriteContext(DataOutputStream out)
    {
        this.out = out;
    }

    public void write() throws IOException
    {
        if (this.keyMap == null)
        {
            this.keyMap = new HashMap<>();
        }

        if (this.keyMap.size() < 256)
        {
            this.type = KeyType.BYTE;
        }
        else if (this.keyMap.size() < 65536)
        {
            this.type = KeyType.SHORT;
        }
        else
        {
            this.type = KeyType.INT;
        }

        this.out.writeByte(this.type.type);
        this.type.write(this.out, this.keyMap.size());

        for (Map.Entry<String, Integer> entry : this.keyMap.entrySet())
        {
            this.type.write(this.out, entry.getValue());
            this.out.writeUTF(entry.getKey());
        }
    }

    public void writeIndex(String key) throws IOException
    {
        this.type.write(this.out, this.getIndex(key));
    }
}