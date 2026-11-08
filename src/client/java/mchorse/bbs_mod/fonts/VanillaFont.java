package mchorse.bbs_mod.fonts;

import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;

import java.util.List;

public class VanillaFont implements IFont
{
    public static final int LINE_HEIGHT = 12;

    private final FontRenderer font;

    public VanillaFont(FontRenderer font)
    {
        this.font = font;
    }

    @Override
    public float getWidth(String text)
    {
        return this.font.getWidth(text);
    }

    @Override
    public float getHeight()
    {
        return this.font.getHeight();
    }

    @Override
    public float getLineHeight()
    {
        return LINE_HEIGHT;
    }

    @Override
    public List<String> wrap(String text, float width)
    {
        return this.font.wrap(text, (int) width);
    }

    @Override
    public void draw(String text, float x, float y, int color, boolean shadow)
    {
        FormattedCharSequence line = Component.literal(text).getVisualOrderText();

        BBSRenderContext.current().captureNative(new PoseStack(), (PoseStack pose, SubmitNodeCollector collector) ->
        {
            collector.submitText(pose, (int) x, (int) y, line, shadow, Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT, color, 0, 0);
        }, Color.white(), -1);
    }
}
