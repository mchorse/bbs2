package mchorse.bbs_mod;

import net.minecraft.util.text.TextComponentTranslation;

import net.minecraft.util.text.TextComponentString;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.states.AnimationState;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.settings.Settings;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import mchorse.bbs_mod.commands.CoordinatesArgument;
import mchorse.bbs_mod.commands.PlayersArgument;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import mchorse.bbs_mod.commands.Commands;
import mchorse.bbs_mod.commands.CommandSource;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.gen.structure.template.TemplateManager;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.Collection;
import java.util.function.Predicate;

public class BBSCommands
{
    public static void register(CommandDispatcher<CommandSource> dispatcher, boolean dedicated)
    {
        Predicate<CommandSource> hasPermissions = (source) -> source.hasPermissionLevel(2);
        LiteralArgumentBuilder<CommandSource> bbs = Commands.literal("bbs").requires((source) -> true);

        registerMorphCommand(bbs, hasPermissions);
        registerModelBlockCommand(bbs, hasPermissions);
        registerMorphEntityCommand(bbs, hasPermissions);
        registerFilmsCommand(bbs, hasPermissions);
        registerDCCommand(bbs, hasPermissions);
        registerOnHeadCommand(bbs, hasPermissions);
        registerConfigCommand(bbs, hasPermissions);
        registerCheatsCommand(bbs, dedicated);
        registerBoomCommand(bbs, hasPermissions);
        registerStructureSaveCommand(bbs, hasPermissions);

        dispatcher.register(bbs);
    }

    private static void registerStructureSaveCommand(LiteralArgumentBuilder<CommandSource> bbs, Predicate<CommandSource> hasPermissions)
    {
        LiteralArgumentBuilder<CommandSource> structures = Commands.literal("structures").requires(hasPermissions);
        LiteralArgumentBuilder<CommandSource> save = Commands.literal("save");
        RequiredArgumentBuilder<CommandSource, String> name = Commands.argument("name", StringArgumentType.word());
        RequiredArgumentBuilder<CommandSource, CoordinatesArgument.Position> from = Commands.argument("from", CoordinatesArgument.blockPos());
        RequiredArgumentBuilder<CommandSource, CoordinatesArgument.Position> to = Commands.argument("to", CoordinatesArgument.blockPos());

        bbs.then(structures
            .then(save.then(name.then(from.then(to
                .executes(BBSCommands::saveStructure))))
        ));
    }

    private static void registerMorphCommand(LiteralArgumentBuilder<CommandSource> bbs, Predicate<CommandSource> hasPermissions)
    {
        LiteralArgumentBuilder<CommandSource> morph = Commands.literal("morph");
        RequiredArgumentBuilder<CommandSource, String> target = Commands.argument("target", PlayersArgument.players());
        RequiredArgumentBuilder<CommandSource, String> form = Commands.argument("form", StringArgumentType.greedyString());

        morph.then(target
            .executes(BBSCommands::morphCommandDemorph)
            .then(form.executes(BBSCommands::morphCommandMorph)));

        bbs.then(morph.requires(hasPermissions));
    }

    private static void registerModelBlockCommand(LiteralArgumentBuilder<CommandSource> bbs, Predicate<CommandSource> hasPermissions)
    {
        LiteralArgumentBuilder<CommandSource> modelBlock = Commands.literal("model_block");
        LiteralArgumentBuilder<CommandSource> playState = Commands.literal("play_state");
        RequiredArgumentBuilder<CommandSource, CoordinatesArgument.Position> coords = Commands.argument("coords", CoordinatesArgument.blockPos());
        RequiredArgumentBuilder<CommandSource, String> state = Commands.argument("state", StringArgumentType.string());

        LiteralArgumentBuilder<CommandSource> refresh = Commands.literal("refresh");
        RequiredArgumentBuilder<CommandSource, Integer> randomRange = Commands.argument("random_range", IntegerArgumentType.integer());

        state.suggests((ctx, builder) ->
        {
            BlockPos pos = CoordinatesArgument.getBlockPos(ctx, "coords");
            TileEntity blockEntity = ctx.getSource().getWorld().getTileEntity(pos);

            if (blockEntity instanceof ModelBlockEntity block)
            {
                Form form = block.getProperties().getForm();

                if (form != null)
                {
                    for (AnimationState animationState : form.states.getAllTyped())
                    {
                        String customId = animationState.customId.get();

                        builder.suggest(customId.trim().isEmpty() ? animationState.id.get() : customId);
                    }
                }
            }

            return builder.buildFuture();
        });

        modelBlock.then(
            playState.then(
                coords.then(
                    state.executes((ctx) ->
                    {
                        BlockPos pos = CoordinatesArgument.getBlockPos(ctx, "coords");
                        String animationState = StringArgumentType.getString(ctx, "state");
                        TileEntity blockEntity = ctx.getSource().getWorld().getTileEntity(pos);

                        if (blockEntity instanceof ModelBlockEntity)
                        {
                            for (EntityPlayerMP player : ctx.getSource().getWorld().getPlayers(EntityPlayerMP.class, (player) -> true))
                            {
                                if (player.getPosition().distanceSq(pos) <= 64F)
                                {
                                    ServerNetwork.sendModelBlockState(player, pos, animationState);
                                }
                            }

                            return 1;
                        }

                        return 0;
                    })
                )
            )
        );

        modelBlock.then(
            refresh.then(
                randomRange.executes((ctx) ->
                {
                    int range = IntegerArgumentType.getInteger(ctx, "random_range");

                    for (EntityPlayerMP player : ctx.getSource().getServer().getPlayerList().getPlayers())
                    {
                        ServerNetwork.sendReloadModelBlocks(player, range);
                    }

                    return 1;
                })
            )
        );

        bbs.then(modelBlock.requires(hasPermissions));
    }

    private static void registerMorphEntityCommand(LiteralArgumentBuilder<CommandSource> bbs, Predicate<CommandSource> hasPermissions)
    {
        LiteralArgumentBuilder<CommandSource> morph = Commands.literal("morph_entity");

        morph.executes((source) ->
        {
            Entity entity = source.getSource().getEntity();

            if (entity instanceof EntityPlayerMP player)
            {
                Form form = Morph.getMobForm(player);

                if (form != null)
                {
                    ServerNetwork.sendMorphToTracked(player, form);
                    Morph.getMorph(entity).setForm(FormUtils.copy(form));
                }
            }

            return 1;
        });

        bbs.then(morph.requires(hasPermissions));
    }

    private static void registerFilmsCommand(LiteralArgumentBuilder<CommandSource> bbs, Predicate<CommandSource> hasPermissions)
    {
        LiteralArgumentBuilder<CommandSource> scene = Commands.literal("films");
        LiteralArgumentBuilder<CommandSource> play = Commands.literal("play");
        LiteralArgumentBuilder<CommandSource> stop = Commands.literal("stop");
        RequiredArgumentBuilder<CommandSource, String> target = Commands.argument("target", PlayersArgument.players());
        RequiredArgumentBuilder<CommandSource, String> playFilm = Commands.argument("film", StringArgumentType.string());
        RequiredArgumentBuilder<CommandSource, String> stopFilm = Commands.argument("film", StringArgumentType.string());
        RequiredArgumentBuilder<CommandSource, Boolean> camera = Commands.argument("camera", BoolArgumentType.bool());

        playFilm.suggests((ctx, builder) ->
        {
            for (String key : BBSMod.getFilms().getKeys())
            {
                builder.suggest(key);
            }

            return builder.buildFuture();
        });

        stopFilm.suggests((ctx, builder) ->
        {
            for (String key : BBSMod.getFilms().getKeys())
            {
                builder.suggest(key);
            }

            return builder.buildFuture();
        });

        scene.then(
            target.then(
                play.then(
                    playFilm.executes((source) -> sceneCommandPlay(source, true))
                        .then(
                            camera.executes((source) -> sceneCommandPlay(source, BoolArgumentType.getBool(source, "camera")))
                        )
                )
            )
            .then(
                stop.then(
                    stopFilm.executes(BBSCommands::sceneCommandStop)
                )
            )
        );

        bbs.then(scene.requires(hasPermissions));
    }

    private static void registerDCCommand(LiteralArgumentBuilder<CommandSource> bbs, Predicate<CommandSource> hasPermissions)
    {
        LiteralArgumentBuilder<CommandSource> dc = Commands.literal("dc");
        LiteralArgumentBuilder<CommandSource> shutdown = Commands.literal("shutdown");
        LiteralArgumentBuilder<CommandSource> start = Commands.literal("start");
        LiteralArgumentBuilder<CommandSource> stop = Commands.literal("stop");

        bbs.then(
            dc.requires(hasPermissions).then(start.executes(BBSCommands::DCCommandStart))
                .then(stop.executes(BBSCommands::DCCommandStop))
                .then(shutdown.executes(BBSCommands::DCCommandShutdown))
        );
    }

    private static void registerOnHeadCommand(LiteralArgumentBuilder<CommandSource> bbs, Predicate<CommandSource> hasPermissions)
    {
        LiteralArgumentBuilder<CommandSource> onHead = Commands.literal("on_head");

        bbs.then(onHead.requires(hasPermissions).executes(BBSCommands::onHead));
    }

    private static void registerConfigCommand(LiteralArgumentBuilder<CommandSource> bbs, Predicate<CommandSource> hasPermissions)
    {
        LiteralArgumentBuilder<CommandSource> config = Commands.literal("config");

        config.requires((ctx) -> ctx.hasPermissionLevel(4)).then(
            Commands.literal("set").then(
                Commands.argument("option", StringArgumentType.word())
                    .suggests((ctx, builder) ->
                    {
                        Settings settings = BBSMod.getSettings().modules.get("bbs");

                        if (settings != null)
                        {
                            for (ValueGroup value : settings.categories.values())
                            {
                                for (BaseValue baseValue : value.getAll())
                                {
                                    builder.suggest(value.getId() + "." + baseValue.getId());
                                }
                            }
                        }

                        return builder.buildFuture();
                    })
                    .then(
                        Commands.argument("value", StringArgumentType.greedyString()).executes((ctx) ->
                        {
                            Settings settings = BBSMod.getSettings().modules.get("bbs");

                            if (settings == null)
                            {
                                ctx.getSource().sendError(new TextComponentString("Settings module \"bbs\" isn't registered!"));

                                return 0;
                            }

                            String option = StringArgumentType.getString(ctx, "option");
                            String value = StringArgumentType.getString(ctx, "value");
                            BaseType valueType = DataToString.fromString(value);
                            String[] split = option.split("\\.");

                            if (valueType == null || split.length < 2)
                            {
                                ctx.getSource().sendError(new TextComponentString(valueType == null
                                    ? "Value \"" + value + "\" couldn't be parsed!"
                                    : "Option \"" + option + "\" must be in category.option format!"));

                                return 0;
                            }

                            BaseValue baseValue = settings.get(split[0], split[1]);

                            if (baseValue == null)
                            {
                                ctx.getSource().sendError(new TextComponentString("Option \"" + option + "\" wasn't found!"));

                                return 0;
                            }

                            baseValue.fromData(valueType);
                            BaseValue.bumpRevision();
                            settings.saveLater();

                            ctx.getSource().sendFeedback(() -> new TextComponentString(option + " = " + DataToString.toString(baseValue.toData())), false);

                            return 1;
                        })
                    )
            )
        );

        bbs.then(config.requires(hasPermissions));
    }

    private static void registerCheatsCommand(LiteralArgumentBuilder<CommandSource> bbs, boolean dedicated)
    {
        if (dedicated)
        {
            return;
        }

        bbs.then(
            Commands.literal("cheats").then(
                Commands.argument("enabled", BoolArgumentType.bool()).executes((ctx) ->
                {
                    MinecraftServer server = ctx.getSource().getServer();
                    boolean enabled = BoolArgumentType.getBool(ctx, "enabled");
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

                    return 1;
                })
            )
        );
    }

    private static void registerBoomCommand(LiteralArgumentBuilder<CommandSource> bbs, Predicate<CommandSource> hasPermissions)
    {
        bbs.then(
            Commands.literal("boom").requires(hasPermissions).then(
                Commands.argument("pos", CoordinatesArgument.vec3()).then(
                    Commands.argument("radius", FloatArgumentType.floatArg(1)).then(
                        Commands.argument("fire", BoolArgumentType.bool()).executes((ctx) ->
                        {
                            CommandSource source = ctx.getSource();
                            Vec3d pos = CoordinatesArgument.getVec3(ctx, "pos");
                            float radius = FloatArgumentType.getFloat(ctx, "radius");
                            boolean fire = BoolArgumentType.getBool(ctx, "fire");

                            source.getWorld().newExplosion(null, pos.x, pos.y, pos.z, radius, fire, true);

                            return 1;
                        })
                    )
                )
            )
        );
    }

    /**
     * /bbs morph McHorseYT - demorph (remove morph) player McHorseYT
     */
    private static int morphCommandDemorph(CommandContext<CommandSource> source) throws CommandSyntaxException
    {
        for (EntityPlayerMP entity : PlayersArgument.getPlayers(source, "target"))
        {
            ServerNetwork.sendMorphToTracked(entity, null);
            Morph.getMorph(entity).setForm(null);
        }

        return 1;
    }

    /**
     * /bbs morph McHorse {id:"bbs:model",model:"butterfly",texture:"assets:models/butterfly/yellow.png"}
     *
     * Morphs player McHorseYT into a butterfly model with yellow skin
     */
    private static int morphCommandMorph(CommandContext<CommandSource> source) throws CommandSyntaxException
    {
        Collection<EntityPlayerMP> players = PlayersArgument.getPlayers(source, "target");
        String formData = StringArgumentType.getString(source, "form");

        try
        {
            Form form = FormUtils.fromData(DataToString.mapFromString(formData));

            for (EntityPlayerMP player : players)
            {
                ServerNetwork.sendMorphToTracked(player, form);
                Morph.getMorph(player).setForm(FormUtils.copy(form));
            }

            return 1;
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }

        return -1;
    }

    /**
     * /bbs film McHorseYT play test - Plays a film (with camera) to McHorseYT
     * /bbs film @a play test false - Plays a film (without camera) to all players
     */
    private static int sceneCommandPlay(CommandContext<CommandSource> source, boolean withCamera) throws CommandSyntaxException
    {
        Collection<EntityPlayerMP> players = PlayersArgument.getPlayers(source, "target");
        String filmId = StringArgumentType.getString(source, "film");

        for (EntityPlayerMP player : players)
        {
            ServerNetwork.sendPlayFilm(player, filmId, withCamera);
        }

        return 1;
    }

    /**
     * /bbs film McHorseYT stop test - Stops film playback
     */
    private static int sceneCommandStop(CommandContext<CommandSource> source) throws CommandSyntaxException
    {
        Collection<EntityPlayerMP> players = PlayersArgument.getPlayers(source, "target");
        String filmId = StringArgumentType.getString(source, "film");

        for (EntityPlayerMP player : players)
        {
            ServerNetwork.sendStopFilm(player, filmId);
        }

        return 1;
    }

    private static int DCCommandShutdown(CommandContext<CommandSource> source)
    {
        BBSMod.getActions().resetDamage(source.getSource().getWorld());

        return 1;
    }

    private static int DCCommandStart(CommandContext<CommandSource> source)
    {
        BBSMod.getActions().trackDamage(source.getSource().getWorld());

        return 1;
    }

    private static int DCCommandStop(CommandContext<CommandSource> source)
    {
        BBSMod.getActions().stopDamage(source.getSource().getWorld());

        return 1;
    }

    private static int onHead(CommandContext<CommandSource> source)
    {
        if (source.getSource().getEntity() instanceof EntityLivingBase livingEntity)
        {
            ItemStack stack = livingEntity.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND);

            if (!stack.isEmpty())
            {
                livingEntity.setItemStackToSlot(EntityEquipmentSlot.HEAD, stack.copy());
            }
        }

        return 1;
    }

    private static int saveStructure(CommandContext<CommandSource> source)
    {
        String name = StringArgumentType.getString(source, "name");
        BlockPos from = CoordinatesArgument.getBlockPos(source, "from");
        BlockPos to = CoordinatesArgument.getBlockPos(source, "to");

        WorldServer world = source.getSource().getWorld();
        TemplateManager structureTemplateManager = world.getStructureTemplateManager();
        Template structureTemplate;

        try
        {
            structureTemplate = structureTemplateManager.getTemplate(world.getMinecraftServer(), new ResourceLocation(name));
        }
        catch (IllegalArgumentException e)
        {
            return 0;
        }

        BlockPos min = new BlockPos(Math.min(from.getX(), to.getX()), Math.min(from.getY(), to.getY()), Math.min(from.getZ(), to.getZ()));
        BlockPos max = new BlockPos(Math.max(from.getX(), to.getX()), Math.max(from.getY(), to.getY()), Math.max(from.getZ(), to.getZ()));
        BlockPos size = max.subtract(min).add(1, 1, 1);

        structureTemplate.takeBlocksFromWorld(world, min, size, true, Blocks.STRUCTURE_VOID);

        try
        {
            if (structureTemplateManager.writeTemplate(world.getMinecraftServer(), new ResourceLocation(name)))
            {
                source.getSource().sendMessage(new TextComponentTranslation("commands.bbs.structure.save.success", name));

                return 1;
            }
        }
        catch (IllegalArgumentException var7)
        {}

        return 0;
    }
}