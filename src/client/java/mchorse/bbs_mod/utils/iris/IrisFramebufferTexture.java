package mchorse.bbs_mod.utils.iris;

import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.resource.ResourceManager;

/**
 * Stands for a framebuffer form's colour texture in Iris' texture tracker, so that the
 * shader pack's specular sampler gets the texture captured with that colour.
 */
public class IrisFramebufferTexture extends AbstractTexture
{
    public final int albedo;
    public int specular;

    public IrisFramebufferTexture(int albedo)
    {
        this.albedo = albedo;
    }

    @Override
    public void load(ResourceManager manager)
    {}

    @Override
    public int getGlId()
    {
        return this.albedo;
    }

    @Override
    public void close()
    {}

    public static class Specular extends AbstractTexture
    {
        private final IrisFramebufferTexture owner;
        private final AbstractTexture fallback;

        public Specular(IrisFramebufferTexture owner, AbstractTexture fallback)
        {
            this.owner = owner;
            this.fallback = fallback;
        }

        @Override
        public void load(ResourceManager manager)
        {}

        @Override
        public int getGlId()
        {
            return this.owner.specular == 0 ? this.fallback.getGlId() : this.owner.specular;
        }

        @Override
        public void close()
        {}
    }
}
