package mchorse.bbs_mod.ui.framework.elements.utils;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.gui.BBSGuiMesh;
import mchorse.bbs_mod.graphics.gui.BBSGuiRenderState;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix3x2f;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import org.joml.Matrix4f;

import java.util.List;
import java.util.IdentityHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class Batcher2D implements AutoCloseable
{
    private static FontRenderer fontRenderer = new FontRenderer();

    private final PoseStack pose = new PoseStack();
    private final Map<BufferBuilder, ByteBufferBuilder> buffers = new IdentityHashMap<>();
    private final Map<Integer, Texture> textures = new HashMap<>();
    private GuiGraphicsExtractor context;
    private FontRenderer font;
    private int scissors;

    public static FontRenderer getDefaultTextRenderer()
    {
        fontRenderer.setRenderer(Minecraft.getInstance().font);

        return fontRenderer;
    }

    public Batcher2D()
    {
        this.font = getDefaultTextRenderer();
    }

    public Batcher2D(GuiGraphicsExtractor context)
    {
        this();
        this.setContext(context);
    }

    public void setContext(GuiGraphicsExtractor context)
    {
        this.close();
        this.context = context;
        this.pose.setIdentity();
    }

    public GuiGraphicsExtractor getContext()
    {
        if (this.context == null)
        {
            throw new IllegalStateException("GUI drawing requires an active extractor");
        }

        return this.context;
    }

    public PoseStack getPoseStack()
    {
        return this.pose;
    }

    public Matrix4f getMatrix()
    {
        return this.pose.last().pose();
    }

    public void setTexture(int unit, Texture texture)
    {
        this.textures.put(unit, texture);
    }

    private Matrix3x2f getGuiPose()
    {
        Matrix4f matrix = this.getMatrix();

        return new Matrix3x2f(matrix.m00(), matrix.m01(), matrix.m10(), matrix.m11(), matrix.m30(), matrix.m31());
    }

    public FontRenderer getFont()
    {
        return this.font;
    }

    /* Screen space clipping */

    public void clip(Area area, UIContext context)
    {
        this.clip(area.x, area.y, area.w, area.h, context);
    }

    public void clip(int x, int y, int w, int h, UIContext context)
    {
        this.clip(context.globalX(x), context.globalY(y), w, h, context.menu.width, context.menu.height);
    }

    /**
     * Scissor (clip) the screen
     */
    public void clip(int x, int y, int w, int h, int sw, int sh)
    {
        this.getContext().scissorStack.push(new ScreenRectangle(x, y, Math.max(0, w), Math.max(0, h)));
        this.scissors++;
    }

    public void unclip(UIContext context)
    {
        this.unclip(context.menu.width, context.menu.height);
    }

    public void unclip(int sw, int sh)
    {
        if (this.scissors == 0)
        {
            throw new IllegalStateException("BBS scissor stack underflow");
        }

        this.getContext().scissorStack.pop();
        this.scissors--;
    }

    /* Solid rectangles */

    public void normalizedBox(float x1, float y1, float x2, float y2, int color)
    {
        float temp = x1;

        x1 = Math.min(x1, x2);
        x2 = Math.max(temp, x2);

        temp = y1;

        y1 = Math.min(y1, y2);
        y2 = Math.max(temp, y2);

        this.box(x1, y1, x2, y2, color);
    }

    public void box(float x1, float y1, float x2, float y2, int color)
    {
        this.box(x1, y1, x2 - x1, y2 - y1, color, color, color, color);
    }

    public void box(float x, float y, float w, float h, int color1, int color2, int color3, int color4)
    {
        Matrix4f matrix4f = this.getMatrix();
        BufferBuilder builder = this.beginColorBatch(PrimitiveTopology.QUADS);

        this.fillRect(builder, matrix4f, x, y, w, h, color1, color2, color3, color4);

        this.flushColorBatch(builder);
    }

    public void fillRect(BufferBuilder builder, Matrix4f matrix4f, float x, float y, float w, float h, int color1, int color2, int color3, int color4)
    {
        /* c1 ---- c2
         * |        |
         * c3 ---- c4 */
        builder.addVertex(matrix4f, x, y, 0).setColor(color1);
        builder.addVertex(matrix4f, x, y + h, 0).setColor(color3);
        builder.addVertex(matrix4f, x + w, y + h, 0).setColor(color4);
        builder.addVertex(matrix4f, x + w, y, 0).setColor(color2);
    }

    /**
     * Same as {@link #box(float, float, float, float, int, int, int, int)}, but the quad
     * gets split into triangles along the top right to bottom left diagonal instead of the
     * top left to bottom right one. With four different corner colors the split direction
     * is visible, since color interpolation happens per triangle.
     */
    public void boxFlipped(float x, float y, float w, float h, int color1, int color2, int color3, int color4)
    {
        Matrix4f matrix4f = this.getMatrix();
        BufferBuilder builder = this.beginColorBatch(PrimitiveTopology.QUADS);

        this.fillRectFlipped(builder, matrix4f, x, y, w, h, color1, color2, color3, color4);

        this.flushColorBatch(builder);
    }

    public void fillRectFlipped(BufferBuilder builder, Matrix4f matrix4f, float x, float y, float w, float h, int color1, int color2, int color3, int color4)
    {
        /* Same winding as fillRect(), rotated to start at c2 so the diagonal flips */
        builder.addVertex(matrix4f, x + w, y, 0).setColor(color2);
        builder.addVertex(matrix4f, x, y, 0).setColor(color1);
        builder.addVertex(matrix4f, x, y + h, 0).setColor(color3);
        builder.addVertex(matrix4f, x + w, y + h, 0).setColor(color4);
    }

    /* Batched POSITION_COLOR drawing */

    public BufferBuilder beginColorBatch(PrimitiveTopology mode)
    {
        return this.beginBatch(mode, DefaultVertexFormat.POSITION_COLOR);
    }

    private BufferBuilder beginBatch(PrimitiveTopology mode, VertexFormat format)
    {
        this.getContext();

        ByteBufferBuilder memory = new ByteBufferBuilder(1536);

        try
        {
            BufferBuilder builder = new BufferBuilder(memory, mode, format);

            this.buffers.put(builder, memory);

            return builder;
        }
        catch (RuntimeException | Error e)
        {
            memory.close();

            throw e;
        }
    }

    /**
     * Flush a batch opened by {@link #beginColorBatch} using the position/color shader.
     */
    public void flushColorBatch(BufferBuilder builder)
    {
        this.flushBatch(builder, null, null);
    }

    /**
     * {@link #beginColorBatch}/{@link #flushColorBatch}, scissored to the given area for
     * the duration of the fill.
     */
    public void clippedColorBatch(Area area, UIContext context, PrimitiveTopology mode, Consumer<BufferBuilder> filler)
    {
        this.clippedColorBatch(area.x, area.y, area.w, area.h, context, mode, filler);
    }

    public void clippedColorBatch(int x, int y, int w, int h, UIContext context, PrimitiveTopology mode, Consumer<BufferBuilder> filler)
    {
        this.clip(x, y, w, h, context);

        BufferBuilder builder = this.beginColorBatch(mode);

        try
        {
            filler.accept(builder);
            this.flushColorBatch(builder);
        }
        finally
        {
            ByteBufferBuilder memory = this.buffers.remove(builder);

            if (memory != null)
            {
                memory.close();
            }

            this.unclip(context);
        }
    }

    private void flushBatch(BufferBuilder builder, Texture texture, BBSShader shader)
    {
        ByteBufferBuilder memory = this.buffers.remove(builder);

        if (memory == null)
        {
            throw new IllegalArgumentException("Vertex builder belongs to a different GUI batcher");
        }

        try (memory; MeshData mesh = builder.build())
        {
            if (mesh == null || mesh.drawState().indexCount() == 0)
            {
                return;
            }

            GuiGraphicsExtractor graphics = this.getContext();
            TextureSetup setup = texture == null ? TextureSetup.noTexture() : TextureSetup.singleTexture(texture.getTextureView(), texture.getSampler());
            BBSGuiMesh element = new BBSGuiMesh(mesh, setup, graphics.scissorStack.peek());

            if (shader == null || shader == BBSShaders.getTexture())
            {
                graphics.guiRenderState.addGuiElement(element);

                return;
            }

            ScreenRectangle bounds = element.bounds();

            if (bounds != null)
            {
                bounds = bounds.intersection(new ScreenRectangle(0, 0, graphics.guiWidth(), graphics.guiHeight()));
            }

            if (bounds == null || bounds.width() <= 0 || bounds.height() <= 0)
            {
                return;
            }

            Matrix4f projection = new Matrix4f().setOrtho(bounds.left(), bounds.right(), bounds.bottom(), bounds.top(), 1000F, -1000F, RenderSystem.getDevice().getDeviceInfo().isZZeroToOne());

            try (BBSRenderContext render = new BBSRenderContext(projection, new Matrix4f(), GpuFormat.RGBA8_UNORM, false))
            {
                render.setCull(false);

                for (Map.Entry<Integer, Texture> binding : this.textures.entrySet())
                {
                    render.setTexture(binding.getKey(), binding.getValue());
                }

                render.setTexture(0, texture);
                render.capture(mesh, shader, new Matrix4f(), new Matrix3f());
                graphics.guiRenderState.addPicturesInPictureState(new BBSGuiRenderState(render.snapshot(), bounds.left(), bounds.top(), bounds.right(), bounds.bottom(), graphics.scissorStack.peek()));
            }
        }
    }

    public void bevelBox(int x1, int y1, int x2, int y2, int fill, boolean shadow, boolean border)
    {
        if (border)
        {
            this.box(x1, y1, x2, y2, Colors.A100);

            x1++;
            y1++;
            x2--;
            y2--;
        }

        this.box(x1, y1, x2, y2, fill);
    }

    public void dropShadow(int left, int top, int right, int bottom, int offset, int opaque, int shadow)
    {
        if (BBSSettings.hideShadows != null && BBSSettings.hideShadows.get())
        {
            return;
        }

        left -= offset;
        top -= offset;
        right += offset;
        bottom += offset;

        Matrix4f matrix4f = this.getMatrix();
        BufferBuilder builder = this.beginColorBatch(PrimitiveTopology.QUADS);

        /* Draw opaque part */
        builder.addVertex(matrix4f, left + offset, top + offset, 0).setColor(opaque);
        builder.addVertex(matrix4f,left + offset, bottom - offset, 0).setColor(opaque);
        builder.addVertex(matrix4f, right - offset, bottom - offset, 0).setColor(opaque);
        builder.addVertex(matrix4f, right - offset, top + offset, 0).setColor(opaque);

        /* Draw top shadow */
        builder.addVertex(matrix4f, left, top, 0).setColor(shadow);
        builder.addVertex(matrix4f,left + offset, top + offset, 0).setColor(opaque);
        builder.addVertex(matrix4f, right - offset, top + offset, 0).setColor(opaque);
        builder.addVertex(matrix4f, right, top, 0).setColor(shadow);

        /* Draw bottom shadow */
        builder.addVertex(matrix4f, left + offset, bottom - offset, 0).setColor(opaque);
        builder.addVertex(matrix4f,left, bottom, 0).setColor(shadow);
        builder.addVertex(matrix4f, right, bottom, 0).setColor(shadow);
        builder.addVertex(matrix4f, right - offset, bottom - offset, 0).setColor(opaque);

        /* Draw left shadow */
        builder.addVertex(matrix4f, left, top, 0).setColor(shadow);
        builder.addVertex(matrix4f, left, bottom, 0).setColor(shadow);
        builder.addVertex(matrix4f, left + offset, bottom - offset, 0).setColor(opaque);
        builder.addVertex(matrix4f,left + offset, top + offset, 0).setColor(opaque);

        /* Draw right shadow */
        builder.addVertex(matrix4f, right - offset, top + offset, 0).setColor(opaque);
        builder.addVertex(matrix4f, right - offset, bottom - offset, 0).setColor(opaque);
        builder.addVertex(matrix4f, right, bottom, 0).setColor(shadow);
        builder.addVertex(matrix4f,right, top, 0).setColor(shadow);

        this.flushColorBatch(builder);
    }

    /* Gradients */

    public void gradientHBox(float x1, float y1, float x2, float y2, int leftColor, int rightColor)
    {
        this.box(x1, y1, x2 - x1, y2 - y1, leftColor, rightColor, leftColor, rightColor);
    }

    public void gradientVBox(float x1, float y1, float x2, float y2, int topColor, int bottomColor)
    {
        this.box(x1, y1, x2 - x1, y2 - y1, topColor, topColor, bottomColor, bottomColor);
    }

    public void dropCircleShadow(int x, int y, int radius, int segments, int opaque, int shadow)
    {
        Matrix4f matrix4f = this.getMatrix();
        BufferBuilder builder = this.beginColorBatch(PrimitiveTopology.TRIANGLE_FAN);
        builder.addVertex(matrix4f, x, y, 0F).setColor(opaque);

        for (int i = 0; i <= segments; i ++)
        {
            double a = i / (double) segments * Math.PI * 2 - Math.PI / 2;

            builder.addVertex(matrix4f, (float) (x - Math.cos(a) * radius), (float) (y + Math.sin(a) * radius), 0F).setColor(shadow);
        }

        this.flushColorBatch(builder);
    }

    public void dropCircleShadow(int x, int y, int radius, int offset, int segments, int opaque, int shadow)
    {
        if (offset >= radius)
        {
            this.dropCircleShadow(x, y, radius, segments, opaque, shadow);

            return;
        }

        Matrix4f matrix4f = this.getMatrix();

        BufferBuilder builder = this.beginColorBatch(PrimitiveTopology.TRIANGLE_FAN);
        builder.addVertex(matrix4f, x, y, 0F).setColor(opaque);

        for (int i = 0; i <= segments; i ++)
        {
            double a = i / (double) segments * Math.PI * 2 - Math.PI / 2;

            builder.addVertex(matrix4f, (int) (x - Math.cos(a) * offset), (int) (y + Math.sin(a) * offset), 0F).setColor(opaque);
        }

        this.flushColorBatch(builder);

        /* Draw outer shadow */
        builder = this.beginColorBatch(PrimitiveTopology.TRIANGLES);

        for (int i = 0; i < segments; i ++)
        {
            double alpha1 = i / (double) segments * Math.PI * 2 - Math.PI / 2;
            double alpha2 = (i + 1) / (double) segments * Math.PI * 2 - Math.PI / 2;

            builder.addVertex(matrix4f, (float) (x - Math.cos(alpha2) * offset), (float) (y + Math.sin(alpha2) * offset), 0F).setColor(opaque);
            builder.addVertex(matrix4f, (float) (x - Math.cos(alpha1) * offset), (float) (y + Math.sin(alpha1) * offset), 0F).setColor(opaque);
            builder.addVertex(matrix4f, (float) (x - Math.cos(alpha1) * radius), (float) (y + Math.sin(alpha1) * radius), 0F).setColor(shadow);
            builder.addVertex(matrix4f, (float) (x - Math.cos(alpha2) * offset), (float) (y + Math.sin(alpha2) * offset), 0F).setColor(opaque);
            builder.addVertex(matrix4f, (float) (x - Math.cos(alpha1) * radius), (float) (y + Math.sin(alpha1) * radius), 0F).setColor(shadow);
            builder.addVertex(matrix4f, (float) (x - Math.cos(alpha2) * radius), (float) (y + Math.sin(alpha2) * radius), 0F).setColor(shadow);
        }

        this.flushColorBatch(builder);
    }

    /* Outline methods */

    public void outlineCenter(float x, float y, float offset, int color)
    {
        this.outlineCenter(x, y, offset, color, 1);
    }

    public void outlineCenter(float x, float y, float offset, int color, int border)
    {
        this.outline(x - offset, y - offset, x + offset, y + offset, color, border);
    }

    public void outline(float x1, float y1, float x2, float y2, int color)
    {
        this.outline(x1, y1, x2, y2, color, 1);
    }

    /**
     * Draw rectangle outline with given border.
     */
    public void outline(float x1, float y1, float x2, float y2, int color, int border)
    {
        this.box(x1, y1, x1 + border, y2, color);
        this.box(x2 - border, y1, x2, y2, color);
        this.box(x1 + border, y1, x2 - border, y1 + border, color);
        this.box(x1 + border, y2 - border, x2 - border, y2, color);
    }

    /* Icon */

    public void icon(Icon icon, float x, float y)
    {
        this.icon(icon, Colors.WHITE, x, y);
    }

    public void icon(Icon icon, int color, float x, float y)
    {
        this.icon(icon, color, x, y, 0F, 0F);
    }

    public void icon(Icon icon, float x, float y, float ax, float ay)
    {
        this.icon(icon, Colors.WHITE, x, y, ax, ay);
    }

    public void icon(Icon icon, int color, float x, float y, float ax, float ay)
    {
        if (icon.texture == null)
        {
            return;
        }

        x -= icon.w * ax;
        y -= icon.h * ay;

        this.texturedBox(BBSModClient.getTextures().getTexture(icon.texture), color, x, y, icon.w, icon.h, icon.x, icon.y, icon.x + icon.w, icon.y + icon.h, icon.textureW, icon.textureH);
    }

    public void iconArea(Icon icon, float x, float y, float w, float h)
    {
        this.iconArea(icon, Colors.WHITE, x, y, w, h);
    }

    public void iconArea(Icon icon, int color, float x, float y, float w, float h)
    {
        this.texturedArea(BBSModClient.getTextures().getTexture(icon.texture), color, x, y, w, h, icon.x, icon.y, icon.w, icon.h, icon.textureW, icon.textureH);
    }

    public void outlinedIcon(Icon icon, float x, float y, float ax, float ay)
    {
        this.outlinedIcon(icon, x, y, Colors.WHITE, ax, ay);
    }

    /**
     * Draw an icon with a black outline.
     */
    public void outlinedIcon(Icon icon, float x, float y, int color, float ax, float ay)
    {
        this.icon(icon, Colors.A100, x - 1, y, ax, ay);
        this.icon(icon, Colors.A100, x + 1, y, ax, ay);
        this.icon(icon, Colors.A100, x, y - 1, ax, ay);
        this.icon(icon, Colors.A100, x, y + 1, ax, ay);
        this.icon(icon, color, x, y, ax, ay);
    }

    /* Textured box */

    public void fullTexturedBox(Texture texture, float x, float y, float w, float h)
    {
        this.fullTexturedBox(texture, Colors.WHITE, x, y, w, h);
    }

    public void fullTexturedBox(Texture texture, int color, float x, float y, float w, float h)
    {
        this.texturedBox(texture, color, x, y, w, h, 0, 0, w, h, (int) w, (int) h);
    }

    public void texturedBox(Texture texture, int color, float x, float y, float w, float h, float u1, float v1, float u2, float v2)
    {
        this.texturedBox(texture, color, x, y, w, h, u1, v1, u2, v2, texture.width, texture.height);
    }

    public void texturedBox(Texture texture, int color, float x, float y, float w, float h, float u, float v)
    {
        this.texturedBox(texture, color, x, y, w, h, u, v, u + w, v + h, texture.width, texture.height);
    }

    public void texturedBox(Texture texture, int color, float x, float y, float w, float h, float u1, float v1, float u2, float v2, int textureW, int textureH)
    {
        this.texturedBox(BBSShaders::getTexture, texture, color, x, y, w, h, u1, v1, u2, v2, textureW, textureH);
    }

    public void texturedBox(Supplier<BBSShader> shader, Texture texture, int color, float x, float y, float w, float h, float u1, float v1, float u2, float v2, int textureW, int textureH)
    {
        if (w == 0F || h == 0F || textureW <= 0 || textureH <= 0)
        {
            return;
        }

        BufferBuilder builder = this.beginBatch(PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_TEX_COLOR);

        this.fillTexturedBox(builder, this.getMatrix(), color, x, y, w, h, u1, v1, u2, v2, textureW, textureH);
        this.flushBatch(builder, texture, shader.get());
    }

    private void fillTexturedBox(BufferBuilder builder, Matrix4f matrix, int color, float x, float y, float w, float h, float u1, float v1, float u2, float v2, int textureW, int textureH)
    {
        builder.addVertex(matrix, x, y + h, 0F).setUv(u1 / (float) textureW, v2 / (float) textureH).setColor(color);
        builder.addVertex(matrix, x + w, y + h, 0F).setUv(u2 / (float) textureW, v2 / (float) textureH).setColor(color);
        builder.addVertex(matrix, x + w, y, 0F).setUv(u2 / (float) textureW, v1 / (float) textureH).setColor(color);
        builder.addVertex(matrix, x, y + h, 0F).setUv(u1 / (float) textureW, v2 / (float) textureH).setColor(color);
        builder.addVertex(matrix, x + w, y, 0F).setUv(u2 / (float) textureW, v1 / (float) textureH).setColor(color);
        builder.addVertex(matrix, x, y, 0F).setUv(u1 / (float) textureW, v1 / (float) textureH).setColor(color);
    }

    /* Repeatable textured box */

    public void texturedArea(Texture texture, int color, float x, float y, float w, float h, float u, float v, float tileW, float tileH, int tw, int th)
    {
        if (w <= 0F || h <= 0F || tileW <= 0F || tileH <= 0F)
        {
            return;
        }

        int countX = (int) (((w - 1) / tileW) + 1);
        int countY = (int) (((h - 1) / tileH) + 1);
        float fillerX = w - (countX - 1) * tileW;
        float fillerY = h - (countY - 1) * tileH;

        Matrix4f matrix = this.getMatrix();
        BufferBuilder builder = this.beginBatch(PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_TEX_COLOR);

        for (int i = 0, c = countX * countY; i < c; i ++)
        {
            float ix = i % countX;
            float iy = i / countX;
            float xx = x + ix * tileW;
            float yy = y + iy * tileH;
            float xw = ix == countX - 1 ? fillerX : tileW;
            float yh = iy == countY - 1 ? fillerY : tileH;

            this.fillTexturedBox(builder, matrix, color, xx, yy, xw, yh, u, v, u + xw, v + yh, tw, th);
        }

        this.flushBatch(builder, texture, null);
    }

    /* Text with default font */

    public void text(String label, float x, float y, int color)
    {
        this.text(label, x, y, color, false);
    }

    public void text(String label, float x, float y)
    {
        this.text(label, x, y, Colors.WHITE, false);
    }

    public void textShadow(String label, float x, float y)
    {
        this.text(label, x, y, Colors.WHITE, true);
    }

    public void textShadow(String label, float x, float y, int color)
    {
        this.text(label, x, y, color, true);
    }

    public void text(String label, float x, float y, int color, boolean shadow)
    {
        this.drawTextDirect(label, x, y, color, shadow);
    }

    /** Actual text draw. */
    private void drawTextDirect(String label, float x, float y, int color, boolean shadow)
    {
        if (Colors.getA(color) <= 0F)
        {
            color = Colors.opaque(color);
        }

        GuiGraphicsExtractor graphics = this.getContext();

        graphics.pose().pushMatrix();

        try
        {
            graphics.pose().set(this.getGuiPose());
            graphics.text(this.font.getRenderer(), label, (int) x, (int) y, color, shadow);
        }
        finally
        {
            graphics.pose().popMatrix();
        }
    }

    /* Text helpers */

    public int wallText(String text, int x, int y, int color, int width)
    {
        return this.wallText(text, x, y, color, width, 12);
    }

    public int wallText(String text, int x, int y, int color, int width, int lineHeight)
    {
        return this.wallText(text, x, y, color, width, lineHeight, 0F, 0F);
    }

    public int wallText(String text, int x, int y, int color, int width, int lineHeight, float ax, float ay)
    {
        return wallText(text, x, y, color, width, lineHeight, ax, ay, true);
    }

    public int wallText(String text, int x, int y, int color, int width, int lineHeight, float ax, float ay, boolean shadow)
    {
        List<String> list = this.font.wrap(text, width);
        int h = (lineHeight * (list.size() - 1)) + this.font.getHeight();

        y -= h * ay;

        for (String string : list)
        {
            this.text(string.toString(), (int) (x + (width - this.font.getWidth(string)) * ax), y, color, shadow);

            y += lineHeight;
        }

        return h;
    }

    public void textCard(String text, float x, float y)
    {
        this.textCard(text, x, y, Colors.WHITE, Colors.A50);
    }

    /**
     * In this context, text card is a text with some background behind it
     */
    public void textCard(String text, float x, float y, int color, int background)
    {
        this.textCard(text, x, y, color, background, 3);
    }

    public void textCard(String text, float x, float y, int color, int background, float offset)
    {
        this.textCard(text, x, y, color, background, offset, true);
    }

    public void textCard(String text, float x, float y, int color, int background, float offset, boolean shadow)
    {
        int a = background >> 24 & 0xff;

        if (a != 0)
        {
            this.box(x - offset, y - offset, x + this.font.getWidth(text) + offset - 1, y + this.font.getHeight() + offset, background);
        }

        this.text(text, x, y, color, shadow);
    }

    public void hoverLabel(UIContext context, Area area, String label)
    {
        int tw = this.font.getWidth(label);
        int x = MathUtils.clamp(context.mouseX + 12, area.x, area.ex() - tw - 4);
        int y = MathUtils.clamp(context.mouseY - 4, area.y, area.ey() - this.font.getHeight() - 2);

        this.box(x - 3, y - 2, x + tw + 3, y + this.font.getHeight() + 1, Colors.A75);
        this.text(label, x, y, Colors.WHITE);
    }

    public void item(ItemStack stack, int x, int y)
    {
        GuiGraphicsExtractor graphics = this.getContext();

        graphics.pose().pushMatrix();

        try
        {
            graphics.pose().set(this.getGuiPose());
            graphics.item(stack, x, y);
            graphics.itemDecorations(this.font.getRenderer(), stack, x, y);
        }
        finally
        {
            graphics.pose().popMatrix();
        }
    }

    public void flush()
    {
        this.getContext().guiRenderState.nextStratum();
    }

    @Override
    public void close()
    {
        for (ByteBufferBuilder buffer : this.buffers.values())
        {
            buffer.close();
        }

        this.buffers.clear();
        this.textures.clear();

        while (this.scissors > 0)
        {
            this.context.scissorStack.pop();
            this.scissors--;
        }

        this.context = null;
    }
}
