package mchorse.bbs_mod.graphics.texture;

import com.mojang.renderpearl.backend.opengl.GlConst;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.utils.resources.Pixels;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

public class Texture
{
    public int id;
    public int target;

    public int width;
    public int height;

    private boolean mipmap;
    private boolean mipmapEnabled;

    private AnimatedTexture parent;
    private TextureFormat format = TextureFormat.RGBA_U8;
    private TextureFilter filter = TextureFilter.NEAREST;

    public static Pixels pixelsFromTexture(Texture texture)
    {
        if (!texture.isValid())
        {
            return null;
        }

        ByteBuffer buffer = MemoryUtil.memAlloc(texture.width * texture.height * 4);

        texture.bind();
        RenderStates.getTexImage(GlConst.GL_RGBA, GlConst.GL_UNSIGNED_BYTE, MemoryUtil.memAddress(buffer));
        texture.unbind();

        return new Pixels(buffer, texture.width, texture.height);
    }

    public static Texture textureFromPixels(Pixels pixels, TextureFilter filter)
    {
        Texture texture = new Texture();

        texture.setFilter(filter);
        texture.uploadTexture(pixels);
        texture.unbind();

        return texture;
    }

    public Texture()
    {
        this.id = TextureUtil.generateTextureId();
        this.target = GlConst.GL_TEXTURE_2D;

        this.bind();
    }

    public void setParent(AnimatedTexture parent)
    {
        this.parent = parent;
    }

    public AnimatedTexture getParent()
    {
        return this.parent;
    }

    public TextureFormat getFormat()
    {
        return this.format;
    }

    public boolean isMipmap()
    {
        return this.mipmap;
    }

    public boolean isMipmapEnabled()
    {
        return this.mipmapEnabled;
    }

    public boolean isValid()
    {
        return this.id >= 0;
    }

    public void bind()
    {
        RenderSystem.bindTextureForSetup(this.id);
    }

    public void bind(int unit)
    {
        RenderSystem.activeTexture(GlConst.GL_TEXTURE0 + unit);
        RenderSystem.bindTextureForSetup(this.id);
    }

    public void unbind()
    {
        RenderSystem.bindTextureForSetup(0);
    }

    public void unbind(int unit)
    {
        RenderSystem.activeTexture(GlConst.GL_TEXTURE0 + unit);
        RenderSystem.bindTextureForSetup(0);
    }

    public void setFormat(TextureFormat format)
    {
        this.format = format;
    }

    public TextureFilter getFilter()
    {
        return this.filter;
    }

    public boolean isLinear()
    {
        return this.filter.isLinear();
    }

    public void setFilterMipmap(boolean linear, boolean mipmap)
    {
        this.mipmapEnabled = mipmap;
        this.setParameter(GL30.GL_TEXTURE_MAX_LEVEL, mipmap ? 4 : 0);

        if (mipmap && !this.isMipmap())
        {
            this.generateMipmap();
        }

        this.setFilter(linear ? TextureFilter.LINEAR : TextureFilter.NEAREST);
    }

    public void setFilter(TextureFilter filter)
    {
        this.filter = filter;

        int minFilter = this.mipmapEnabled ? (filter.isLinear() ? GL30.GL_LINEAR_MIPMAP_NEAREST : GL30.GL_NEAREST_MIPMAP_NEAREST) : filter.gl;

        this.setParameter(GlConst.GL_TEXTURE_MAG_FILTER, filter.gl);
        this.setParameter(GlConst.GL_TEXTURE_MIN_FILTER, minFilter);
    }

    public void setWrap(TextureWrap wrap)
    {
        this.setParameter(GlConst.GL_TEXTURE_WRAP_S, wrap.gl);
        this.setParameter(GlConst.GL_TEXTURE_WRAP_T, wrap.gl);
    }

    public void setWrapS(TextureWrap wrap)
    {
        this.setParameter(GlConst.GL_TEXTURE_WRAP_S, wrap.gl);
    }

    private void setParameter(int param, int value)
    {
        RenderSystem.texParameter(this.target, param, value);
    }

    public void delete()
    {
        TextureUtil.releaseTextureId(this.id);
        this.id = -1;
    }

    public void setSize(int width, int height)
    {
        this.width = width;
        this.height = height;

        /* GlStateManager._texImage2D only accepts IntBuffer, not an empty allocation. */
        GL11.glTexImage2D(this.target, 0, this.format.internal, width, height, 0, this.format.format, this.format.type, 0);
    }

    public void updateTexture(Pixels pixels)
    {
        this.updateTexture(this.target, pixels);
    }

    public void updateTexture(int target, Pixels pixels)
    {
        this.uploadTexture(target, 0, pixels.width, pixels.height, pixels.getBuffer());
    }

    public void uploadTexture(Pixels pixels)
    {
        this.uploadTexture(this.target, pixels);
    }

    public void uploadTexture(int target, Pixels pixels)
    {
        this.uploadTexture(target, 0, pixels);
    }

    public void uploadTexture(int target, int level, Pixels pixels)
    {
        /* Some textures might not be pixel aligned. For example FunkyFight's 398x444 avatar
         * wasn't aligned, and it caused some interesting visual issues when loading
         * the texture. This fixes it.
         *
         * https://www.khronos.org/opengl/wiki/Pixel_Transfer#Pixel_layout */
        RenderSystem.pixelStore(GlConst.GL_UNPACK_ALIGNMENT, 1);

        this.setFormat(pixels.bits == 4 ? TextureFormat.RGBA_U8 : TextureFormat.RGB_U8);
        this.uploadTexture(target, level, pixels.width, pixels.height, pixels.getBuffer());

        pixels.delete();
    }

    public void uploadTexture(int target, int level, int w, int h, ByteBuffer buffer)
    {
        RenderSystem.pixelStore(GlConst.GL_UNPACK_ROW_LENGTH, w);
        RenderSystem.pixelStore(GlConst.GL_UNPACK_SKIP_PIXELS, 0);
        RenderSystem.pixelStore(GlConst.GL_UNPACK_SKIP_ROWS, 0);

        /* GlStateManager._texImage2D only accepts IntBuffer. */
        GL11.glTexImage2D(target, level, this.format.internal, w, h, 0, this.format.format, this.format.type, buffer);

        if (level == 0)
        {
            this.width = w;
            this.height = h;
        }
    }

    public void generateMipmap()
    {
        this.mipmap = true;

        GL30.glGenerateMipmap(this.target);
    }
}
