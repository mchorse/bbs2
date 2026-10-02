package mchorse.bbs_mod.audio.wav;

import mchorse.bbs_mod.audio.BinaryChunk;
import mchorse.bbs_mod.audio.BinaryReader;
import mchorse.bbs_mod.audio.Wave;
import mchorse.bbs_mod.utils.Pair;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * @link http://soundfile.sapp.org/doc/WaveFormat/
 */
public class WaveReader extends BinaryReader
{
    public Wave read(InputStream stream) throws Exception
    {
        BinaryChunk main = this.readChunk(stream);

        if (!main.id.equals("RIFF"))
        {
            throw new IOException("Given file is not 'RIFF'! It's '" + main.id + "' instead...");
        }

        long remaining = Integer.toUnsignedLong(main.size);

        if (remaining < 4)
        {
            throw new IOException("RIFF chunk is too short for a WAVE header");
        }

        String format = this.readFourString(stream);

        if (!format.equals("WAVE"))
        {
            throw new IOException("Given RIFF file is not a 'WAVE' file! It's '" + format + "' instead...");
        }

        remaining -= 4;

        int audioFormat = -1;
        int numChannels = -1;
        int sampleRate = -1;
        int byteRate = -1;
        int blockAlign = -1;
        int bitsPerSample = -1;
        byte[] data = null;
        List<WaveList> lists = new ArrayList<>();

        while (remaining > 0)
        {
            if (remaining < 8)
            {
                throw new IOException("Incomplete WAVE chunk header");
            }

            BinaryChunk chunk = this.readChunk(stream);

            remaining -= 8;

            if (chunk.size < 0 || chunk.size > remaining)
            {
                throw new IOException("Invalid WAVE chunk size for '" + chunk.id + "'");
            }

            if (chunk.id.equals("fmt "))
            {
                if (chunk.size < 16)
                {
                    throw new IOException("WAVE format chunk is too short");
                }

                audioFormat = this.readShort(stream);
                numChannels = this.readShort(stream);
                sampleRate = this.readInt(stream);
                byteRate = this.readInt(stream);
                blockAlign = this.readShort(stream);
                bitsPerSample = this.readShort(stream);

                this.skip(stream, chunk.size - 16);
            }
            else if (chunk.id.equals("data"))
            {
                data = new byte[chunk.size];
                this.readFully(stream, data);
            }
            else if (chunk.id.equals("LIST"))
            {
                byte[] listData = new byte[chunk.size];

                this.readFully(stream, listData);
                lists.add(this.readList(listData));
            }
            else
            {
                this.skip(stream, chunk.size);
            }

            remaining -= chunk.size;

            /* Older BBS exports omit padding on the final odd-sized data chunk. */
            if ((chunk.size & 1) != 0 && remaining > 0)
            {
                this.skip(stream, 1);
                remaining--;
            }
        }

        if (audioFormat < 0)
        {
            throw new IOException("The format chunk isn't present in this file!");
        }

        if (data == null)
        {
            throw new IOException("The data chunk isn't present in this file!");
        }

        Wave wave = new Wave(audioFormat, numChannels, sampleRate, byteRate, blockAlign, bitsPerSample, data);

        wave.lists = lists;

        return wave;
    }

    private WaveList readList(byte[] data) throws Exception
    {
        ByteArrayInputStream bytes = new ByteArrayInputStream(data);
        WaveList list = new WaveList(this.readFourString(bytes));

        while (bytes.available() > 0)
        {
            BinaryChunk chunk = this.readChunk(bytes);

            if (chunk.size < 0 || (long) chunk.size + (chunk.size & 1) > bytes.available())
            {
                throw new IOException("Invalid WAVE LIST entry size for '" + chunk.id + "'");
            }

            byte[] stringData = new byte[chunk.size];

            this.readFully(bytes, stringData);
            this.skip(bytes, chunk.size & 1);
            list.entries.add(new Pair<>(chunk.id, new String(stringData)));
        }

        return list;
    }

    public BinaryChunk readChunk(InputStream stream) throws Exception
    {
        String id = this.readFourString(stream);

        int size = this.readInt(stream);

        return new BinaryChunk(id, size);
    }
}
