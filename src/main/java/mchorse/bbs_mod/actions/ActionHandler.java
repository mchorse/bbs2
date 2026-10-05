package mchorse.bbs_mod.actions;

import mchorse.bbs_mod.actions.types.blocks.PlaceBlockActionClip;
import mchorse.bbs_mod.actions.types.chat.ChatActionClip;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public class ActionHandler
{
    private final ActionManager actions;

    public static void registerHandlers(ActionManager actions)
    {
        MinecraftForge.EVENT_BUS.register(new ActionHandler(actions));
    }

    public ActionHandler(ActionManager actions)
    {
        this.actions = actions;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void chat(ServerChatEvent event)
    {
        this.actions.addAction(event.getPlayer(), () ->
        {
            ChatActionClip clip = new ChatActionClip();

            clip.message.set(event.getMessage());

            return clip;
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void blockBroken(BlockEvent.BreakEvent event)
    {
        if (event.getPlayer() instanceof EntityPlayerMP player)
        {
            this.actions.addAction(player, () ->
            {
                BlockPos pos = event.getPos();
                PlaceBlockActionClip clip = new PlaceBlockActionClip();

                clip.state.set(Blocks.AIR.getDefaultState());
                clip.x.set(pos.getX());
                clip.y.set(pos.getY());
                clip.z.set(pos.getZ());
                clip.drop.set(player.interactionManager.getGameType() == GameType.SURVIVAL);

                return clip;
            });
        }
    }
}
