package mchorse.bbs_mod.graphics;

import net.minecraft.client.renderer.texture.DynamicTexture;

public class OverlayTexture implements AutoCloseable
{
    public static final int DEFAULT_UV = packUv(0, 10);

    private static DynamicTexture texture;

    public static int getU(float progress)
    {
        return (int) (progress * 15F);
    }

    public static int getV(boolean hurt)
    {
        return hurt ? 3 : 10;
    }

    public static int packUv(int u, int v)
    {
        return u | v << 16;
    }

    public static int getUv(float progress, boolean hurt)
    {
        return packUv(getU(progress), getV(hurt));
    }

    public static int getTexture()
    {
        if (texture == null)
        {
            texture = new DynamicTexture(16, 16);

            int[] pixels = texture.getTextureData();

            for (int y = 0; y < 16; y++)
            {
                for (int x = 0; x < 16; x++)
                {
                    int alpha = (int) ((1F - x / 15F * 0.75F) * 255F);

                    pixels[x + y * 16] = y < 8 ? 0xb2ff0000 : alpha << 24 | 0xffffff;
                }
            }

            texture.updateDynamicTexture();
        }

        return texture.getGlTextureId();
    }

    public void setupOverlayColor()
    {
        RenderSystem.setShaderTexture(1, getTexture());
    }

    public void teardownOverlayColor()
    {
        RenderSystem.setShaderTexture(1, 0);
    }

    @Override
    public void close()
    {
        if (texture != null)
        {
            texture.deleteGlTexture();
            texture = null;
        }
    }
}
