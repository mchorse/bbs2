package mchorse.bbs_mod.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import mchorse.bbs_mod.BBSCommands;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

public class Commands extends CommandBase
{
    private final CommandDispatcher<CommandSource> dispatcher = new CommandDispatcher<>();

    public static LiteralArgumentBuilder<CommandSource> literal(String name)
    {
        return LiteralArgumentBuilder.literal(name);
    }

    public static <T> RequiredArgumentBuilder<CommandSource, T> argument(String name, ArgumentType<T> argument)
    {
        return RequiredArgumentBuilder.argument(name, argument);
    }

    public Commands(MinecraftServer server)
    {
        BBSCommands.register(this.dispatcher, server.isDedicatedServer());
    }

    @Override
    public String getName()
    {
        return "bbs";
    }

    @Override
    public String getUsage(ICommandSender sender)
    {
        return "/bbs <command>";
    }

    @Override
    public int getRequiredPermissionLevel()
    {
        return 0;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException
    {
        try
        {
            this.dispatcher.execute("bbs " + String.join(" ", args), new CommandSource(server, sender));
        }
        catch (CommandSyntaxException e)
        {
            throw new CommandException(e.getMessage());
        }
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, BlockPos targetPos)
    {
        List<String> result = new ArrayList<>();
        String input = "bbs " + String.join(" ", args);
        int start = input.lastIndexOf(' ') + 1;

        for (Suggestion suggestion : this.dispatcher.getCompletionSuggestions(this.dispatcher.parse(input, new CommandSource(server, sender))).join().getList())
        {
            String completed = suggestion.apply(input);

            result.add(completed.substring(Math.min(start, completed.length())));
        }

        return result;
    }
}
