package mchorse.bbs_mod.graphics;

import com.mojang.renderpearl.api.pipeline.CompareOp;

public class RenderStates
{
    public static void depthAlways()
    {
        BBSRenderContext.current().setDepthFunction(CompareOp.ALWAYS_PASS);
    }

    public static void depthCloserOrEqual()
    {
        BBSRenderContext.current().setDepthFunction(CompareOp.GREATER_THAN_OR_EQUAL);
    }

    public static void depthCloser()
    {
        BBSRenderContext.current().setDepthFunction(CompareOp.GREATER_THAN);
    }

}
