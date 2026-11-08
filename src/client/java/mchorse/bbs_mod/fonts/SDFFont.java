package mchorse.bbs_mod.fonts;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.RenderState;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.TextColor;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * A TrueType font drawn from signed distance field glyphs, so its edges stay smooth at any scale.
 * Layout uses float advances and the font's kerning.
 */
public class SDFFont
{
    /** Glyphs are rasterized once at this pixel height, and the distance field scales from it. */
    private static final int BASE_SIZE = 64;
    private static final int SPREAD = 8;
    private static final int ON_EDGE = 128;
    private static final int PAGE_SIZE = 1024;
    private static final int GAP = 1;

    /** Minecraft's font is 9 units tall and offsets its shadow by 1 unit. */
    private static final float SHADOW_RATIO = 1F / 9F;

    private static final char FORMATTING = (char) 0xA7;

    private final ByteBuffer data;
    private final STBTTFontinfo info;
    private final float scale;
    private final float ascent;
    private final float descent;
    private final float lineGap;

    private final Int2ObjectMap<Glyph> glyphs = new Int2ObjectOpenHashMap<>();
    private final List<Texture> pages = new ArrayList<>();
    private int pageX;
    private int pageY;
    private int rowHeight;

    public static SDFFont load(File file) throws IOException
    {
        byte[] bytes = Files.readAllBytes(file.toPath());

        /* stb reads from this buffer for the whole life of the font, so it must be off-heap */
        ByteBuffer data = MemoryUtil.memAlloc(bytes.length);
        STBTTFontinfo info = STBTTFontinfo.malloc();

        data.put(bytes).flip();

        if (!STBTruetype.stbtt_InitFont(info, data))
        {
            info.free();
            MemoryUtil.memFree(data);

            throw new IOException("Not a TrueType font: " + file);
        }

        return new SDFFont(data, info);
    }

    private static int getShadowColor(int color)
    {
        return (color & 0xFCFCFC) >> 2 | color & 0xFF000000;
    }

    private static String getActiveFormatting(String line, String previous)
    {
        String active = previous;

        for (int i = 0; i < line.length() - 1; i++)
        {
            if (line.charAt(i) == FORMATTING)
            {
                ChatFormatting formatting = ChatFormatting.getByCode(line.charAt(i + 1));

                if (formatting == ChatFormatting.RESET)
                {
                    active = "";
                }
                else if (formatting != null && TextColor.fromLegacyFormat(formatting) != null)
                {
                    active = String.valueOf(FORMATTING) + line.charAt(i + 1);
                }
            }
        }

        return active;
    }

    private SDFFont(ByteBuffer data, STBTTFontinfo info)
    {
        this.data = data;
        this.info = info;
        this.scale = STBTruetype.stbtt_ScaleForPixelHeight(info, BASE_SIZE);

        try (MemoryStack stack = MemoryStack.stackPush())
        {
            IntBuffer ascent = stack.mallocInt(1);
            IntBuffer descent = stack.mallocInt(1);
            IntBuffer lineGap = stack.mallocInt(1);

            STBTruetype.stbtt_GetFontVMetrics(info, ascent, descent, lineGap);

            this.ascent = ascent.get(0) * this.scale;
            this.descent = descent.get(0) * this.scale;
            this.lineGap = lineGap.get(0) * this.scale;
        }
    }

    public IFont sized(float size)
    {
        return new SizedFont(this, size);
    }

    public float getHeight(float size)
    {
        return (this.ascent - this.descent) * size / BASE_SIZE;
    }

    public float getLineHeight(float size)
    {
        return (this.ascent - this.descent + this.lineGap) * size / BASE_SIZE;
    }

    public float getWidth(String text, float size)
    {
        float width = 0F;
        int previous = -1;

        for (int i = 0; i < text.length(); )
        {
            int codePoint = text.codePointAt(i);

            i += Character.charCount(codePoint);

            if (codePoint == FORMATTING)
            {
                i += 1;

                continue;
            }

            if (codePoint < 32)
            {
                continue;
            }

            Glyph glyph = this.getGlyph(codePoint);

            if (previous >= 0)
            {
                width += this.getKerning(previous, glyph.index);
            }

            width += glyph.advance;
            previous = glyph.index;
        }

        return width * size / BASE_SIZE;
    }

    public List<String> wrap(String text, float width, float size)
    {
        List<String> lines = new ArrayList<>();
        String formatting = "";

        for (String paragraph : text.split("\n", -1))
        {
            StringBuilder line = new StringBuilder(formatting);
            boolean empty = true;

            for (String word : paragraph.split(" ", -1))
            {
                String candidate = empty ? line + word : line + " " + word;

                if (!empty && this.getWidth(candidate, size) > width)
                {
                    String done = line.toString();

                    lines.add(done);
                    formatting = getActiveFormatting(done, formatting);
                    line = new StringBuilder(formatting).append(word);
                }
                else
                {
                    line = new StringBuilder(candidate);
                }

                empty = false;
            }

            String done = line.toString();

            lines.add(done);
            formatting = getActiveFormatting(done, formatting);
        }

        return lines;
    }

    public void draw(String text, float x, float y, float size, int color, boolean shadow)
    {
        boolean[] usedPages = this.prepare(text);
        BBSRenderContext render = BBSRenderContext.current();

        try (RenderState state = new RenderState())
        {
            for (int pass = shadow ? 0 : 1; pass < 2; pass++)
            {
                for (int page = 0; page < usedPages.length; page++)
                {
                    if (!usedPages[page])
                    {
                        continue;
                    }

                    BufferBuilder builder = render.begin(PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

                    this.emit(builder, text, x, y, size, color, pass == 0, page);
                    render.setTexture(0, this.pages.get(page));
                    render.draw(builder, BBSShaders.getSDFTextProgram());
                }
            }
        }
    }

    /**
     * Creates every glyph of the text up front (which may add pages), and returns which pages it draws from.
     */
    private boolean[] prepare(String text)
    {
        List<Glyph> glyphs = new ArrayList<>();

        for (int i = 0; i < text.length(); )
        {
            int codePoint = text.codePointAt(i);

            i += Character.charCount(codePoint);

            if (codePoint == FORMATTING)
            {
                i += 1;
            }
            else if (codePoint >= 32)
            {
                glyphs.add(this.getGlyph(codePoint));
            }
        }

        boolean[] used = new boolean[this.pages.size()];

        for (Glyph glyph : glyphs)
        {
            if (glyph.page >= 0)
            {
                used[glyph.page] = true;
            }
        }

        return used;
    }

    private void emit(BufferBuilder builder, String text, float x, float y, float size, int color, boolean shadow, int page)
    {
        float unit = size / BASE_SIZE;
        float offset = shadow ? size * SHADOW_RATIO : 0F;
        float penX = x + offset;
        float baseline = y + offset + this.ascent * unit;
        int current = shadow ? getShadowColor(color) : color;
        int previous = -1;

        for (int i = 0; i < text.length(); )
        {
            int codePoint = text.codePointAt(i);

            i += Character.charCount(codePoint);

            if (codePoint == FORMATTING)
            {
                if (i < text.length())
                {
                    current = this.applyFormatting(text.charAt(i), color, current, shadow);
                    i += 1;
                }

                continue;
            }

            if (codePoint < 32)
            {
                continue;
            }

            Glyph glyph = this.getGlyph(codePoint);

            if (previous >= 0)
            {
                penX += this.getKerning(previous, glyph.index) * unit;
            }

            if (glyph.page == page)
            {
                float x1 = penX + glyph.x * unit;
                float y1 = baseline + glyph.y * unit;
                float x2 = x1 + glyph.w * unit;
                float y2 = y1 + glyph.h * unit;

                builder.addVertex(x1, y1, 0F).setUv(glyph.u1, glyph.v1).setColor(current);
                builder.addVertex(x1, y2, 0F).setUv(glyph.u1, glyph.v2).setColor(current);
                builder.addVertex(x2, y2, 0F).setUv(glyph.u2, glyph.v2).setColor(current);
                builder.addVertex(x2, y1, 0F).setUv(glyph.u2, glyph.v1).setColor(current);
            }

            penX += glyph.advance * unit;
            previous = glyph.index;
        }
    }

    private int applyFormatting(char code, int color, int current, boolean shadow)
    {
        ChatFormatting formatting = ChatFormatting.getByCode(code);
        TextColor textColor = formatting == null ? null : TextColor.fromLegacyFormat(formatting);
        int result;

        if (formatting == ChatFormatting.RESET)
        {
            result = color;
        }
        else if (textColor != null)
        {
            result = color & 0xFF000000 | textColor.getValue();
        }
        else
        {
            return current;
        }

        return shadow ? getShadowColor(result) : result;
    }

    private float getKerning(int previous, int next)
    {
        return STBTruetype.stbtt_GetGlyphKernAdvance(this.info, previous, next) * this.scale;
    }

    private Glyph getGlyph(int codePoint)
    {
        Glyph glyph = this.glyphs.get(codePoint);

        if (glyph == null)
        {
            glyph = this.createGlyph(codePoint);

            this.glyphs.put(codePoint, glyph);
        }

        return glyph;
    }

    private Glyph createGlyph(int codePoint)
    {
        Glyph glyph = new Glyph(STBTruetype.stbtt_FindGlyphIndex(this.info, codePoint));

        try (MemoryStack stack = MemoryStack.stackPush())
        {
            IntBuffer advance = stack.mallocInt(1);
            IntBuffer bearing = stack.mallocInt(1);

            STBTruetype.stbtt_GetGlyphHMetrics(this.info, glyph.index, advance, bearing);

            glyph.advance = advance.get(0) * this.scale;
        }

        GlyphSDF sdf = GlyphSDF.generate(this.info, glyph.index, this.scale, SPREAD, ON_EDGE);

        if (sdf != null)
        {
            try
            {
                glyph.x = sdf.x;
                glyph.y = sdf.y;

                this.pack(glyph, sdf.pixels, sdf.width, sdf.height);
            }
            finally
            {
                sdf.delete();
            }
        }

        return glyph;
    }

    private void pack(Glyph glyph, ByteBuffer bitmap, int w, int h)
    {
        if (w + GAP * 2 > PAGE_SIZE || h + GAP * 2 > PAGE_SIZE)
        {
            return;
        }

        if (this.pages.isEmpty())
        {
            this.addPage();
        }

        if (this.pageX + w + GAP > PAGE_SIZE)
        {
            this.pageX = GAP;
            this.pageY += this.rowHeight + GAP;
            this.rowHeight = 0;
        }

        if (this.pageY + h + GAP > PAGE_SIZE)
        {
            this.addPage();
        }

        Texture page = this.pages.get(this.pages.size() - 1);

        RenderSystem.getDevice().createCommandEncoder().writeToTexture(page.getTexture(), bitmap, 0, 0, this.pageX, this.pageY, w, h);

        glyph.page = this.pages.size() - 1;
        glyph.w = w;
        glyph.h = h;
        glyph.u1 = this.pageX / (float) PAGE_SIZE;
        glyph.v1 = this.pageY / (float) PAGE_SIZE;
        glyph.u2 = (this.pageX + w) / (float) PAGE_SIZE;
        glyph.v2 = (this.pageY + h) / (float) PAGE_SIZE;

        this.pageX += w + GAP;
        this.rowHeight = Math.max(this.rowHeight, h);
    }

    private void addPage()
    {
        Texture texture = new Texture();
        ByteBuffer empty = MemoryUtil.memCalloc(PAGE_SIZE * PAGE_SIZE);

        try
        {
            texture.setFormat(TextureFormat.R_U8);
            texture.setSize(PAGE_SIZE, PAGE_SIZE);
            texture.setFilter(TextureFilter.LINEAR);
            texture.setWrap(TextureWrap.CLAMP_TO_EDGE);
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture.getTexture(), empty, 0, 0, 0, 0, PAGE_SIZE, PAGE_SIZE);
        }
        finally
        {
            MemoryUtil.memFree(empty);
        }

        this.pages.add(texture);
        this.pageX = GAP;
        this.pageY = GAP;
        this.rowHeight = 0;
    }

    public void delete()
    {
        for (Texture page : this.pages)
        {
            page.delete();
        }

        this.pages.clear();
        this.glyphs.clear();
        this.info.free();
        MemoryUtil.memFree(this.data);
    }

    private static class Glyph
    {
        public final int index;
        public float advance;
        public int page = -1;
        public float x;
        public float y;
        public float w;
        public float h;
        public float u1;
        public float v1;
        public float u2;
        public float v2;

        public Glyph(int index)
        {
            this.index = index;
        }
    }

    private static class SizedFont implements IFont
    {
        private final SDFFont font;
        private final float size;

        public SizedFont(SDFFont font, float size)
        {
            this.font = font;
            this.size = size;
        }

        @Override
        public float getWidth(String text)
        {
            return this.font.getWidth(text, this.size);
        }

        @Override
        public float getHeight()
        {
            return this.font.getHeight(this.size);
        }

        @Override
        public float getLineHeight()
        {
            return this.font.getLineHeight(this.size);
        }

        @Override
        public List<String> wrap(String text, float width)
        {
            return this.font.wrap(text, width, this.size);
        }

        @Override
        public void draw(String text, float x, float y, int color, boolean shadow)
        {
            this.font.draw(text, x, y, this.size, color, shadow);
        }
    }
}
