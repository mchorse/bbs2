package mchorse.bbs_mod.audio;

import java.io.EOFException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public abstract class BinaryReader
{
    public byte[] buf = new byte[4];

    private static int readBytes(InputStream stream, byte[] buffer, int length) throws Exception
    {
        int offset = 0;

        while (offset < length)
        {
            int count = stream.read(buffer, offset, length - offset);

            if (count < 0)
            {
                break;
            }

            if (count == 0)
            {
                int value = stream.read();

                if (value < 0)
                {
                    break;
                }

                buffer[offset++] = (byte) value;
            }
            else
            {
                offset += count;
            }
        }

        return offset;
    }

    public static int b2i(byte b0, byte b1, byte b2, byte b3)
    {
        return (b0 & 0xff) | ((b1 & 0xff) << 8) | ((b2 & 0xff) << 16) | ((b3 & 0xff) << 24);
    }

    public int fourChars(char c0, char c1, char c2, char c3)
    {
        return ((c3 << 24) & 0xff000000) | ((c2 << 16) & 0x00ff0000) | ((c1 << 8) & 0x0000ff00) | (c0 & 0x000000ff);
    }

    public int fourChars(String string) throws Exception
    {
        char[] chars = string.toCharArray();

        if (chars.length != 4)
        {
            throw new Exception("Given string '" + string + "'");
        }

        return this.fourChars(chars[0], chars[1], chars[2], chars[3]);
    }

    public String readFourString(InputStream stream) throws Exception
    {
        this.readFully(stream, this.buf);

        return new String(this.buf, StandardCharsets.US_ASCII);
    }

    public int readInt(InputStream stream) throws Exception
    {
        this.readFully(stream, this.buf);

        return b2i(this.buf[0], this.buf[1], this.buf[2], this.buf[3]);
    }

    public int readShort(InputStream stream) throws Exception
    {
        if (readBytes(stream, this.buf, 2) != 2)
        {
            throw new EOFException("Incomplete binary short");
        }

        return b2i(this.buf[0], this.buf[1], (byte) 0, (byte) 0);
    }

    public void skip(InputStream stream, long bytes) throws Exception
    {
        if (bytes <= 0)
        {
            return;
        }

        byte[] buffer = new byte[(int) Math.min(bytes, 8192)];

        while (bytes > 0)
        {
            int length = (int) Math.min(bytes, buffer.length);

            if (readBytes(stream, buffer, length) != length)
            {
                throw new EOFException("Incomplete binary data while skipping");
            }

            bytes -= length;
        }
    }

    public void readFully(InputStream stream, byte[] bytes) throws Exception
    {
        if (readBytes(stream, bytes, bytes.length) != bytes.length)
        {
            throw new EOFException("Incomplete binary data");
        }
    }
}
