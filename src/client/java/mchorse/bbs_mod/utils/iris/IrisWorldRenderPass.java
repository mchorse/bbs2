package mchorse.bbs_mod.utils.iris;

import com.mojang.renderpearl.api.commands.RenderPass;
import mchorse.bbs_mod.graphics.BBSResumableRenderPass;
import net.irisshaders.iris.mixinterface.CustomPass;
import net.irisshaders.iris.mixinterface.RenderPassInterface;

import java.util.function.Supplier;

public final class IrisWorldRenderPass extends BBSResumableRenderPass
{
    private CustomPass customPass;

    public IrisWorldRenderPass(RenderPass delegate, Supplier<RenderPass> reopen)
    {
        super(delegate, reopen);

        this.customPass = ((RenderPassInterface) delegate).iris$getCustomPass();
    }

    @Override
    public void iris$setCustomPass(CustomPass pass)
    {
        this.customPass = pass;
        ((RenderPassInterface) this.delegate).iris$setCustomPass(pass);
    }

    @Override
    public CustomPass iris$getCustomPass()
    {
        return this.customPass;
    }

    @Override
    protected void restore()
    {
        ((RenderPassInterface) this.delegate).iris$setCustomPass(this.customPass);
        super.restore();
    }
}
