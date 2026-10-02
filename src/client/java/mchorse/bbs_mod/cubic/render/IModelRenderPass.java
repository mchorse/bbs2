package mchorse.bbs_mod.cubic.render;

import net.minecraft.client.renderer.ShaderInstance;

public interface IModelRenderPass
{
    public default ShaderInstance getShader()
    {
        return null;
    }

    public default boolean isVisible(Object part)
    {
        return true;
    }

    public default boolean prepare(String material, Object part)
    {
        return true;
    }
}
