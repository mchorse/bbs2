package mchorse.bbs_mod.network;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.ActionManager;
import mchorse.bbs_mod.actions.ActionPlayer;
import mchorse.bbs_mod.actions.ActionRecorder;
import mchorse.bbs_mod.actions.ActionState;
import mchorse.bbs_mod.actions.PlayerType;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ByteType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.entity.GunProjectileEntity;
import mchorse.bbs_mod.entity.IEntityFormProvider;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.FilmManager;
import mchorse.bbs_mod.film.replays.Inventory;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.items.GunProperties;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.EnumUtils;
import mchorse.bbs_mod.utils.ItemDataUtils;
import mchorse.bbs_mod.utils.PermissionUtils;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.repos.RepositoryOperation;
import net.fabricmc.fabric.api.networking.v1.FriendlyByteBufs;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ServerNetwork
{
    public static final int STATE_TRIGGER_MORPH = 0;
    public static final int STATE_TRIGGER_MAIN_HAND_ITEM = 1;
    public static final int STATE_TRIGGER_OFF_HAND_ITEM = 2;

    public static final Identifier CLIENT_CLICKED_MODEL_BLOCK_PACKET = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c1");
    public static final Identifier CLIENT_PLAYER_FORM_PACKET = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c2");
    public static final Identifier CLIENT_PLAY_FILM_PACKET = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c3");
    public static final Identifier CLIENT_MANAGER_DATA_PACKET = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c4");
    public static final Identifier CLIENT_STOP_FILM_PACKET = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c5");
    public static final Identifier CLIENT_HANDSHAKE = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c6");
    public static final Identifier CLIENT_RECORDED_ACTIONS = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c7");
    public static final Identifier CLIENT_ANIMATION_STATE_TRIGGER = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c8");
    public static final Identifier CLIENT_CHEATS_PERMISSION = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c9");
    public static final Identifier CLIENT_SHARED_FORM = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c10");
    public static final Identifier CLIENT_ENTITY_FORM = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c11");
    public static final Identifier CLIENT_ACTORS = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c12");
    public static final Identifier CLIENT_GUN_PROPERTIES = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c13");
    public static final Identifier CLIENT_PAUSE_FILM = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c14");
    public static final Identifier CLIENT_SELECTED_SLOT = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c15");
    public static final Identifier CLIENT_ANIMATION_STATE_MODEL_BLOCK_TRIGGER = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c16");
    public static final Identifier CLIENT_REFRESH_MODEL_BLOCKS = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c17");
    public static final Identifier CLIENT_REQUEST_FILM_RESYNC = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c18");
    public static final Identifier CLIENT_RECENT_FILMS = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "c19");

    public static final Identifier SERVER_MODEL_BLOCK_FORM_PACKET = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "s1");
    public static final Identifier SERVER_MODEL_BLOCK_TRANSFORMS_PACKET = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "s2");
    public static final Identifier SERVER_PLAYER_FORM_PACKET = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "s3");
    public static final Identifier SERVER_MANAGER_DATA_PACKET = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "s4");
    public static final Identifier SERVER_ACTION_RECORDING = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "s5");
    public static final Identifier SERVER_TOGGLE_FILM = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "s6");
    public static final Identifier SERVER_ACTION_CONTROL = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "s7");
    public static final Identifier SERVER_FILM_DATA_SYNC = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "s8");
    public static final Identifier SERVER_PLAYER_TP = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "s9");
    public static final Identifier SERVER_ANIMATION_STATE_TRIGGER = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "s10");
    public static final Identifier SERVER_SHARED_FORM = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "s11");
    public static final Identifier SERVER_ZOOM = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "s12");
    public static final Identifier SERVER_PAUSE_FILM = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "s13");
    public static final Identifier SERVER_APPLY_FILM_PLAYER_SETTINGS = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "s14");

    private static ServerPacketCrusher crusher = new ServerPacketCrusher();

    public static void reset()
    {
        crusher.reset();
    }

    public static void setup()
    {
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_CLICKED_MODEL_BLOCK_PACKET);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_PLAYER_FORM_PACKET);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_PLAY_FILM_PACKET);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_MANAGER_DATA_PACKET);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_STOP_FILM_PACKET);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_HANDSHAKE);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_RECORDED_ACTIONS);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_ANIMATION_STATE_TRIGGER);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_CHEATS_PERMISSION);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_SHARED_FORM);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_ENTITY_FORM);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_ACTORS);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_GUN_PROPERTIES);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_PAUSE_FILM);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_SELECTED_SLOT);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_ANIMATION_STATE_MODEL_BLOCK_TRIGGER);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_REFRESH_MODEL_BLOCKS);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_REQUEST_FILM_RESYNC);
        BBSPayload.register(PayloadTypeRegistry.clientboundPlay(), CLIENT_RECENT_FILMS);

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> crusher.reset(handler));

        register(SERVER_MODEL_BLOCK_FORM_PACKET, ServerNetwork::handleModelBlockFormPacket);
        register(SERVER_MODEL_BLOCK_TRANSFORMS_PACKET, ServerNetwork::handleModelBlockTransformsPacket);
        register(SERVER_PLAYER_FORM_PACKET, ServerNetwork::handlePlayerFormPacket);
        register(SERVER_MANAGER_DATA_PACKET, ServerNetwork::handleManagerDataPacket);
        register(SERVER_ACTION_RECORDING, ServerNetwork::handleActionRecording);
        register(SERVER_TOGGLE_FILM, ServerNetwork::handleToggleFilm);
        register(SERVER_ACTION_CONTROL, ServerNetwork::handleActionControl);
        register(SERVER_FILM_DATA_SYNC, ServerNetwork::handleSyncData);
        register(SERVER_PLAYER_TP, ServerNetwork::handleTeleportPlayer);
        register(SERVER_ANIMATION_STATE_TRIGGER, ServerNetwork::handleAnimationStateTriggerPacket);
        register(SERVER_SHARED_FORM, ServerNetwork::handleSharedFormPacket);
        register(SERVER_ZOOM, ServerNetwork::handleZoomPacket);
        register(SERVER_PAUSE_FILM, ServerNetwork::handlePauseFilmPacket);
        register(SERVER_APPLY_FILM_PLAYER_SETTINGS, ServerNetwork::handleApplyFilmPlayerSettings);
    }

    private static void register(Identifier identifier, PacketHandler handler)
    {
        ServerPlayNetworking.registerGlobalReceiver(BBSPayload.register(PayloadTypeRegistry.serverboundPlay(), identifier), (payload, context) -> payload.handle((buf) -> handler.handle(context.server(), context.player(), buf)));
    }

    /* Handlers */

    private static void handleModelBlockFormPacket(MinecraftServer server, ServerPlayer player, FriendlyByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        crusher.receive(player.connection, SERVER_MODEL_BLOCK_FORM_PACKET, buf, (bytes, packetByteBuf) ->
        {
            BlockPos pos = buf.readBlockPos();

            try
            {
                MapType data = (MapType) DataStorageUtils.readFromBytes(bytes);

                server.execute(() ->
                {
                    Level world = player.level();
                    BlockEntity be = world.getBlockEntity(pos);

                    if (be instanceof ModelBlockEntity modelBlock)
                    {
                        modelBlock.updateForm(data, world);
                    }
                });
            }
            catch (Exception e)
            {
                e.printStackTrace();
            }
        });
    }

    private static void handleModelBlockTransformsPacket(MinecraftServer server, ServerPlayer player, FriendlyByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        crusher.receive(player.connection, SERVER_MODEL_BLOCK_TRANSFORMS_PACKET, buf, (bytes, packetByteBuf) ->
        {
            try
            {
                MapType data = (MapType) DataStorageUtils.readFromBytes(bytes);

                server.execute(() ->
                {
                    ItemStack stack = player.getItemBySlot(EquipmentSlot.MAINHAND).copy();

                    if (stack.getItem() == BBSMod.MODEL_BLOCK_ITEM) ItemDataUtils.setModelData(stack, data);
                    else if (stack.getItem() == BBSMod.GUN_ITEM) ItemDataUtils.setGunData(stack, data);

                    player.setItemSlot(EquipmentSlot.MAINHAND, stack);
                });
            }
            catch (Exception e)
            {
                e.printStackTrace();
            }
        });
    }

    private static void handlePlayerFormPacket(MinecraftServer server, ServerPlayer player, FriendlyByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        crusher.receive(player.connection, SERVER_PLAYER_FORM_PACKET, buf, (bytes, packetByteBuf) ->
        {
            Form form = null;

            try
            {
                if (DataStorageUtils.readFromBytes(bytes) instanceof MapType data)
                {
                    form = BBSMod.getForms().fromData(data);
                }
            }
            catch (Exception e)
            {}

            final Form finalForm = form;

            server.execute(() ->
            {
                Morph.getMorph(player).setForm(FormUtils.copy(finalForm));

                sendMorphToTracked(player, finalForm);
            });
        });
    }

    private static void handleManagerDataPacket(MinecraftServer server, ServerPlayer player, FriendlyByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        crusher.receive(player.connection, SERVER_MANAGER_DATA_PACKET, buf, (bytes, packetByteBuf) ->
        {
            MapType data = (MapType) DataStorageUtils.readFromBytes(bytes);
            int callbackId = packetByteBuf.readInt();
            RepositoryOperation op = RepositoryOperation.values()[packetByteBuf.readInt()];
            FilmManager films = BBSMod.getFilms();

            if (op == RepositoryOperation.LOAD)
            {
                String id = data.getString("id");
                Film film = films.load(id);

                if (film != null)
                {
                    if (BBSMod.getRecentFilms().addRecent(id))
                    {
                        sendRecentFilmsToAll(server);
                    }

                    sendManagerData(player, callbackId, op, film.toData());
                }
            }
            else if (op == RepositoryOperation.SAVE)
            {
                String id = data.getString("id");

                films.save(id, data.getMap("data"));

                if (BBSMod.getRecentFilms().addRecent(id))
                {
                    sendRecentFilmsToAll(server);
                }
            }
            else if (op == RepositoryOperation.RENAME)
            {
                String from = data.getString("from");
                String to = data.getString("to");

                if (films.rename(from, to) && BBSMod.getRecentFilms().onRenamed(from, to))
                {
                    sendRecentFilmsToAll(server);
                }
            }
            else if (op == RepositoryOperation.DELETE)
            {
                String id = data.getString("id");

                if (films.delete(id) && BBSMod.getRecentFilms().onDeleted(id))
                {
                    sendRecentFilmsToAll(server);
                }
            }
            else if (op == RepositoryOperation.KEYS)
            {
                ListType list = DataStorageUtils.stringListToData(films.getKeys());

                sendManagerData(player, callbackId, op, list);
            }
            else if (op == RepositoryOperation.ADD_FOLDER)
            {
                sendManagerData(player, callbackId, op, new ByteType(films.addFolder(data.getString("folder"))));
            }
            else if (op == RepositoryOperation.RENAME_FOLDER)
            {
                String from = data.getString("from");
                String to = data.getString("to");
                boolean renamed = films.renameFolder(from, to);

                if (renamed && BBSMod.getRecentFilms().onFolderRenamed(from, to))
                {
                    sendRecentFilmsToAll(server);
                }

                sendManagerData(player, callbackId, op, new ByteType(renamed));
            }
            else if (op == RepositoryOperation.DELETE_FOLDER)
            {
                sendManagerData(player, callbackId, op, new ByteType(films.deleteFolder(data.getString("folder"))));
            }
            else if (op == RepositoryOperation.BACKUP_KEYS)
            {
                String id = data.getString("id");
                ListType list = DataStorageUtils.stringListToData(films.getBackupKeys(id));

                sendManagerData(player, callbackId, op, list);
            }
            else if (op == RepositoryOperation.BACKUP_LOAD)
            {
                String id = data.getString("id");
                String backup = data.getString("backup");

                Film film = films.loadBackup(id, backup);

                sendManagerData(player, callbackId, op, film == null ? new ByteType(false) : film.toData());
            }
        });
    }

    private static void handleActionRecording(MinecraftServer server, ServerPlayer player, FriendlyByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        String filmId = buf.readUtf();
        int replayId = buf.readInt();
        int tick = buf.readInt();
        int countdown = buf.readInt();
        boolean recording = buf.readBoolean();

        server.execute(() ->
        {
            if (recording)
            {
                Film film = BBSMod.getFilms().load(filmId);

                if (film != null)
                {
                    BBSMod.getActions().startRecording(film, player, 0, countdown, replayId);
                }
            }
            else
            {
                ActionRecorder recorder = BBSMod.getActions().stopRecording(player);

                /* Null when the stop arrives twice, or after a disconnect */
                if (recorder != null)
                {
                    sendRecordedActions(player, filmId, replayId, tick, recorder.composeClips());
                }
            }
        });
    }

    private static void handleToggleFilm(MinecraftServer server, ServerPlayer player, FriendlyByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        String filmId = buf.readUtf();
        boolean withCamera = buf.readBoolean();

        server.execute(() ->
        {
            ActionPlayer actionPlayer = BBSMod.getActions().getPlayer(filmId);

            if (actionPlayer != null)
            {
                BBSMod.getActions().stop(filmId);

                for (ServerPlayer otherPlayer : server.getPlayerList().getPlayers())
                {
                    sendStopFilm(otherPlayer, filmId);
                }
            }
            else
            {
                sendPlayFilm(player, player.level(), filmId, withCamera);
            }
        });
    }

    private static void handleActionControl(MinecraftServer server, ServerPlayer player, FriendlyByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        ActionManager actions = BBSMod.getActions();
        String filmId = buf.readUtf();
        ActionState state = EnumUtils.getValue(buf.readByte(), ActionState.values(), ActionState.STOP);
        int tick = buf.readInt();

        server.execute(() ->
        {
            if (state == ActionState.SEEK)
            {
                ActionPlayer actionPlayer = actions.getPlayer(filmId);

                if (actionPlayer != null)
                {
                    actionPlayer.goTo(tick);
                }
            }
            else if (state == ActionState.PLAY)
            {
                ActionPlayer actionPlayer = actions.getPlayer(filmId);

                if (actionPlayer != null)
                {
                    actionPlayer.goTo(tick);
                    actionPlayer.playing = true;
                }
            }
            else if (state == ActionState.PAUSE)
            {
                ActionPlayer actionPlayer = actions.getPlayer(filmId);

                if (actionPlayer != null)
                {
                    actionPlayer.goTo(tick);
                    actionPlayer.playing = false;
                }
            }
            else if (state == ActionState.RESTART)
            {
                ActionPlayer actionPlayer = actions.getPlayer(filmId);

                if (actionPlayer == null)
                {
                    Film film = BBSMod.getFilms().load(filmId);

                    if (film != null)
                    {
                        actionPlayer = actions.play(player, player.level(), film, tick, PlayerType.FILM_EDITOR);
                    }
                }
                else
                {
                    actions.stop(filmId);

                    actionPlayer = actions.play(player, player.level(), actionPlayer.film, tick, PlayerType.FILM_EDITOR);
                }

                if (actionPlayer != null)
                {
                    actionPlayer.syncing = true;
                    actionPlayer.playing = false;

                    if (tick != 0)
                    {
                        actionPlayer.goTo(0, tick);
                    }
                }

                sendStopFilm(player, filmId);
            }
            else if (state == ActionState.STOP)
            {
                actions.stop(filmId);
            }
        });
    }

    private static void handleSyncData(MinecraftServer server, ServerPlayer player, FriendlyByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        crusher.receive(player.connection, SERVER_FILM_DATA_SYNC, buf, (bytes, packetByteBuf) ->
        {
            String filmId = packetByteBuf.readUtf();
            List<String> path = new ArrayList<>();

            for (int i = 0, c = buf.readInt(); i < c; i++)
            {
                path.add(buf.readUtf());
            }

            BaseType data = DataStorageUtils.readFromBytes(bytes);

            server.execute(() ->
            {
                try
                {
                    BBSMod.getActions().syncData(filmId, new DataPath(path), data);
                }
                catch (Exception e)
                {
                    /* Malformed or unsupported data must not take the server down */
                    e.printStackTrace();
                }
            });
        });
    }

    private static void handleTeleportPlayer(MinecraftServer server, ServerPlayer player, FriendlyByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        double x = buf.readDouble();
        double y = buf.readDouble();
        double z = buf.readDouble();
        float yaw = buf.readFloat();
        float bodyYaw = buf.readFloat();
        float pitch = buf.readFloat();

        server.execute(() ->
        {
            player.teleportTo(x, y, z);

            player.setYRot(yaw);
            player.setYHeadRot(yaw);
            player.setYBodyRot(bodyYaw);
            player.setXRot(pitch);
        });
    }

    private static void handleAnimationStateTriggerPacket(MinecraftServer server, ServerPlayer player, FriendlyByteBuf buf)
    {
        String triggerId = buf.readUtf();
        int type = buf.readInt();

        if (type != STATE_TRIGGER_MORPH && type != STATE_TRIGGER_MAIN_HAND_ITEM && type != STATE_TRIGGER_OFF_HAND_ITEM)
        {
            return;
        }

        server.execute(() ->
        {
            for (ServerPlayer otherPlayer : PlayerLookup.tracking(player))
            {
                if (otherPlayer != player)
                {
                    sendAnimationStateTrigger(otherPlayer, player, triggerId, type);
                }
            }
        });
    }

    private static void handleSharedFormPacket(MinecraftServer server, ServerPlayer player, FriendlyByteBuf buf)
    {
        crusher.receive(player.connection, SERVER_SHARED_FORM, buf, (bytes, packetByteBuf) ->
        {
            UUID playerUuid = packetByteBuf.readUUID();
            MapType data = (MapType) DataStorageUtils.readFromBytes(bytes);

            server.execute(() ->
            {
                ServerPlayer otherPlayer = server.getPlayerList().getPlayer(playerUuid);

                if (otherPlayer != null)
                {
                    sendSharedForm(otherPlayer, data);
                }
            });
        });
    }

    private static void handleZoomPacket(MinecraftServer server, ServerPlayer player, FriendlyByteBuf buf)
    {
        boolean zoom = buf.readBoolean();
        ItemStack main = player.getMainHandItem();

        if (main.getItem() == BBSMod.GUN_ITEM)
        {
            GunProperties properties = GunProperties.get(main);
            String command = zoom ? properties.cmdZoomOn : properties.cmdZoomOff;

            if (!command.isEmpty())
            {
                server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), command);
            }
        }
    }

    private static void handlePauseFilmPacket(MinecraftServer server, ServerPlayer player, FriendlyByteBuf buf)
    {
        String filmId = buf.readUtf();

        ActionPlayer actionPlayer = BBSMod.getActions().getPlayer(filmId);

        if (actionPlayer != null)
        {
            actionPlayer.toggle();
        }

        for (ServerPlayer playerEntity : server.getPlayerList().getPlayers())
        {
            sendPauseFilm(playerEntity, filmId);
        }
    }

    private static void handleApplyFilmPlayerSettings(MinecraftServer server, ServerPlayer player, FriendlyByteBuf buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        float hp = buf.readFloat();
        float hunger = buf.readFloat();
        int xpLevel = buf.readInt();
        float xpProgress = buf.readFloat();
        int invSize = buf.readInt();
        byte[] invBytes = invSize > 0 ? new byte[invSize] : null;

        if (invBytes != null)
        {
            buf.readBytes(invBytes);
        }

        final byte[] invBytesFinal = invBytes;

        server.execute(() ->
        {
            ActionPlayer.applyFilmPlayerSettingsTo(player, hp, hunger, xpLevel, xpProgress);

            if (invBytesFinal != null)
            {
                BaseType invData = DataStorageUtils.readFromBytes(invBytesFinal);

                if (invData.isList())
                {
                    Inventory.applyToPlayer(player, invData.asList());
                }
            }
        });
    }

    /* API */

    public static void sendMorph(ServerPlayer player, int playerId, Form form)
    {
        crusher.send(player, CLIENT_PLAYER_FORM_PACKET, FormUtils.toData(form), (packetByteBuf) ->
        {
            packetByteBuf.writeInt(playerId);
        });
    }

    public static void sendMorphToTracked(ServerPlayer player, Form form)
    {
        sendMorph(player, player.getId(), form);

        for (ServerPlayer otherPlayer : PlayerLookup.tracking(player))
        {
            sendMorph(otherPlayer, player.getId(), form);
        }
    }

    public static void sendClickedModelBlock(ServerPlayer player, BlockPos pos)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeBlockPos(pos);

        ServerPlayNetworking.send(player, BBSPayload.take(CLIENT_CLICKED_MODEL_BLOCK_PACKET, buf));
    }

    public static void sendPlayFilm(ServerPlayer player, ServerLevel world, String filmId, boolean withCamera)
    {
        try
        {
            Film film = BBSMod.getFilms().load(filmId);

            if (film != null)
            {
                BBSMod.getActions().play(player, world, film, 0);

                BaseType data = film.toData();

                crusher.send(world.players().stream().map((p) -> (Player) p).toList(), CLIENT_PLAY_FILM_PACKET, data, (packetByteBuf) ->
                {
                    packetByteBuf.writeUtf(filmId);
                    packetByteBuf.writeBoolean(withCamera);
                });
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    public static void sendPlayFilm(ServerPlayer player, String filmId, boolean withCamera)
    {
        try
        {
            Film film = BBSMod.getFilms().load(filmId);

            if (film != null)
            {
                BBSMod.getActions().play(player, player.level(), film, 0);

                crusher.send(player, CLIENT_PLAY_FILM_PACKET, film.toData(), (packetByteBuf) ->
                {
                    packetByteBuf.writeUtf(filmId);
                    packetByteBuf.writeBoolean(withCamera);
                });
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    public static void sendStopFilm(ServerPlayer player, String filmId)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeUtf(filmId);

        ServerPlayNetworking.send(player, BBSPayload.take(CLIENT_STOP_FILM_PACKET, buf));
    }

    /**
     * Ask the editing client to re-send the whole film, used when a per-property
     * sync targets a path the server doesn't have (client/server desync).
     */
    public static void requestFilmResync(ServerPlayer player, String filmId)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeUtf(filmId);

        ServerPlayNetworking.send(player, BBSPayload.take(CLIENT_REQUEST_FILM_RESYNC, buf));
    }

    public static void sendManagerData(ServerPlayer player, int callbackId, RepositoryOperation op, BaseType data)
    {
        crusher.send(player, CLIENT_MANAGER_DATA_PACKET, data, (packetByteBuf) ->
        {
            packetByteBuf.writeInt(callbackId);
            packetByteBuf.writeInt(op.ordinal());
        });
    }

    public static void sendRecordedActions(ServerPlayer player, String filmId, int replayId, int tick, Clips clips)
    {
        crusher.send(player, CLIENT_RECORDED_ACTIONS, clips.toData(), (packetByteBuf) ->
        {
            packetByteBuf.writeUtf(filmId);
            packetByteBuf.writeInt(replayId);
            packetByteBuf.writeInt(tick);
        });
    }

    public static void sendHandshake(MinecraftServer server, PacketSender packetSender)
    {
        packetSender.sendPacket(BBSPayload.take(ServerNetwork.CLIENT_HANDSHAKE, createHandshakeBuf(server)));
    }

    public static void sendHandshake(MinecraftServer server, ServerPlayer player)
    {
        ServerPlayNetworking.send(player, BBSPayload.take(ServerNetwork.CLIENT_HANDSHAKE, createHandshakeBuf(server)));
    }

    private static FriendlyByteBuf createHandshakeBuf(MinecraftServer server)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();
        String id = "";

        /* No need to do that in singleplayer */
        if (server.isSingleplayer())
        {
            id = "";
        }

        buf.writeUtf(id);

        return buf;
    }

    /**
     * Send the list of recently opened films to given player (if they're
     * allowed to use the editor panels).
     */
    public static void sendRecentFilms(MinecraftServer server, ServerPlayer player)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        List<String> list = BBSMod.getRecentFilms().getRecent();
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeInt(list.size());

        for (String id : list)
        {
            buf.writeUtf(id);
        }

        ServerPlayNetworking.send(player, BBSPayload.take(CLIENT_RECENT_FILMS, buf));
    }

    public static void sendRecentFilmsToAll(MinecraftServer server)
    {
        /* Data packets are handled on the network thread, while the player
         * list must be iterated on the server thread */
        server.execute(() ->
        {
            for (ServerPlayer player : PlayerLookup.all(server))
            {
                sendRecentFilms(server, player);
            }
        });
    }

    public static void sendCheatsPermission(ServerPlayer player, boolean cheats)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeBoolean(cheats);

        ServerPlayNetworking.send(player, BBSPayload.take(ServerNetwork.CLIENT_CHEATS_PERMISSION, buf));
    }

    public static void sendSharedForm(ServerPlayer player, MapType data)
    {
        crusher.send(player, CLIENT_SHARED_FORM, data, (packetByteBuf) ->
        {});
    }

    public static void sendEntityForm(ServerPlayer player, IEntityFormProvider actor)
    {
        crusher.send(player, CLIENT_ENTITY_FORM, FormUtils.toData(actor.getForm()), (packetByteBuf) ->
        {
            packetByteBuf.writeInt(actor.getEntityId());
        });
    }

    public static void sendActors(ServerPlayer player, String filmId, Map<String, LivingEntity> actors)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeUtf(filmId);
        buf.writeInt(actors.size());

        for (Map.Entry<String, LivingEntity> entry : actors.entrySet())
        {
            buf.writeUtf(entry.getKey());
            buf.writeInt(entry.getValue().getId());
        }

        ServerPlayNetworking.send(player, BBSPayload.take(CLIENT_ACTORS, buf));
    }

    public static void sendGunProperties(ServerPlayer player, GunProjectileEntity projectile)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();
        GunProperties properties = projectile.getProperties();

        buf.writeInt(projectile.getEntityId());
        properties.toNetwork(buf);

        ServerPlayNetworking.send(player, BBSPayload.take(CLIENT_GUN_PROPERTIES, buf));
    }

    public static void sendPauseFilm(ServerPlayer player, String filmId)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeUtf(filmId);

        ServerPlayNetworking.send(player, BBSPayload.take(CLIENT_PAUSE_FILM, buf));
    }

    public static void sendSelectedSlot(ServerPlayer player, int slot)
    {
        player.getInventory().setSelectedSlot(slot);

        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeInt(slot);

        ServerPlayNetworking.send(player, BBSPayload.take(CLIENT_SELECTED_SLOT, buf));
    }

    public static void sendMorphState(ServerPlayer player, String state)
    {
        sendAnimationStateTrigger(player, player, state, STATE_TRIGGER_MORPH);

        for (ServerPlayer otherPlayer : PlayerLookup.tracking(player))
        {
            if (otherPlayer != player)
            {
                sendAnimationStateTrigger(otherPlayer, player, state, STATE_TRIGGER_MORPH);
            }
        }
    }

    private static void sendAnimationStateTrigger(ServerPlayer receiver, Entity entity, String trigger, int type)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeInt(entity.getId());
        buf.writeUtf(trigger);
        buf.writeInt(type);

        ServerPlayNetworking.send(receiver, BBSPayload.take(CLIENT_ANIMATION_STATE_TRIGGER, buf));
    }

    public static void sendModelBlockState(ServerPlayer player, BlockPos pos, String trigger)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeBlockPos(pos);
        buf.writeUtf(trigger);

        ServerPlayNetworking.send(player, BBSPayload.take(CLIENT_ANIMATION_STATE_MODEL_BLOCK_TRIGGER, buf));
    }

    public static void sendReloadModelBlocks(ServerPlayer player, int tickRandom)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeInt(tickRandom);

        ServerPlayNetworking.send(player, BBSPayload.take(CLIENT_REFRESH_MODEL_BLOCKS, buf));
    }

    @FunctionalInterface
    private interface PacketHandler
    {
        void handle(MinecraftServer server, ServerPlayer player, FriendlyByteBuf buf);
    }
}
