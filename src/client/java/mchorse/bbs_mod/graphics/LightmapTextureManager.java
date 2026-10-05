package mchorse.bbs_mod.graphics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.lang.reflect.Field;

public class LightmapTextureManager
{
    public static final int MAX_BLOCK_LIGHT_COORDINATE = 240;
    public static final int MAX_LIGHT_COORDINATE = 15728880;
    public static final LightmapTextureManager INSTANCE = new LightmapTextureManager();

    private static final Field TEXTURE = ReflectionHelper.findField(EntityRenderer.class, new String[] {"lightmapTexture", "field_78513_d"});

    public static int pack(int block, int sky)
    {
        return block << 4 | sky << 20;
    }

    public static int getBlockLightCoordinates(int packed)
    {
        return packed >> 4 & 15;
    }

    public static int getSkyLightCoordinates(int packed)
    {
        return packed >> 20 & 15;
    }

    public DynamicTexture getTexture()
    {
        try
        {
            return (DynamicTexture) TEXTURE.get(Minecraft.getMinecraft().entityRenderer);
        }
        catch (IllegalAccessException e)
        {
            throw new IllegalStateException("Cannot access the lightmap texture", e);
        }
    }

    public void enable()
    {
        Minecraft.getMinecraft().entityRenderer.enableLightmap();
    }

    public void disable()
    {
        Minecraft.getMinecraft().entityRenderer.disableLightmap();
    }
}
