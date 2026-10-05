package mchorse.bbs_mod.ui.utility;

import mchorse.bbs_mod.utils.CollectionUtils;

import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class CommandMacros
{
    public static final int DEFAULT_COLOR = 0x0088ff;

    public final List<Macro> macros = new ArrayList<>();

    private final File file;

    public CommandMacros(File file) throws IOException
    {
        this.file = file;

        if (!file.exists())
        {
            Macro gamerules = new Macro();
            gamerules.preset = "gamerules";
            gamerules.icon = "globe";
            gamerules.commands = "gamerule doDaylightCycle false\ngamerule doWeatherCycle false\ngamerule doWardenSpawning false\ngamerule doMobSpawning false\ngamerule doTraderSpawning false\ngamerule randomTickSpeed 3";

            Macro kill = new Macro();
            kill.preset = "kill";
            kill.icon = "skull";
            kill.color = 0xff4444;
            kill.commands = "kill @e[type=!player]";

            this.save(CollectionUtils.immutableList(gamerules, kill));

            return;
        }

        BaseType data = DataToString.read(file);

        if (!(data instanceof ListType list))
        {
            throw new IOException("Invalid command macros file");
        }

        for (BaseType entry : list)
        {
            if (!(entry instanceof MapType map) || !map.has("commands", BaseType.TYPE_STRING))
            {
                throw new IOException("Invalid command macro");
            }

            Macro macro = new Macro();
            macro.preset = map.getString("preset");
            macro.icon = map.getString("icon", "code");
            macro.color = map.getInt("color", DEFAULT_COLOR) & 0xffffff;
            macro.commands = map.getString("commands");
            this.macros.add(macro);
        }
    }

    public void save(List<Macro> macros) throws IOException
    {
        ListType list = new ListType();

        for (Macro macro : macros)
        {
            MapType map = new MapType();

            map.putString("preset", macro.preset);
            map.putString("icon", macro.icon);
            map.putInt("color", macro.color & 0xffffff);
            map.putString("commands", macro.commands);
            list.add(map);
        }

        DataToString.write(this.file, list, true);
        List<Macro> saved = new ArrayList<>(macros);

        this.macros.clear();
        this.macros.addAll(saved);
    }

    public static class Macro
    {
        public String preset = "";
        public String icon = "code";
        public int color = DEFAULT_COLOR;
        public String commands = "";

        public List<String> getCommands()
        {
            List<String> commands = new ArrayList<>();

            for (String line : this.commands.split("\\R"))
            {
                String command = line.trim();

                if (command.startsWith("/"))
                {
                    command = command.substring(1).trim();
                }

                if (!command.isEmpty())
                {
                    commands.add(command);
                }
            }

            return commands;
        }
    }
}
