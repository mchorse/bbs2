package mchorse.bbs_mod.proxy;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSMod;
import net.minecraft.item.Item;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = BBSMod.MOD_ID, value = Side.CLIENT)
public class ClientProxy extends CommonProxy
{
    @SubscribeEvent
    public static void registerModels(ModelRegistryEvent event)
    {
        Item[] items = {BBSMod.MODEL_BLOCK_ITEM, BBSMod.GUN_ITEM, BBSMod.CHROMA_RED_BLOCK_ITEM, BBSMod.CHROMA_GREEN_BLOCK_ITEM, BBSMod.CHROMA_BLUE_BLOCK_ITEM, BBSMod.CHROMA_CYAN_BLOCK_ITEM, BBSMod.CHROMA_MAGENTA_BLOCK_ITEM, BBSMod.CHROMA_YELLOW_BLOCK_ITEM, BBSMod.CHROMA_BLACK_BLOCK_ITEM, BBSMod.CHROMA_WHITE_BLOCK_ITEM};

        for (Item item : items)
        {
            ModelLoader.setCustomModelResourceLocation(item, 0, new ModelResourceLocation(item.getRegistryName(), "inventory"));
        }
    }

    @Override
    public void init()
    {
        new BBSModClient().onInitializeClient();
    }
}
