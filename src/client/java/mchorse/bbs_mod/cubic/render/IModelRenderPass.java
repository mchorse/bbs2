package mchorse.bbs_mod.cubic.render;

import mchorse.bbs_mod.graphics.shader.BBSShader;

public interface IModelRenderPass
{
    public default BBSShader getShader()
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
