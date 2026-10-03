package mchorse.bbs_mod.forms.renderers;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.forms.LabelForm;
import mchorse.bbs_mod.forms.renderers.utils.FormColorBlend;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.RenderState;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import mchorse.bbs_mod.graphics.shader.BBSNativePicker;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.ArrayList;

public class LabelFormRenderer extends FormRenderer<LabelForm>
{
    public static void fillQuad(BufferBuilder builder, PoseStack stack, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float x4, float y4, float z4, float r, float g, float b, float a)
    {
        Matrix4f matrix4f = stack.last().pose();

        /* 1 - BR, 2 - BL, 3 - TL, 4 - TR */
        builder.addVertex(matrix4f, x1, y1, z1).setColor(r, g, b, a).setUv(0F, 0F);
        builder.addVertex(matrix4f, x2, y2, z2).setColor(r, g, b, a).setUv(0F, 0F);
        builder.addVertex(matrix4f, x3, y3, z3).setColor(r, g, b, a).setUv(0F, 0F);
        builder.addVertex(matrix4f, x1, y1, z1).setColor(r, g, b, a).setUv(0F, 0F);
        builder.addVertex(matrix4f, x3, y3, z3).setColor(r, g, b, a).setUv(0F, 0F);
        builder.addVertex(matrix4f, x4, y4, z4).setColor(r, g, b, a).setUv(0F, 0F);
    }

    public LabelFormRenderer(LabelForm form)
    {
        super(form);
    }

    @Override
    public void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        int color = this.form.color.get().getARGBColor();
        String text = StringUtils.processColoredText(this.form.text.get());
        List<String> wrap = context.batcher.getFont().wrap(text, x2 - x1 - 4);

        int th = context.batcher.getFont().getHeight();
        int lineHeight = th + 4;
        int h = th + (wrap.size() - 1) * lineHeight;
        int y = (y2 + y1) / 2 - h / 2;

        for (String s : wrap)
        {
            context.batcher.textShadow(s, x1 + 2, y, color);

            y += lineHeight;
        }
    }

    @Override
    public void render3D(FormRenderingContext context)
    {
        context.stack.pushPose();

        try (RenderState saved = new RenderState())
        {
            if (this.form.billboard.get())
            {
                Matrix4f modelMatrix = context.stack.last().pose();
                Vector3f scale = modelMatrix.getScale(new Vector3f());

                modelMatrix.m00(1).m01(0).m02(0);
                modelMatrix.m10(0).m11(1).m12(0);
                modelMatrix.m20(0).m21(0).m22(1);
                modelMatrix.scale(scale);
                context.stack.last().normal().identity();
            }

            Font renderer = Minecraft.getInstance().font;
            List<TextLine> lines = new ArrayList<>();

            MatrixStackUtils.scaleStack(context.stack, 1F / 16F, -1F / 16F, 1F / 16F);
            BBSRenderContext.current().setCull(false);

            if (this.form.max.get() <= 10)
            {
                this.renderString(context, lines, renderer);
            }
            else
            {
                this.renderLimitedString(context, lines, renderer);
            }
        }
        finally
        {
            context.stack.popPose();
        }
    }

    private void renderString(FormRenderingContext context, List<TextLine> textLines, Font renderer)
    {
        String content = StringUtils.processColoredText(this.form.text.get());
        int w = renderer.width(content) - 1;
        int h = renderer.lineHeight - 2;
        int x = (int) (-w * this.form.anchorX.get());
        int y = (int) (-h * this.form.anchorY.get());

        Color shadowColor = this.form.shadowColor.get().copy();
        Color color = new Color().set(context.color, true);

        FormColorBlend.blend(color, this.form.color.get(), this.form.additiveColor.get());
        shadowColor.mul(context.color);

        if (shadowColor.a > 0)
        {
            textLines.add(new TextLine(content, x + this.form.shadowX.get(), y + this.form.shadowY.get(), -0.1F, shadowColor.getARGBColor()));
        }

        textLines.add(new TextLine(content, x, y, 0F, color.getARGBColor()));

        this.submitText(context, textLines);

        this.renderShadow(context, x, y, w, h);
    }

    private void renderLimitedString(FormRenderingContext context, List<TextLine> textLines, Font renderer)
    {
        int w = 0;
        int h = renderer.lineHeight - 2;
        String content = StringUtils.processColoredText(this.form.text.get());
        List<String> lines = FontRenderer.wrap(renderer, content, this.form.max.get());

        if (lines.size() <= 1)
        {
            this.renderString(context, textLines, renderer);

            return;
        }

        for (int i = 0; i < lines.size(); i++)
        {
            lines.set(i, lines.get(i).trim());
        }

        for (String line : lines)
        {
            w = Math.max(renderer.width(line) - 1, w);
            h += 12;
        }

        h -= 12;

        int x = (int) (-w * this.form.anchorX.get());
        int y = (int) (-h * this.form.anchorY.get());
        int y2 = y;

        Color shadowColor = this.form.shadowColor.get().copy();

        shadowColor.mul(context.color);

        if (shadowColor.a > 0)
        {
            for (String line : lines)
            {
                int x2 = x + (this.form.anchorLines.get() ? (int) ((w - renderer.width(line)) * this.form.anchorX.get()) : 0);

                textLines.add(new TextLine(line, x2 + this.form.shadowX.get(), y2 + this.form.shadowY.get(), -0.1F, shadowColor.getARGBColor()));

                y2 += 12;
            }

            y2 = y;
        }

        Color cColor = new Color().set(context.color, true);

        FormColorBlend.blend(cColor, this.form.color.get(), this.form.additiveColor.get());

        int color = cColor.getARGBColor();

        for (String line : lines)
        {
            int x2 = x + (this.form.anchorLines.get() ? (int) ((w - renderer.width(line)) * this.form.anchorX.get()) : 0);

            textLines.add(new TextLine(line, x2, y2, 0F, color));

            y2 += 12;
        }

        this.submitText(context, textLines);

        this.renderShadow(context, x, y, w, h);
    }

    private void renderShadow(FormRenderingContext context, int x, int y, int w, int h)
    {
        float offset = this.form.offset.get();
        Color color = this.form.background.get().copy();

        color.mul(context.color);

        if (color.a <= 0)
        {
            return;
        }

        context.stack.pushPose();
        context.stack.translate(0, 0, -0.2F);

        try
        {
            BBSRenderContext render = BBSRenderContext.current();
            BBSShader shader = context.isPicking() ? BBSNativePicker.get(DefaultVertexFormat.POSITION_COLOR, false) : BBSShaders.getColor();
            BufferBuilder builder = render.begin(PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

            if (context.isPicking())
            {
                this.setupTarget(context, shader);
            }

            fillQuad(builder, context.stack, x + w + offset, y - offset, 0, x - offset, y - offset, 0, x - offset, y + h + offset, 0, x + w + offset, y + h + offset, 0, color.r, color.g, color.b, color.a);
            render.draw(builder, shader);
        }
        finally
        {
            context.stack.popPose();
        }
    }
    private void submitText(FormRenderingContext context, List<TextLine> lines)
    {
        List<TextLine> text = List.copyOf(lines);
        int light = context.light;
        int target = context.isPicking() ? context.getPickingIndex() : -1;

        for (TextLine line : text)
        {
            BBSRenderContext.current().includeBounds(context.stack, line.x() - 1F, line.y() - 1F, line.z(), line.x() + Minecraft.getInstance().font.width(line.content()) + 1F, line.y() + Minecraft.getInstance().font.lineHeight + 1F, line.z());
        }

        BBSRenderContext.current().captureNative(context.stack, (pose, collector) ->
        {
            for (int i = 0; i < text.size(); i++)
            {
                TextLine line = text.get(i);

                pose.pushPose();
                pose.translate(0F, 0F, line.z());
                collector.order(i).submitText(pose, line.x(), line.y(), line.content(), false, Font.DisplayMode.NORMAL, light, line.color(), 0, 0);
                pose.popPose();
            }
        }, Color.white(), target);
    }

    private record TextLine(FormattedCharSequence content, float x, float y, float z, int color)
    {
        private TextLine(String content, float x, float y, float z, int color)
        {
            this(Component.literal(content).getVisualOrderText(), x, y, z, color);
        }
    }
}
