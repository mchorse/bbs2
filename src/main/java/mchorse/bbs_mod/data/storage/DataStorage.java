package mchorse.bbs_mod.data.storage;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.utils.AtomicFileWriter;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public abstract class DataStorage implements IDataStorage
{
    /**
     * Try reading a base data type from given input stream.
     */
    public static BaseType readFromStream(InputStream stream) throws IOException
    {
        DataInputStream dataInput = new DataInputStream(stream);

        char a = (char) dataInput.readByte();
        char b = (char) dataInput.readByte();
        char c = (char) dataInput.readByte();
        char d = (char) dataInput.readByte();

        String header = new String(new char[] {a, b, c, d});

        if (!header.equals("BBS1"))
        {
            throw new IllegalStateException("Given input stream has in invalid format! Header value is: " + header);
        }

        DataStorageReadContext context = new DataStorageReadContext(dataInput);

        context.read();

        BaseType type = BaseType.fromData(context);

        /* Reading through EOF also verifies the gzip checksum and trailer. */
        if (dataInput.read() != -1)
        {
            throw new IOException("Unexpected trailing data in BBS storage");
        }

        stream.close();

        return type;
    }

    /**
     * Write given base type to an output stream.
     */
    public static void writeToStream(OutputStream stream, BaseType type) throws IOException
    {
        DataOutputStream dataOutput = new DataOutputStream(stream);
        DataStorageWriteContext context = new DataStorageWriteContext(dataOutput);

        dataOutput.writeByte('B');
        dataOutput.writeByte('B');
        dataOutput.writeByte('S');
        dataOutput.writeByte('1');

        type.traverseKeys(context);
        context.write();

        BaseType.toData(context, type);

        stream.close();
    }

    @Override
    public BaseType read() throws IOException
    {
        BaseType type = null;

        try (InputStream inputStream = this.getInputStream())
        {
            type = readFromStream(inputStream);
        }

        return type;
    }

    protected abstract InputStream getInputStream() throws IOException;

    @Override
    public void write(BaseType type) throws IOException
    {
        this.writeStream((OutputStream stream) -> writeToStream(stream, type));
    }

    protected abstract void writeStream(AtomicFileWriter.Writer writer) throws IOException;
}
