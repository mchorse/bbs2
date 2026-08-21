package mchorse.bbs_mod.ui.framework.elements.utils;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.List;

public class UIText extends UIElement implements ITextColoring
{
    private IKey temp = IKey.EMPTY;
    private List<String> text;
    private int lineHeight = 12;
    private int color = Colors.WHITE;
    private int hoverColor = Colors.WHITE;
    private boolean shadow = true;
    private int paddingH;
    private int paddingV;
    private float anchorX;

    private int lines;
    private boolean updates;
    private String lastString;

    public UIText(String text)
    {
        this();

        this.text(text);
    }

    public UIText(IKey text)
    {
        this();

        this.text(text);
    }

    public UIText()
    {
        super();
    }

    public IKey getText()
    {
        return this.temp;
    }

    public UIText text(String text)
    {
        return this.text(IKey.constant(text));
    }

    public UIText text(IKey text)
    {
        this.temp = text;
        this.text = null;
        this.lines = 0;
         this.lastString = null;

        if (this.area.w > 0)
        {
            this.requestRelayout();
        }

        return this;
    }

    public UIText lineHeight(int lineHeight)
    {
        this.lineHeight = lineHeight;

        return this;
    }

    public UIText color(int color, boolean shadow)
    {
        this.color = this.hoverColor = color;
        this.shadow = shadow;

        return this;
    }

    public UIText hoverColor(int color)
    {
        this.hoverColor = color;

        return this;
    }

    public UIText padding(int padding)
    {
        return this.padding(padding, padding);
    }

    public UIText padding(int horizontal, int vertical)
    {
        this.paddingH = horizontal;
        this.paddingV = vertical;

        return this;
    }

    public UIText textAnchorX(float anchor)
    {
        this.anchorX = anchor;

        return this;
    }

    public UIText updates()
    {
        this.updates = true;

        return this;
    }

    @Override
    public void setColor(int color, boolean shadow)
    {
        this.color(color, shadow);
    }

    @Override
    public int getHeightForWidth(int width)
    {
        int own = this.getFlex().getOwnH();

        if (own > 0)
        {
            return own;
        }

        return this.height(this.wrap(width));
    }

    @Override
    public void resize()
    {
        super.resize();

        this.reflow();
    }

    private void reflow()
    {
        if (this.area.w <= 0)
        {
            this.text = null;
            this.lines = 0;

            return;
        }

        int height = this.height(this.wrap(this.area.w));

        if (this.getFlex().getOwnH() <= 0)
        {
            this.area.h = height;
        }
    }

    private void requestRelayout()
    {
        UIElement parent = this.getParentContainer();

        if (parent != null)
        {
            parent.resize();

            return;
        }

        this.reflow();
    }

    private int wrap(int width)
    {
        int inner = width - this.paddingH * 2;

        if (inner <= 0)
        {
            this.text = null;
            this.lines = 0;

            return 0;
        }

        FontRenderer font = Batcher2D.getDefaultTextRenderer();

        this.text = font.wrap(this.temp.get(), inner);
        this.lines = this.text.size();

        return this.lines;
    }

    private int height(int lines)
    {
        FontRenderer font = Batcher2D.getDefaultTextRenderer();
        int height = Math.max(lines, 1) * this.lineHeight - (this.lineHeight - font.getHeight());

        return height + this.paddingV * 2;
    }

    @Override
    public void render(UIContext context)
    {
        if (this.updates)
        {
            String current = this.temp.get();

            if (this.lastString == null)
            {
                this.lastString = current;
            }
            else if (!this.lastString.equals(current))
            {
                this.lastString = current;
                this.requestRelayout();
            }
        }

        if (this.area.w > 0 && this.text == null)
        {
            this.reflow();
        }

        FontRenderer font = context.batcher.getFont();

        if (this.text != null)
        {
            int y = this.paddingV;
            int color = this.area.isInside(context) ? this.hoverColor : this.color;

            for (String line : this.text)
            {
                int x = this.area.x + this.paddingH;

                if (this.anchorX != 0)
                {
                    x = x + (int) (((this.area.w - this.paddingH * 2) - (font.getWidth(line))) * this.anchorX);
                }

                context.batcher.text(line, x, this.area.y + y, color, this.shadow);

                y += this.lineHeight;
            }
        }

        super.render(context);
    }
}