package mchorse.bbs_mod.data.storage;

import mchorse.bbs_mod.utils.AtomicFileWriter;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

public class DataFileStorage extends DataStorage
{
    protected File file;

    public DataFileStorage(File file)
    {
        this.file = file;
    }

    public File getFile()
    {
        return this.file;
    }

    @Override
    protected InputStream getInputStream() throws IOException
    {
        return new FileInputStream(this.file);
    }

    @Override
    protected void writeStream(AtomicFileWriter.Writer writer) throws IOException
    {
        AtomicFileWriter.write(this.file, writer);
    }
}
