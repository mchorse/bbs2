package mchorse.bbs_mod.commands;

import com.mojang.brigadier.LiteralMessage;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.TextComponentTranslation;

import java.util.Collection;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

public class PlayersArgument implements ArgumentType<String>
{
    public static PlayersArgument players()
    {
        return new PlayersArgument();
    }

    public static Collection<EntityPlayerMP> getPlayers(CommandContext<CommandSource> context, String name) throws CommandSyntaxException
    {
        CommandSource source = context.getSource();

        try
        {
            return CommandBase.getPlayers(source.getServer(), source.getSender(), context.getArgument(name, String.class));
        }
        catch (CommandException e)
        {
            throw new SimpleCommandExceptionType(new LiteralMessage(new TextComponentTranslation(e.getMessage(), e.getErrorObjects()).getUnformattedText())).create();
        }
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException
    {
        int start = reader.getCursor();

        while (reader.canRead() && !Character.isWhitespace(reader.peek()))
        {
            reader.skip();
        }

        if (reader.getCursor() == start)
        {
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.readerExpectedSymbol().createWithContext(reader, "player");
        }

        return reader.getString().substring(start, reader.getCursor());
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder)
    {
        if (context.getSource() instanceof CommandSource source)
        {
            for (String name : source.getServer().getOnlinePlayerNames())
            {
                if (name.toLowerCase(Locale.ROOT).startsWith(builder.getRemainingLowerCase()))
                {
                    builder.suggest(name);
                }
            }

            for (String selector : new String[] {"@a", "@p", "@r", "@s"})
            {
                if (selector.startsWith(builder.getRemaining()))
                {
                    builder.suggest(selector);
                }
            }
        }

        return builder.buildFuture();
    }
}
