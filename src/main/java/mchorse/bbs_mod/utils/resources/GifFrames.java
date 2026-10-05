package mchorse.bbs_mod.utils.resources;

import mchorse.bbs_mod.resources.Link;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import org.w3c.dom.Node;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;

/**
 * A GIF read into its frames: the pictures stacked top to bottom into one strip, the layout an
 * animated texture's sheet uses, so the strip is cut into frames the same way; and how long
 * each of them is shown, in milliseconds.
 *
 * <p>The strip belongs to whoever read the file, and is theirs to {@link Pixels#delete()}.</p>
 */
public class GifFrames
{
    public static final String EXTENSION = ".gif";

    /**
     * A frame that says it lasts (next to) no time is shown for a tenth of a second: the
     * convention every browser follows, and so the speed such a GIF was made to play at.
     */
    private static final int SHORTEST_DELAY = 20;
    private static final int DEFAULT_DELAY = 100;

    public final Pixels strip;
    public final int[] delays;

    public static boolean isGif(Link link)
    {
        return link != null && isGif(link.path);
    }

    public static boolean isGif(String path)
    {
        return path.endsWith(EXTENSION);
    }

    public static GifFrames read(InputStream stream) throws IOException
    {
        Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("gif");

        if (!readers.hasNext())
        {
            throw new IOException("No GIF decoder is available");
        }

        ImageReader reader = readers.next();
        Pixels strip = null;

        try (ImageInputStream input = ImageIO.createImageInputStream(stream))
        {
            reader.setInput(input, false, false);

            int frames = reader.getNumImages(true);

            if (frames <= 0)
            {
                throw new IOException("The GIF has no frames");
            }

            Node metadata = reader.getStreamMetadata().getAsTree("javax_imageio_gif_stream_1.0");
            Node screen = child(metadata, "LogicalScreenDescriptor");
            int width = integer(screen, "logicalScreenWidth", reader.getWidth(0));
            int height = integer(screen, "logicalScreenHeight", reader.getHeight(0));
            BufferedImage canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            int[] milliseconds = new int[frames];
            int background = background(metadata);

            strip = Pixels.fromSize(width, Math.multiplyExact(height, frames));

            for (int i = 0; i < frames; i++)
            {
                IIOMetadata frameMetadata = reader.getImageMetadata(i);
                Node frame = frameMetadata.getAsTree("javax_imageio_gif_image_1.0");
                Node descriptor = child(frame, "ImageDescriptor");
                Node control = child(frame, "GraphicControlExtension");
                int left = integer(descriptor, "imageLeftPosition", 0);
                int top = integer(descriptor, "imageTopPosition", 0);
                String disposal = attribute(control, "disposalMethod", "none");
                int[] previous = "restoreToPrevious".equals(disposal) ? canvas.getRGB(0, 0, width, height, null, 0, width) : null;
                BufferedImage image = reader.read(i);
                Graphics2D graphics = canvas.createGraphics();

                try
                {
                    graphics.setComposite(AlphaComposite.SrcOver);
                    graphics.drawImage(image, left, top, null);
                }
                finally
                {
                    graphics.dispose();
                }

                for (int y = 0; y < height; y++)
                {
                    for (int x = 0; x < width; x++)
                    {
                        strip.setColor(x, i * height + y, strip.color.set(canvas.getRGB(x, y), true));
                    }
                }

                int delay = integer(control, "delayTime", 0) * 10;

                milliseconds[i] = delay < SHORTEST_DELAY ? DEFAULT_DELAY : delay;

                if ("restoreToBackgroundColor".equals(disposal))
                {
                    graphics = canvas.createGraphics();

                    try
                    {
                        boolean transparent = Boolean.parseBoolean(attribute(control, "transparentColorFlag", "false"));

                        graphics.setComposite(AlphaComposite.Src);
                        graphics.setColor(new Color(transparent ? 0 : background, true));
                        graphics.fillRect(left, top, image.getWidth(), image.getHeight());
                    }
                    finally
                    {
                        graphics.dispose();
                    }
                }
                else if (previous != null)
                {
                    canvas.setRGB(0, 0, width, height, previous, 0, width);
                }
            }

            return new GifFrames(strip, milliseconds);
        }
        catch (IOException | RuntimeException e)
        {
            if (strip != null)
            {
                strip.delete();
            }

            throw e;
        }
        finally
        {
            reader.dispose();
        }
    }

    private static int background(Node metadata)
    {
        Node table = child(metadata, "GlobalColorTable");
        int background = integer(table, "backgroundColorIndex", -1);

        if (table != null)
        {
            for (Node entry = table.getFirstChild(); entry != null; entry = entry.getNextSibling())
            {
                if (integer(entry, "index", -2) == background)
                {
                    return 0xff000000 | integer(entry, "red", 0) << 16 | integer(entry, "green", 0) << 8 | integer(entry, "blue", 0);
                }
            }
        }

        return 0;
    }

    private static Node child(Node parent, String name)
    {
        if (parent != null)
        {
            for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling())
            {
                if (name.equals(child.getNodeName()))
                {
                    return child;
                }
            }
        }

        return null;
    }

    private static String attribute(Node node, String name, String fallback)
    {
        Node attribute = node == null || node.getAttributes() == null ? null : node.getAttributes().getNamedItem(name);

        return attribute == null ? fallback : attribute.getNodeValue();
    }

    private static int integer(Node node, String name, int fallback)
    {
        return Integer.parseInt(attribute(node, name, String.valueOf(fallback)));
    }

    public GifFrames(Pixels strip, int[] delays)
    {
        this.strip = strip;
        this.delays = delays;
    }

    public int count()
    {
        return this.delays.length;
    }

    public int frameHeight()
    {
        return this.strip.height / this.count();
    }
}
