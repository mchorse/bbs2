package mchorse.bbs_mod.utils.optifine;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ShaderSource
{
    private static final Pattern COMMENTS = Pattern.compile("/\\*[\\s\\S]*?\\*/|//[^\\r\\n]*");
    private static final Pattern VERSION = Pattern.compile("(?m)^[ \\t]*#[ \\t]*version[ \\t]+([^\\r\\n]+)");

    public static String withoutComments(String source)
    {
        StringBuilder result = new StringBuilder(source);
        Matcher comments = COMMENTS.matcher(source);

        while (comments.find())
        {
            for (int i = comments.start(); i < comments.end(); i++)
            {
                if (source.charAt(i) != '\n' && source.charAt(i) != '\r')
                {
                    result.setCharAt(i, ' ');
                }
            }
        }

        return result.toString();
    }

    public static String normalizeVersions(String source)
    {
        Matcher versions = VERSION.matcher(withoutComments(source));
        String version = null;
        StringBuilder result = new StringBuilder(source);

        while (versions.find())
        {
            String value = versions.group(1).trim();

            if (version == null)
            {
                version = value;
            }
            else if (version.equals(value))
            {
                /* Includes may repeat the entry point's version. Keep line numbers intact. */
                for (int i = versions.start(); i < versions.end(); i++)
                {
                    result.setCharAt(i, ' ');
                }
            }
        }

        return result.toString();
    }

    public static String insertHeader(String source, String header)
    {
        Matcher version = VERSION.matcher(withoutComments(source));
        int index = version.find() ? source.indexOf('\n', version.end()) : -1;

        if (index < 0)
        {
            return source + "\n" + header;
        }

        return source.substring(0, index + 1) + header + source.substring(index + 1);
    }
}
