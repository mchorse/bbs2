package mchorse.bbs_mod.ui.framework.elements.utils;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.util.math.MatrixStack;

import java.util.function.Supplier;

public class UILabel extends UIElement implements ITextColoring
{
    public IKey label;
    public int color;
    public Supplier<Integer> colorSupplier;
    public boolean textShadow = true;
    public float anchorX;
    public float anchorY;
    public int background;
    public Supplier<Integer> backgroundColor;
    public float scale = 1F;

    public UILabel(IKey label)
    {
        this(label, Colors.WHITE);
    }

    public UILabel(IKey label, int color)
    {
        super();

        this.label = label;
        this.color = color;
    }

    @Override
    public void setColor(int color, boolean shadow)
    {
        this.color(color, shadow);
    }

    public UILabel color(int color)
    {
        return this.color(color, true);
    }

    public UILabel color(int color, boolean textShadow)
    {
        this.textShadow = textShadow;
        this.color = color;

        return this;
    }

    /**
     * Drive the text color from a supplier, re-evaluated every frame, so a theme-derived color
     * (e.g. the primary color) tracks live changes instead of getting baked in at construction.
     * Takes precedence over the static {@link #color} while set, mirroring {@link #backgroundColor}.
     */
    public UILabel color(Supplier<Integer> color)
    {
        return this.color(color, true);
    }

    public UILabel color(Supplier<Integer> color, boolean textShadow)
    {
        this.textShadow = textShadow;
        this.colorSupplier = color;

        return this;
    }

    public UILabel background()
    {
        return this.background(Colors.A50);
    }

    public UILabel background(int color)
    {
        this.background = color;

        return this;
    }

    public UILabel background(Supplier<Integer> color)
    {
        this.backgroundColor = color;

        return this;
    }

    public UILabel labelAnchor(float x, float y)
    {
        this.anchorX = x;
        this.anchorY = y;

        return this;
    }

    public UILabel scale(float scale)
    {
        this.scale = scale;

        return this;
    }

    @Override
    public void render(UIContext context)
    {
        FontRenderer font = context.batcher.getFont();
        float scale = this.scale <= 0F ? 1F : this.scale;
        String label = font.limitToWidth(this.label.get(), (int) ((this.area.w - 4) / scale));
        int x = this.area.x(this.anchorX, Math.round(font.getWidth(label) * scale));
        int y = this.area.y(this.anchorY, Math.round(font.getHeight() * scale));
        int color = this.colorSupplier == null ? this.color : this.colorSupplier.get();
        int background = this.backgroundColor == null ? this.background : this.backgroundColor.get();

        if (scale == 1F)
        {
            context.batcher.textCard(label, x, y, color, background, 1, this.textShadow);
        }
        else
        {
            MatrixStack matrices = context.batcher.getContext().getMatrices();

            matrices.push();
            matrices.translate(x, y, 0F);
            matrices.scale(scale, scale, 1F);
            context.batcher.textCard(label, 0, 0, color, background, 1, this.textShadow);
            matrices.pop();
        }

        super.render(context);
    }
}