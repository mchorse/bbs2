package mchorse.bbs_mod;

import com.google.gson.JsonParser;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.cubic.animation.ActionConfig;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.states.AnimationState;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.settings.Settings;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.PlayerNotFoundException;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.gen.structure.template.TemplateManager;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

public class BBSCommands extends CommandBase
{
    private static ModelBlockEntity modelBlock(ICommandSender sender, BlockPos pos) throws CommandException
    {
        TileEntity tile = sender.getEntityWorld().getTileEntity(pos);

        if (!(tile instanceof ModelBlockEntity))
        {
            throw new CommandException("BBS: no model block at %s", pos);
        }

        return (ModelBlockEntity) tile;
    }

    private static EntityPlayerMP player(ICommandSender sender) throws CommandException
    {
        if (!(sender.getCommandSenderEntity() instanceof EntityPlayerMP))
        {
            throw new PlayerNotFoundException("commands.generic.player.unspecified");
        }

        return (EntityPlayerMP) sender.getCommandSenderEntity();
    }

    private static WorldServer world(ICommandSender sender) throws CommandException
    {
        if (!(sender.getEntityWorld() instanceof WorldServer))
        {
            throw new CommandException("BBS: server world required");
        }

        return (WorldServer) sender.getEntityWorld();
    }

    private static Form parseForm(String data) throws CommandException
    {
        try
        {
            Form form = FormUtils.fromData(DataToString.mapFromString(data));

            if (form == null)
            {
                throw new IllegalArgumentException("Unknown form type");
            }

            return form;
        }
        catch (RuntimeException e)
        {
            throw new CommandException("BBS: invalid form: %s", e.getMessage());
        }
    }

    private static StringArgument string(String[] args, int start) throws CommandException
    {
        if (!args[start].startsWith("\"") && !args[start].startsWith("'"))
        {
            return new StringArgument(args[start], start + 1);
        }

        StringBuilder quoted = new StringBuilder();
        char quote = args[start].charAt(0);

        for (int i = start; i < args.length; i++)
        {
            if (i > start)
            {
                quoted.append(' ');
            }

            quoted.append(args[i]);

            int last = quoted.length() - 1;

            if (last > 0 && quoted.charAt(last) == quote)
            {
                int slashes = 0;

                for (int j = last - 1; j >= 0 && quoted.charAt(j) == '\\'; j--)
                {
                    slashes++;
                }

                if ((slashes & 1) == 0)
                {
                    try
                    {
                        return new StringArgument(new JsonParser().parse(quoted.toString()).getAsString(), i + 1);
                    }
                    catch (RuntimeException e)
                    {
                        throw new CommandException("BBS: invalid quoted string");
                    }
                }
            }
        }

        throw new CommandException("BBS: unclosed quoted string");
    }

    private static List<String> stringCompletions(String[] args, int start, Collection<String> names)
    {
        List<String> completions = new ArrayList<>();
        String input = buildString(args, start);
        int offset = input.length() - args[args.length - 1].length();

        for (String name : names)
        {
            String completion = input.startsWith("\"") || name.contains(" ") || name.contains("\"") || name.contains("\\") ? DataToString.escapeQuoted(name) : name;

            if (doesStringStartWith(input, completion) || (offset == 0 && doesStringStartWith(input, name)))
            {
                completions.add(completion.substring(offset));
            }
        }

        return completions;
    }

    @Override
    public String getName()
    {
        return "bbs";
    }

    @Override
    public String getUsage(ICommandSender sender)
    {
        return "/bbs films|morph|morph_state|morph_entity|model_block|structures|dc|on_head|config|cheats|boom|model|set";
    }

    @Override
    public int getRequiredPermissionLevel()
    {
        return 0;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException
    {
        if (args.length == 0)
        {
            throw new WrongUsageException(this.getUsage(sender));
        }

        String command = args[0];

        if (command.equals("cheats"))
        {
            this.cheats(server, args);

            return;
        }

        if (!sender.canUseCommand(2, this.getName()))
        {
            throw new CommandException("commands.generic.permission");
        }

        switch (command)
        {
            case "morph":
                this.morph(server, sender, args);
                break;
            case "morph_state":
                this.morphState(server, sender, args);
                break;
            case "morph_entity":
                this.morphEntity(sender, args);
                break;
            case "films":
                this.films(server, sender, args);
                break;
            case "model_block":
                this.modelBlock(server, sender, args);
                break;
            case "structures":
                this.saveStructure(sender, args);
                break;
            case "dc":
                this.damageControl(sender, args);
                break;
            case "on_head":
                this.onHead(sender, args);
                break;
            case "config":
                this.config(sender, args);
                break;
            case "boom":
                this.boom(sender, args);
                break;
            case "model":
                this.placeModel(sender, args);
                break;
            case "set":
                this.setModel(sender, args);
                break;
            default:
                throw new WrongUsageException(this.getUsage(sender));
        }
    }

    private void cheats(MinecraftServer server, String[] args) throws CommandException
    {
        if (server.isDedicatedServer() || args.length != 2)
        {
            throw new WrongUsageException("/bbs cheats <true|false>");
        }

        boolean enabled = parseBoolean(args[1]);

        for (WorldServer world : server.worlds)
        {
            world.getWorldInfo().setAllowCommands(enabled);
        }

        server.getPlayerList().setCommandsAllowedForAll(enabled);

        for (EntityPlayerMP player : server.getPlayerList().getPlayers())
        {
            server.getPlayerList().updatePermissionLevel(player);
            ServerNetwork.sendCheatsPermission(player, enabled);
        }

        server.saveAllWorlds(false);
    }

    private void morph(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException
    {
        if (args.length < 2)
        {
            throw new WrongUsageException("/bbs morph <targets> [form]");
        }

        List<EntityPlayerMP> players = getPlayers(server, sender, args[1]);
        Form form = args.length == 2 ? null : parseForm(buildString(args, 2));

        for (EntityPlayerMP player : players)
        {
            ServerNetwork.sendMorphToTracked(player, form);
            Morph.getMorph(player).setForm(FormUtils.copy(form));
        }
    }

    /**
     * /bbs morph_state McHorseYT attack - Plays animation state "attack" on McHorseYT's morph
     */
    private void morphState(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException
    {
        if (args.length < 3)
        {
            throw new WrongUsageException("/bbs morph_state <targets> <state>");
        }

        StringArgument state = string(args, 2);

        if (state.next != args.length)
        {
            throw new WrongUsageException("/bbs morph_state <targets> <state>");
        }

        for (EntityPlayerMP player : getPlayers(server, sender, args[1]))
        {
            if (Morph.getMorph(player).getForm() != null)
            {
                ServerNetwork.sendMorphState(player, state.value);
            }
        }
    }

    private void morphEntity(ICommandSender sender, String[] args) throws CommandException
    {
        if (args.length != 1)
        {
            throw new WrongUsageException("/bbs morph_entity");
        }

        EntityPlayerMP target = player(sender);
        Form form = Morph.getMobForm(target);

        if (form != null)
        {
            ServerNetwork.sendMorphToTracked(target, form);
            Morph.getMorph(target).setForm(FormUtils.copy(form));
        }
    }

    private void films(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException
    {
        if (args.length < 4 || !(args[2].equals("play") || args[2].equals("stop")))
        {
            throw new WrongUsageException("/bbs films <targets> <play|stop> <film> [camera]");
        }

        StringArgument film = string(args, 3);
        boolean play = args[2].equals("play");

        if (args.length > film.next + (play ? 1 : 0))
        {
            throw new WrongUsageException("/bbs films <targets> <play|stop> <film> [camera]");
        }

        boolean camera = film.next == args.length || parseBoolean(args[film.next]);
        List<EntityPlayerMP> targets = getPlayers(server, sender, args[1]);

        if (play)
        {
            if (!BBSMod.getFilms().exists(film.value))
            {
                throw new CommandException("BBS: no film %s", film.value);
            }

            for (EntityPlayerMP target : targets)
            {
                ServerNetwork.sendPlayFilm(target, film.value, camera);
            }
        }
        else
        {
            BBSMod.getActions().stop(film.value);

            for (EntityPlayerMP target : targets)
            {
                ServerNetwork.sendStopFilm(target, film.value);
            }
        }
    }

    private void modelBlock(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException
    {
        if (args.length == 3 && args[1].equals("refresh"))
        {
            int range = parseInt(args[2]);

            for (EntityPlayerMP player : server.getPlayerList().getPlayers())
            {
                ServerNetwork.sendReloadModelBlocks(player, range);
            }

            return;
        }

        if (args.length >= 6 && args[1].equals("play_state"))
        {
            BlockPos pos = parseBlockPos(sender, args, 2, false);
            StringArgument state = string(args, 5);

            if (state.next != args.length)
            {
                throw new WrongUsageException("/bbs model_block play_state <x> <y> <z> <state>");
            }

            modelBlock(sender, pos);

            for (EntityPlayer player : sender.getEntityWorld().playerEntities)
            {
                if (player instanceof EntityPlayerMP && player.getPosition().distanceSq(pos) <= 64D)
                {
                    ServerNetwork.sendModelBlockState((EntityPlayerMP) player, pos, state.value);
                }
            }

            return;
        }

        throw new WrongUsageException("/bbs model_block play_state <x> <y> <z> <state> | /bbs model_block refresh <random_range>");
    }

    private void saveStructure(ICommandSender sender, String[] args) throws CommandException
    {
        if (args.length != 9 || !args[1].equals("save"))
        {
            throw new WrongUsageException("/bbs structures save <name> <x1> <y1> <z1> <x2> <y2> <z2>");
        }

        BlockPos from = parseBlockPos(sender, args, 3, false);
        BlockPos to = parseBlockPos(sender, args, 6, false);
        BlockPos min = new BlockPos(Math.min(from.getX(), to.getX()), Math.min(from.getY(), to.getY()), Math.min(from.getZ(), to.getZ()));
        BlockPos max = new BlockPos(Math.max(from.getX(), to.getX()), Math.max(from.getY(), to.getY()), Math.max(from.getZ(), to.getZ()));
        WorldServer world = world(sender);
        TemplateManager manager = world.getStructureTemplateManager();

        try
        {
            ResourceLocation name = new ResourceLocation(args[2]);
            Template template = manager.getTemplate(world.getMinecraftServer(), name);

            template.takeBlocksFromWorld(world, min, max.subtract(min).add(1, 1, 1), true, Blocks.STRUCTURE_VOID);

            if (manager.writeTemplate(world.getMinecraftServer(), name))
            {
                sender.sendMessage(new TextComponentTranslation("commands.bbs.structure.save.success", args[2]));

                return;
            }
        }
        catch (IllegalArgumentException e)
        {}

        throw new CommandException("BBS: could not save structure %s", args[2]);
    }

    private void damageControl(ICommandSender sender, String[] args) throws CommandException
    {
        if (args.length != 2)
        {
            throw new WrongUsageException("/bbs dc <start|stop|shutdown>");
        }

        switch (args[1])
        {
            case "start":
                BBSMod.getActions().trackDamage(world(sender));
                break;
            case "stop":
                BBSMod.getActions().stopDamage(world(sender));
                break;
            case "shutdown":
                BBSMod.getActions().resetDamage(world(sender));
                break;
            default:
                throw new WrongUsageException("/bbs dc <start|stop|shutdown>");
        }
    }

    private void onHead(ICommandSender sender, String[] args) throws CommandException
    {
        if (args.length != 1)
        {
            throw new WrongUsageException("/bbs on_head");
        }

        if (sender.getCommandSenderEntity() instanceof EntityLivingBase living)
        {
            ItemStack stack = living.getHeldItemMainhand();

            if (!stack.isEmpty())
            {
                living.setItemStackToSlot(EntityEquipmentSlot.HEAD, stack.copy());
            }
        }
    }

    private void config(ICommandSender sender, String[] args) throws CommandException
    {
        if (args.length < 4 || !args[1].equals("set"))
        {
            throw new WrongUsageException("/bbs config set <category.option> <value>");
        }

        Settings settings = BBSMod.getSettings().modules.get("bbs");
        String[] path = args[2].split("\\.");
        BaseValue value = settings == null || path.length < 2 ? null : settings.get(path[0], path[1]);

        if (value == null)
        {
            throw new CommandException("BBS: unknown setting %s", args[2]);
        }

        try
        {
            BaseType data = DataToString.fromString(buildString(args, 3));

            if (data == null)
            {
                throw new IllegalArgumentException("Empty value");
            }

            value.fromData(data);
            BaseValue.bumpRevision();
            settings.saveLater();
        }
        catch (RuntimeException e)
        {
            throw new CommandException("BBS: invalid value: %s", e.getMessage());
        }

        sender.sendMessage(new TextComponentString(args[2] + " = " + DataToString.toString(value.toData())));
    }

    private void boom(ICommandSender sender, String[] args) throws CommandException
    {
        if (args.length != 6)
        {
            throw new WrongUsageException("/bbs boom <x> <y> <z> <radius> <fire>");
        }

        Vec3d at = sender.getPositionVector();
        double x = parseCoordinate(at.x, args[1], true).getResult();
        double y = parseCoordinate(at.y, args[2], false).getResult();
        double z = parseCoordinate(at.z, args[3], true).getResult();
        float radius = (float) parseDouble(args[4], 1D, Float.MAX_VALUE);
        boolean fire = parseBoolean(args[5]);

        world(sender).newExplosion(null, x, y, z, radius, fire, true);
    }

    private void placeModel(ICommandSender sender, String[] args) throws CommandException
    {
        if (args.length < 2 || args.length > 3)
        {
            throw new WrongUsageException("/bbs model <id> [animation]");
        }

        EntityPlayerMP player = player(sender);
        BlockPos pos = player.getPosition().offset(player.getHorizontalFacing(), 3);

        if (!player.world.isAirBlock(pos))
        {
            throw new CommandException("BBS: placement position is occupied");
        }

        player.world.setBlockState(pos, BBSMod.MODEL_BLOCK.getDefaultState(), 3);

        ModelBlockEntity tile = modelBlock(sender, pos);
        ModelForm form = new ModelForm();

        form.model.set(args[1]);

        if (args.length > 2)
        {
            form.actions.get().actions.put("idle", new ActionConfig(args[2]));
        }

        tile.getProperties().setForm(form);
        tile.updateForm(tile.getProperties().toData(), player.world);
        sender.sendMessage(new TextComponentString("BBS: model " + args[1] + " at " + pos.getX() + " " + pos.getY() + " " + pos.getZ()));
    }

    private void setModel(ICommandSender sender, String[] args) throws CommandException
    {
        if (args.length < 5)
        {
            throw new WrongUsageException("/bbs set <x> <y> <z> <form>");
        }

        BlockPos pos = parseBlockPos(sender, args, 1, false);
        ModelBlockEntity tile = modelBlock(sender, pos);

        tile.getProperties().setForm(parseForm(buildString(args, 4)));
        tile.updateForm(tile.getProperties().toData(), sender.getEntityWorld());
    }

    @Override
    public boolean isUsernameIndex(String[] args, int index)
    {
        return index == 1 && args.length > 0 && (args[0].equals("morph") || args[0].equals("morph_state") || args[0].equals("films"));
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, BlockPos targetPos)
    {
        if (args.length == 0)
        {
            return Collections.emptyList();
        }

        if (args.length == 1)
        {
            List<String> commands = new ArrayList<>();

            if (!server.isDedicatedServer())
            {
                commands.add("cheats");
            }

            if (sender.canUseCommand(2, this.getName()))
            {
                Collections.addAll(commands, "films", "morph", "morph_state", "morph_entity", "model_block", "structures", "dc", "on_head", "config", "boom", "model", "set");
            }

            return getListOfStringsMatchingLastWord(args, commands);
        }

        if (args[0].equals("cheats"))
        {
            return !server.isDedicatedServer() && args.length == 2 ? getListOfStringsMatchingLastWord(args, "true", "false") : Collections.emptyList();
        }

        if (!sender.canUseCommand(2, this.getName()))
        {
            return Collections.emptyList();
        }

        if (args.length == 2 && (args[0].equals("morph") || args[0].equals("morph_state") || args[0].equals("films")))
        {
            List<String> players = new ArrayList<>();

            Collections.addAll(players, server.getOnlinePlayerNames());
            Collections.addAll(players, "@a", "@p", "@r", "@s");

            return getListOfStringsMatchingLastWord(args, players);
        }

        switch (args[0])
        {
            case "films":
                return this.filmCompletions(args);
            case "morph_state":
                return this.morphStateCompletions(server, sender, args);
            case "dc":
                if (args.length == 2)
                {
                    return getListOfStringsMatchingLastWord(args, "start", "stop", "shutdown");
                }

                break;
            case "structures":
                if (args.length == 2)
                {
                    return getListOfStringsMatchingLastWord(args, "save");
                }

                if (args[1].equals("save"))
                {
                    if (args.length >= 4 && args.length <= 6)
                    {
                        return getTabCompletionCoordinate(args, 3, targetPos);
                    }

                    if (args.length >= 7 && args.length <= 9)
                    {
                        return getTabCompletionCoordinate(args, 6, targetPos);
                    }
                }

                break;
            case "boom":
                if (args.length == 6)
                {
                    return getListOfStringsMatchingLastWord(args, "true", "false");
                }

            case "set":
                if (args.length >= 2 && args.length <= 4)
                {
                    return getTabCompletionCoordinate(args, 1, targetPos);
                }

                break;
            case "model_block":
                return this.modelBlockCompletions(sender, args, targetPos);
            case "config":
                return this.configCompletions(args);
        }

        return Collections.emptyList();
    }

    private List<String> filmCompletions(String[] args)
    {
        if (args.length == 3)
        {
            return getListOfStringsMatchingLastWord(args, "play", "stop");
        }

        if (args.length >= 4 && (args[2].equals("play") || args[2].equals("stop")))
        {
            try
            {
                StringArgument film = string(args, 3);

                if (film.next < args.length)
                {
                    return args[2].equals("play") && film.next == args.length - 1 ? getListOfStringsMatchingLastWord(args, "true", "false") : Collections.emptyList();
                }
            }
            catch (CommandException e)
            {}

            return stringCompletions(args, 3, BBSMod.getFilms().getKeys());
        }

        return Collections.emptyList();
    }

    private List<String> morphStateCompletions(MinecraftServer server, ICommandSender sender, String[] args)
    {
        try
        {
            List<String> names = new ArrayList<>();

            for (EntityPlayerMP player : getPlayers(server, sender, args[1]))
            {
                Form form = Morph.getMorph(player).getForm();

                if (form != null)
                {
                    for (AnimationState state : form.states.getAllTyped())
                    {
                        names.add(state.customId.get().trim().isEmpty() ? state.id.get() : state.customId.get());
                    }
                }
            }

            return stringCompletions(args, 2, names);
        }
        catch (CommandException e)
        {}

        return Collections.emptyList();
    }

    private List<String> modelBlockCompletions(ICommandSender sender, String[] args, BlockPos targetPos)
    {
        if (args.length == 2)
        {
            return getListOfStringsMatchingLastWord(args, "play_state", "refresh");
        }

        if (args[1].equals("play_state"))
        {
            if (args.length >= 3 && args.length <= 5)
            {
                return getTabCompletionCoordinate(args, 2, targetPos);
            }

            if (args.length >= 6)
            {
                try
                {
                    Form form = modelBlock(sender, parseBlockPos(sender, args, 2, false)).getProperties().getForm();
                    List<String> names = new ArrayList<>();

                    if (form != null)
                    {
                        for (AnimationState state : form.states.getAllTyped())
                        {
                            names.add(state.customId.get().trim().isEmpty() ? state.id.get() : state.customId.get());
                        }
                    }

                    return stringCompletions(args, 5, names);
                }
                catch (CommandException e)
                {}
            }
        }

        return Collections.emptyList();
    }

    private List<String> configCompletions(String[] args)
    {
        if (args.length == 2)
        {
            return getListOfStringsMatchingLastWord(args, "set");
        }

        if (args.length == 3 && args[1].equals("set"))
        {
            List<String> names = new ArrayList<>();
            Settings settings = BBSMod.getSettings().modules.get("bbs");

            if (settings != null)
            {
                for (ValueGroup group : settings.categories.values())
                {
                    for (BaseValue value : group.getAll())
                    {
                        names.add(group.getId() + "." + value.getId());
                    }
                }
            }

            return getListOfStringsMatchingLastWord(args, names);
        }

        return Collections.emptyList();
    }

    private static class StringArgument
    {
        public final String value;
        public final int next;

        public StringArgument(String value, int next)
        {
            this.value = value;
            this.next = next;
        }
    }
}
