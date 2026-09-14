package mchorse.bbs_mod.data.storage;

import mchorse.bbs_mod.utils.AtomicFileWriter;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public class DataGzipStorage extends DataStorage
{
    private DataStorage storage;

    public DataGzipStorage(DataStorage storage)
    {
        this.storage = storage;
    }

    @Override
    protected InputStream getInputStream() throws IOException
    {
        InputStream stream = this.storage.getInputStream();

        try
        {
            return new GZIPInputStream(stream);
        }
        catch (IOException | RuntimeException e)
        {
            try
            {
                stream.close();
            }
            catch (IOException suppressed)
            {
                e.addSuppressed(suppressed);
            }

            throw e;
        }
    }

    @Override
    protected void writeStream(AtomicFileWriter.Writer writer) throws IOException
    {
        this.storage.writeStream((OutputStream stream) ->
        {
            try (GZIPOutputStream gzip = new GZIPOutputStream(stream))
            {
                writer.write(gzip);
            }
        });
    }
}
