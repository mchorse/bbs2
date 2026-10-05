package mchorse.bbs_mod.ui.framework.elements.utils;

import java.util.List;

public class FontRenderer
{
    private net.minecraft.client.gui.FontRenderer renderer;

    public static List<String> wrap(net.minecraft.client.gui.FontRenderer renderer, String string, int width)
    {
        return renderer.listFormattedStringToWidth(string, Math.max(1, width));
    }

    public void setRenderer(net.minecraft.client.gui.FontRenderer renderer)
    {
        this.renderer = renderer;
    }

    public net.minecraft.client.gui.FontRenderer getRenderer()
    {
        return this.renderer;
    }

    public int getWidth(String string)
    {
        return this.renderer.getStringWidth(string);
    }

    public int getHeight()
    {
        return this.renderer.FONT_HEIGHT - 2;
    }

    public List<String> wrap(String string, int width)
    {
        return wrap(this.renderer, string, width);
    }

    public String limitToWidth(String str, int width)
    {
        return limitToWidth(str, "...", width);
    }

    public String limitToWidth(String str, String suffix, int width)
    {
        if (str.isEmpty())
        {
            return str;
        }

        int w = this.renderer.getStringWidth(str);

        if (w < width)
        {
            return str;
        }

        int sw = this.renderer.getStringWidth(suffix);
        int i = str.length() - 1;

        while (w + sw >= width && i > 0)
        {
            w -= this.renderer.getStringWidth(String.valueOf(str.charAt(i)));
            i -= 1;
        }

        str = str.substring(0, i);

        return str.isEmpty() ? str : str + suffix;
    }

}
