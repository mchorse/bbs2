package mchorse.bbs_mod.commands;

import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.WorldServer;

import java.util.function.Supplier;

public class CommandSource
{
    private final MinecraftServer server;
    private final ICommandSender sender;

    public CommandSource(MinecraftServer server, ICommandSender sender)
    {
        this.server = server;
        this.sender = sender;
    }

    public ICommandSender getSender()
    {
        return this.sender;
    }

    public MinecraftServer getServer()
    {
        return this.server;
    }

    public WorldServer getWorld()
    {
        return (WorldServer) this.sender.getEntityWorld();
    }

    public Entity getEntity()
    {
        return this.sender.getCommandSenderEntity();
    }

    public Vec3d getPosition()
    {
        return this.sender.getPositionVector();
    }

    public boolean hasPermissionLevel(int level)
    {
        return this.sender.canUseCommand(level, "bbs");
    }

    public void sendMessage(ITextComponent message)
    {
        this.sender.sendMessage(message);
    }

    public void sendError(ITextComponent message)
    {
        message.getStyle().setColor(TextFormatting.RED);
        this.sendMessage(message);
    }

    public void sendFeedback(Supplier<ITextComponent> message, boolean broadcast)
    {
        ITextComponent component = message.get();

        this.sendMessage(component);

        if (broadcast)
        {
            this.server.getPlayerList().sendMessage(component);
        }
    }
}
