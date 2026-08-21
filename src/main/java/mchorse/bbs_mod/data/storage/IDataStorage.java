package mchorse.bbs_mod.data.storage;

import mchorse.bbs_mod.data.types.BaseType;

import java.io.IOException;

public interface IDataStorage
{
    public BaseType read() throws IOException;

    public void write(BaseType type) throws IOException;
}