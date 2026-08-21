package mchorse.bbs_mod.data.storage;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashMap;

public class DataStorageReadContext extends DataStorageContext
{
    public final DataInputStream in;

    public DataStorageReadContext(DataInputStream in)
    {
        this.in = in;
    }

    public void read() throws IOException
    {
        this.intMap = new HashMap<>();
        this.type = KeyType.from(this.in.readByte());

        int c = this.type.read(this.in);

        for (int i = 0; i < c; i++)
        {
            this.intMap.put(this.type.read(this.in), this.in.readUTF());
        }
    }

    public String readKey() throws IOException
    {
        return this.getKey(this.type.read(this.in));
    }
}