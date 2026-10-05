package mchorse.bbs_mod.audio.ogg;

import mchorse.bbs_mod.audio.Wave;
import mchorse.bbs_mod.resources.Link;
import paulscode.sound.SoundBuffer;
import paulscode.sound.codecs.CodecJOrbis;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import javax.sound.sampled.AudioFormat;

public class VorbisReader
{
    public static Wave read(Link link, InputStream stream) throws IOException
    {
        CodecJOrbis codec = new CodecJOrbis();
        URL url = new URL(null, "bbs:/audio.ogg", new URLStreamHandler()
        {
            @Override
            protected URLConnection openConnection(URL url)
            {
                return new URLConnection(url)
                {
                    @Override
                    public void connect()
                    {
                        this.connected = true;
                    }

                    @Override
                    public InputStream getInputStream()
                    {
                        return stream;
                    }
                };
            }
        });

        try
        {
            if (!codec.initialize(url))
            {
                throw new IOException("Cannot decode Vorbis audio: " + link);
            }

            AudioFormat format = codec.getAudioFormat();
            ByteArrayOutputStream output = new ByteArrayOutputStream();

            while (!codec.endOfStream())
            {
                SoundBuffer buffer = codec.read();

                if (buffer == null)
                {
                    if (!codec.endOfStream())
                    {
                        throw new IOException("Incomplete Vorbis audio: " + link);
                    }

                    break;
                }

                output.write(buffer.audioData);
            }

            byte[] data = output.toByteArray();

            if (format.isBigEndian())
            {
                for (int i = 0; i + 1 < data.length; i += 2)
                {
                    byte first = data[i];

                    data[i] = data[i + 1];
                    data[i + 1] = first;
                }
            }

            return new Wave(1, format.getChannels(), (int) format.getSampleRate(), 16, data);
        }
        finally
        {
            codec.cleanup();
        }
    }
}
