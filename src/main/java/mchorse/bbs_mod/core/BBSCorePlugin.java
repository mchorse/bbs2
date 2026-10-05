package mchorse.bbs_mod.core;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import org.spongepowered.asm.mixin.Mixins;

import java.util.Map;

@IFMLLoadingPlugin.Name("BBS")
@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.SortingIndex(Integer.MIN_VALUE + 2)
@IFMLLoadingPlugin.TransformerExclusions("mchorse.bbs_mod.core.")
public class BBSCorePlugin implements IFMLLoadingPlugin
{
    @Override
    public String[] getASMTransformerClass()
    {
        return new String[0];
    }

    @Override
    public String getModContainerClass()
    {
        return null;
    }

    @Override
    public String getSetupClass()
    {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data)
    {
        /* MixinBooter must finish discovery before its classes can be referenced. */
        Mixins.addConfigurations("bbs.mixins.json", "bbs.client.mixins.json");
    }

    @Override
    public String getAccessTransformerClass()
    {
        return null;
    }
}
