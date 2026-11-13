package mchorse.bbs_mod.cubic.render;

import mchorse.bbs_mod.graphics.shaders.ShaderProgram;

public interface IModelRenderPass
{
    public default ShaderProgram getShader()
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

    /**
     * True when {@link #prepare(String, Object)} must run for each cube and mesh, for example
     * to give each one its own uniforms. Otherwise the renderer prepares a whole group's
     * material once and merges the visible cubes and meshes into fewer draws.
     */
    public default boolean preparesParts()
    {
        return false;
    }
}
