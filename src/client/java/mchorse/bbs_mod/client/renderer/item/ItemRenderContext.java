package mchorse.bbs_mod.client.renderer.item;

import mchorse.bbs_mod.graphics.LightmapTextureManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import java.util.ArrayDeque;
import java.util.Deque;

public class ItemRenderContext
{
    private static final Deque<TransformType> TRANSFORMS = new ArrayDeque<>();

    public static void push(TransformType type)
    {
        TRANSFORMS.push(type);
    }

    public static void pop()
    {
        if (!TRANSFORMS.isEmpty())
        {
            TRANSFORMS.pop();
        }
    }

    public static TransformType get()
    {
        return TRANSFORMS.isEmpty() ? TransformType.NONE : TRANSFORMS.peek();
    }

    public static int getLight()
    {
        return get() == TransformType.GUI ? LightmapTextureManager.MAX_LIGHT_COORDINATE : (int) OpenGlHelper.lastBrightnessX | (int) OpenGlHelper.lastBrightnessY << 16;
    }
}
