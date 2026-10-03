package mchorse.bbs_mod.utils.iris;

import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.CollectionUtils;
import net.minecraft.client.renderer.texture.AbstractTexture;

public class IrisTextureWrapper extends AbstractTexture
{
    public final Link link;
    public final AbstractTexture fallback;
    public final int index;

    public IrisTextureWrapper(Link link, int index)
    {
        this(link, null, index);
    }

    public IrisTextureWrapper(Link link, AbstractTexture fallback, int index)
    {
        this.link = link;
        this.fallback = fallback;
        this.index = index;
    }

    private Texture resolve()
    {
        Texture texture = BBSModClient.getTextures().getTexture(this.link, TextureFilter.NEAREST, true);

        if ((texture == null || texture == BBSModClient.getTextures().getError()) && this.fallback != null)
        {
            return null;
        }

        if (texture == null)
        {
            return BBSModClient.getTextures().getError();
        }

        if (this.index >= 0 && texture.getParent() != null)
        {
            Texture frame = CollectionUtils.getSafe(texture.getParent().textures, this.index);

            if (frame != null)
            {
                return frame;
            }
        }

        return texture;
    }

    @Override
    public GpuTexture getTexture()
    {
        Texture texture = this.resolve();

        return texture == null ? this.fallback.getTexture() : texture.getTexture();
    }

    @Override
    public GpuTextureView getTextureView()
    {
        Texture texture = this.resolve();

        return texture == null ? this.fallback.getTextureView() : texture.getTextureView();
    }

    @Override
    public GpuSampler getSampler()
    {
        Texture texture = this.resolve();

        return texture == null ? this.fallback.getSampler() : texture.getSampler();
    }

    @Override
    public void close()
    {
        BBSModClient.getTextures().delete(this.link);
    }
}
