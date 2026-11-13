package mchorse.bbs_mod.network;

import java.util.Collections;

import java.util.stream.Collectors;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.ActionManager;
import mchorse.bbs_mod.actions.ActionPlayer;
import mchorse.bbs_mod.film.replays.Inventory;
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
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.FilmManager;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.items.GunProperties;
import mchorse.bbs_mod.utils.ItemUtils;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.EnumUtils;
import mchorse.bbs_mod.utils.PermissionUtils;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.repos.RepositoryOperation;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;

public class ServerNetwork
{
    public static final int STATE_TRIGGER_MORPH = 0;
    public static final int STATE_TRIGGER_MAIN_HAND_ITEM = 1;
    public static final int STATE_TRIGGER_OFF_HAND_ITEM = 2;

    public static final ResourceLocation CLIENT_CLICKED_MODEL_BLOCK_PACKET = new ResourceLocation(BBSMod.MOD_ID, "c1");
    public static final ResourceLocation CLIENT_PLAYER_FORM_PACKET = new ResourceLocation(BBSMod.MOD_ID, "c2");
    public static final ResourceLocation CLIENT_PLAY_FILM_PACKET = new ResourceLocation(BBSMod.MOD_ID, "c3");
    public static final ResourceLocation CLIENT_MANAGER_DATA_PACKET = new ResourceLocation(BBSMod.MOD_ID, "c4");
    public static final ResourceLocation CLIENT_STOP_FILM_PACKET = new ResourceLocation(BBSMod.MOD_ID, "c5");
    public static final ResourceLocation CLIENT_HANDSHAKE = new ResourceLocation(BBSMod.MOD_ID, "c6");
    public static final ResourceLocation CLIENT_RECORDED_ACTIONS = new ResourceLocation(BBSMod.MOD_ID, "c7");
    public static final ResourceLocation CLIENT_ANIMATION_STATE_TRIGGER = new ResourceLocation(BBSMod.MOD_ID, "c8");
    public static final ResourceLocation CLIENT_CHEATS_PERMISSION = new ResourceLocation(BBSMod.MOD_ID, "c9");
    public static final ResourceLocation CLIENT_SHARED_FORM = new ResourceLocation(BBSMod.MOD_ID, "c10");
    public static final ResourceLocation CLIENT_ENTITY_FORM = new ResourceLocation(BBSMod.MOD_ID, "c11");
    public static final ResourceLocation CLIENT_ACTORS = new ResourceLocation(BBSMod.MOD_ID, "c12");
    public static final ResourceLocation CLIENT_GUN_PROPERTIES = new ResourceLocation(BBSMod.MOD_ID, "c13");
    public static final ResourceLocation CLIENT_PAUSE_FILM = new ResourceLocation(BBSMod.MOD_ID, "c14");
    public static final ResourceLocation CLIENT_SELECTED_SLOT = new ResourceLocation(BBSMod.MOD_ID, "c15");
    public static final ResourceLocation CLIENT_ANIMATION_STATE_MODEL_BLOCK_TRIGGER = new ResourceLocation(BBSMod.MOD_ID, "c16");
    public static final ResourceLocation CLIENT_REFRESH_MODEL_BLOCKS = new ResourceLocation(BBSMod.MOD_ID, "c17");
    public static final ResourceLocation CLIENT_REQUEST_FILM_RESYNC = new ResourceLocation(BBSMod.MOD_ID, "c18");
    public static final ResourceLocation CLIENT_RECENT_FILMS = new ResourceLocation(BBSMod.MOD_ID, "c19");

    public static final ResourceLocation SERVER_MODEL_BLOCK_FORM_PACKET = new ResourceLocation(BBSMod.MOD_ID, "s1");
    public static final ResourceLocation SERVER_MODEL_BLOCK_TRANSFORMS_PACKET = new ResourceLocation(BBSMod.MOD_ID, "s2");
    public static final ResourceLocation SERVER_PLAYER_FORM_PACKET = new ResourceLocation(BBSMod.MOD_ID, "s3");
    public static final ResourceLocation SERVER_MANAGER_DATA_PACKET = new ResourceLocation(BBSMod.MOD_ID, "s4");
    public static final ResourceLocation SERVER_ACTION_RECORDING = new ResourceLocation(BBSMod.MOD_ID, "s5");
    public static final ResourceLocation SERVER_TOGGLE_FILM = new ResourceLocation(BBSMod.MOD_ID, "s6");
    public static final ResourceLocation SERVER_ACTION_CONTROL = new ResourceLocation(BBSMod.MOD_ID, "s7");
    public static final ResourceLocation SERVER_FILM_DATA_SYNC = new ResourceLocation(BBSMod.MOD_ID, "s8");
    public static final ResourceLocation SERVER_PLAYER_TP = new ResourceLocation(BBSMod.MOD_ID, "s9");
    public static final ResourceLocation SERVER_ANIMATION_STATE_TRIGGER = new ResourceLocation(BBSMod.MOD_ID, "s10");
    public static final ResourceLocation SERVER_SHARED_FORM = new ResourceLocation(BBSMod.MOD_ID, "s11");
    public static final ResourceLocation SERVER_ZOOM = new ResourceLocation(BBSMod.MOD_ID, "s12");
    public static final ResourceLocation SERVER_PAUSE_FILM = new ResourceLocation(BBSMod.MOD_ID, "s13");
    public static final ResourceLocation SERVER_APPLY_FILM_PLAYER_SETTINGS = new ResourceLocation(BBSMod.MOD_ID, "s14");

    private static final Map<UUID, ServerPacketCrusher> INCOMING = new HashMap<>();
    private static ServerPacketCrusher crusher = new ServerPacketCrusher();

    public static void reset()
    {
        crusher.reset();
        INCOMING.clear();
    }

    public static void disconnect(UUID player)
    {
        INCOMING.remove(player);
    }

    private static void receive(EntityPlayerMP player, PacketBuffer buffer, IBufferReceiver receiver)
    {
        INCOMING.computeIfAbsent(player.getUniqueID(), (id) -> new ServerPacketCrusher()).receive(buffer, receiver);
    }

    public static void setup()
    {
        Network.registerServerReceiver(SERVER_MODEL_BLOCK_FORM_PACKET, ServerNetwork::handleModelBlockFormPacket);
        Network.registerServerReceiver(SERVER_MODEL_BLOCK_TRANSFORMS_PACKET, ServerNetwork::handleModelBlockTransformsPacket);
        Network.registerServerReceiver(SERVER_PLAYER_FORM_PACKET, ServerNetwork::handlePlayerFormPacket);
        Network.registerServerReceiver(SERVER_MANAGER_DATA_PACKET, ServerNetwork::handleManagerDataPacket);
        Network.registerServerReceiver(SERVER_ACTION_RECORDING, ServerNetwork::handleActionRecording);
        Network.registerServerReceiver(SERVER_TOGGLE_FILM, ServerNetwork::handleToggleFilm);
        Network.registerServerReceiver(SERVER_ACTION_CONTROL, ServerNetwork::handleActionControl);
        Network.registerServerReceiver(SERVER_FILM_DATA_SYNC, ServerNetwork::handleSyncData);
        Network.registerServerReceiver(SERVER_PLAYER_TP, ServerNetwork::handleTeleportPlayer);
        Network.registerServerReceiver(SERVER_ANIMATION_STATE_TRIGGER, ServerNetwork::handleAnimationStateTriggerPacket);
        Network.registerServerReceiver(SERVER_SHARED_FORM, ServerNetwork::handleSharedFormPacket);
        Network.registerServerReceiver(SERVER_ZOOM, ServerNetwork::handleZoomPacket);
        Network.registerServerReceiver(SERVER_PAUSE_FILM, ServerNetwork::handlePauseFilmPacket);
        Network.registerServerReceiver(SERVER_APPLY_FILM_PLAYER_SETTINGS, ServerNetwork::handleApplyFilmPlayerSettings);
    }

    /* Handlers */

    private static void handleModelBlockFormPacket(MinecraftServer server, EntityPlayerMP player, PacketBuffer buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        receive(player, buf, (bytes, packetByteBuf) ->
        {
            BlockPos pos = buf.readBlockPos();

            try
            {
                MapType data = (MapType) DataStorageUtils.readFromBytes(bytes);

                server.addScheduledTask(() ->
                {
                    World world = player.world;
                    TileEntity be = world.getTileEntity(pos);

                    if (be instanceof ModelBlockEntity modelBlock)
                    {
                        modelBlock.updateForm(data, world);
                    }
                });
            }
            catch (Exception e)
            {}
        });
    }

    private static void handleModelBlockTransformsPacket(MinecraftServer server, EntityPlayerMP player, PacketBuffer buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        receive(player, buf, (bytes, packetByteBuf) ->
        {
            try
            {
                MapType data = (MapType) DataStorageUtils.readFromBytes(bytes);

                server.addScheduledTask(() ->
                {
                    ItemStack stack = player.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND).copy();

                    if (stack.getItem() == BBSMod.MODEL_BLOCK_ITEM) stack.getOrCreateSubCompound("BlockEntityTag").setTag("Properties", DataStorageUtils.toNbt(data));
                    else if (stack.getItem() == BBSMod.GUN_ITEM) ItemUtils.getOrCreateTag(stack).setTag("GunData", DataStorageUtils.toNbt(data));

                    player.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, stack);
                });
            }
            catch (Exception e)
            {}
        });
    }

    private static void handlePlayerFormPacket(MinecraftServer server, EntityPlayerMP player, PacketBuffer buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        receive(player, buf, (bytes, packetByteBuf) ->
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

            server.addScheduledTask(() ->
            {
                Morph.getMorph(player).setForm(FormUtils.copy(finalForm));

                sendMorphToTracked(player, finalForm);
            });
        });
    }

    private static void handleManagerDataPacket(MinecraftServer server, EntityPlayerMP player, PacketBuffer buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        receive(player, buf, (bytes, packetByteBuf) ->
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

    private static void handleActionRecording(MinecraftServer server, EntityPlayerMP player, PacketBuffer buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        String filmId = buf.readString(32767);
        int replayId = buf.readInt();
        int tick = buf.readInt();
        int countdown = buf.readInt();
        boolean recording = buf.readBoolean();

        server.addScheduledTask(() ->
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

    private static void handleToggleFilm(MinecraftServer server, EntityPlayerMP player, PacketBuffer buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        String filmId = buf.readString(32767);
        boolean withCamera = buf.readBoolean();

        server.addScheduledTask(() ->
        {
            ActionPlayer actionPlayer = BBSMod.getActions().getPlayer(filmId);

            if (actionPlayer != null)
            {
                BBSMod.getActions().stop(filmId);

                for (EntityPlayerMP otherPlayer : server.getPlayerList().getPlayers())
                {
                    sendStopFilm(otherPlayer, filmId);
                }
            }
            else
            {
                sendPlayFilm(player, player.getServerWorld(), filmId, withCamera);
            }
        });
    }

    private static void handleActionControl(MinecraftServer server, EntityPlayerMP player, PacketBuffer buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        ActionManager actions = BBSMod.getActions();
        String filmId = buf.readString(32767);
        ActionState state = EnumUtils.getValue(buf.readByte(), ActionState.values(), ActionState.STOP);
        int tick = buf.readInt();

        server.addScheduledTask(() ->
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
                        actionPlayer = actions.play(player, player.getServerWorld(), film, tick, PlayerType.FILM_EDITOR);
                    }
                }
                else
                {
                    actions.stop(filmId);

                    actionPlayer = actions.play(player, player.getServerWorld(), actionPlayer.film, tick, PlayerType.FILM_EDITOR);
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

    private static void handleSyncData(MinecraftServer server, EntityPlayerMP player, PacketBuffer buf)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        receive(player, buf, (bytes, packetByteBuf) ->
        {
            String filmId = packetByteBuf.readString(32767);
            List<String> path = new ArrayList<>();

            for (int i = 0, c = buf.readInt(); i < c; i++)
            {
                path.add(buf.readString(32767));
            }

            BaseType data = DataStorageUtils.readFromBytes(bytes);

            server.addScheduledTask(() ->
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

    private static void handleTeleportPlayer(MinecraftServer server, EntityPlayerMP player, PacketBuffer buf)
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

        server.addScheduledTask(() ->
        {
            player.connection.setPlayerLocation(x, y, z, yaw, pitch);

            player.rotationYaw = yaw;
            player.rotationYawHead = yaw;
            player.renderYawOffset = bodyYaw;
            player.rotationPitch = pitch;
        });
    }

    private static void handleAnimationStateTriggerPacket(MinecraftServer server, EntityPlayerMP player, PacketBuffer buf)
    {
        String triggerId = buf.readString(32767);
        int type = buf.readInt();

        if (type != STATE_TRIGGER_MORPH && type != STATE_TRIGGER_MAIN_HAND_ITEM && type != STATE_TRIGGER_OFF_HAND_ITEM)
        {
            return;
        }

        server.addScheduledTask(() ->
        {
            for (EntityPlayerMP otherPlayer : Network.tracking(player))
            {
                if (otherPlayer != player)
                {
                    sendAnimationStateTrigger(otherPlayer, player, triggerId, type);
                }
            }
        });
    }

    private static void handleSharedFormPacket(MinecraftServer server, EntityPlayerMP player, PacketBuffer buf)
    {
        receive(player, buf, (bytes, packetByteBuf) ->
        {
            UUID playerUuid = packetByteBuf.readUniqueId();
            MapType data = (MapType) DataStorageUtils.readFromBytes(bytes);

            server.addScheduledTask(() ->
            {
                EntityPlayerMP otherPlayer = server.getPlayerList().getPlayerByUUID(playerUuid);

                if (otherPlayer != null)
                {
                    sendSharedForm(otherPlayer, data);
                }
            });
        });
    }

    private static void handleZoomPacket(MinecraftServer server, EntityPlayerMP player, PacketBuffer buf)
    {
        boolean zoom = buf.readBoolean();
        ItemStack main = player.getHeldItemMainhand();

        if (main.getItem() == BBSMod.GUN_ITEM)
        {
            GunProperties properties = GunProperties.get(main);
            String command = zoom ? properties.cmdZoomOn : properties.cmdZoomOff;

            if (!command.isEmpty())
            {
                server.getCommandManager().executeCommand(player, command);
            }
        }
    }

    private static void handlePauseFilmPacket(MinecraftServer server, EntityPlayerMP player, PacketBuffer buf)
    {
        String filmId = buf.readString(32767);

        ActionPlayer actionPlayer = BBSMod.getActions().getPlayer(filmId);

        if (actionPlayer != null)
        {
            actionPlayer.toggle();
        }

        for (EntityPlayerMP playerEntity : server.getPlayerList().getPlayers())
        {
            sendPauseFilm(playerEntity, filmId);
        }
    }

    private static void handleApplyFilmPlayerSettings(MinecraftServer server, EntityPlayerMP player, PacketBuffer buf)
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

        server.addScheduledTask(() ->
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

    public static void sendMorph(EntityPlayerMP player, int playerId, Form form)
    {
        crusher.send(player, CLIENT_PLAYER_FORM_PACKET, FormUtils.toData(form), (packetByteBuf) ->
        {
            packetByteBuf.writeInt(playerId);
        });
    }

    public static void sendMorphToTracked(EntityPlayerMP player, Form form)
    {
        sendMorph(player, player.getEntityId(), form);

        for (EntityPlayerMP otherPlayer : Network.tracking(player))
        {
            sendMorph(otherPlayer, player.getEntityId(), form);
        }
    }

    public static void sendClickedModelBlock(EntityPlayerMP player, BlockPos pos)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeBlockPos(pos);

        Network.sendToPlayer(player, CLIENT_CLICKED_MODEL_BLOCK_PACKET, buf);
    }

    public static void sendPlayFilm(EntityPlayerMP player, WorldServer world, String filmId, boolean withCamera)
    {
        try
        {
            Film film = BBSMod.getFilms().load(filmId);

            if (film != null)
            {
                BBSMod.getActions().play(player, world, film, 0);

                BaseType data = film.toData();

                crusher.send(world.playerEntities, CLIENT_PLAY_FILM_PACKET, data, (packetByteBuf) ->
                {
                    packetByteBuf.writeString(filmId);
                    packetByteBuf.writeBoolean(withCamera);
                });
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    public static void sendPlayFilm(EntityPlayerMP player, String filmId, boolean withCamera)
    {
        try
        {
            Film film = BBSMod.getFilms().load(filmId);

            if (film != null)
            {
                BBSMod.getActions().play(player, player.getServerWorld(), film, 0);

                crusher.send(player, CLIENT_PLAY_FILM_PACKET, film.toData(), (packetByteBuf) ->
                {
                    packetByteBuf.writeString(filmId);
                    packetByteBuf.writeBoolean(withCamera);
                });
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    public static void sendStopFilm(EntityPlayerMP player, String filmId)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeString(filmId);

        Network.sendToPlayer(player, CLIENT_STOP_FILM_PACKET, buf);
    }

    /**
     * Ask the editing client to re-send the whole film, used when a per-property
     * sync targets a path the server doesn't have (client/server desync).
     */
    public static void requestFilmResync(EntityPlayerMP player, String filmId)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeString(filmId);

        Network.sendToPlayer(player, CLIENT_REQUEST_FILM_RESYNC, buf);
    }

    public static void sendManagerData(EntityPlayerMP player, int callbackId, RepositoryOperation op, BaseType data)
    {
        crusher.send(player, CLIENT_MANAGER_DATA_PACKET, data, (packetByteBuf) ->
        {
            packetByteBuf.writeInt(callbackId);
            packetByteBuf.writeInt(op.ordinal());
        });
    }

    public static void sendRecordedActions(EntityPlayerMP player, String filmId, int replayId, int tick, Clips clips)
    {
        crusher.send(player, CLIENT_RECORDED_ACTIONS, clips.toData(), (packetByteBuf) ->
        {
            packetByteBuf.writeString(filmId);
            packetByteBuf.writeInt(replayId);
            packetByteBuf.writeInt(tick);
        });
    }

    public static void sendHandshake(MinecraftServer server, EntityPlayerMP player)
    {
        Network.sendToPlayer(player, ServerNetwork.CLIENT_HANDSHAKE, createHandshakeBuf(server));
    }

    private static PacketBuffer createHandshakeBuf(MinecraftServer server)
    {
        PacketBuffer buf = Network.createBuffer();
        String id = "";

        /* No need to do that in singleplayer */
        if (server.isSinglePlayer())
        {
            id = "";
        }

        buf.writeString(id);

        return buf;
    }

    /**
     * Send the list of recently opened films to given player (if they're
     * allowed to use the editor panels).
     */
    public static void sendRecentFilms(MinecraftServer server, EntityPlayerMP player)
    {
        if (!PermissionUtils.arePanelsAllowed(server, player))
        {
            return;
        }

        List<String> list = BBSMod.getRecentFilms().getRecent();
        PacketBuffer buf = Network.createBuffer();

        buf.writeInt(list.size());

        for (String id : list)
        {
            buf.writeString(id);
        }

        Network.sendToPlayer(player, CLIENT_RECENT_FILMS, buf);
    }

    public static void sendRecentFilmsToAll(MinecraftServer server)
    {
        /* Data packets are handled on the network thread, while the player
         * list must be iterated on the server thread */
        server.addScheduledTask(() ->
        {
            for (EntityPlayerMP player : Network.all(server))
            {
                sendRecentFilms(server, player);
            }
        });
    }

    public static void sendCheatsPermission(EntityPlayerMP player, boolean cheats)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeBoolean(cheats);

        Network.sendToPlayer(player, ServerNetwork.CLIENT_CHEATS_PERMISSION, buf);
    }

    public static void sendSharedForm(EntityPlayerMP player, MapType data)
    {
        crusher.send(player, CLIENT_SHARED_FORM, data, (packetByteBuf) ->
        {});
    }

    public static void sendEntityForm(EntityPlayerMP player, int entityId, Form form)
    {
        crusher.send(player, CLIENT_ENTITY_FORM, FormUtils.toData(form), (packetByteBuf) ->
        {
            packetByteBuf.writeInt(entityId);
        });
    }

    public static void sendActors(EntityPlayerMP player, String filmId, Map<String, EntityLivingBase> actors)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeString(filmId);
        buf.writeInt(actors.size());

        for (Map.Entry<String, EntityLivingBase> entry : actors.entrySet())
        {
            buf.writeString(entry.getKey());
            buf.writeInt(entry.getValue().getEntityId());
        }

        Network.sendToPlayer(player, CLIENT_ACTORS, buf);
    }

    public static void sendGunProperties(EntityPlayerMP player, GunProjectileEntity projectile)
    {
        PacketBuffer buf = Network.createBuffer();
        GunProperties properties = projectile.getProperties();

        buf.writeInt(projectile.getEntityId());
        properties.toNetwork(buf);

        Network.sendToPlayer(player, CLIENT_GUN_PROPERTIES, buf);
    }

    public static void sendPauseFilm(EntityPlayerMP player, String filmId)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeString(filmId);

        Network.sendToPlayer(player, CLIENT_PAUSE_FILM, buf);
    }

    public static void sendSelectedSlot(EntityPlayerMP player, int slot)
    {
        player.inventory.currentItem = slot;

        PacketBuffer buf = Network.createBuffer();

        buf.writeInt(slot);

        Network.sendToPlayer(player, CLIENT_SELECTED_SLOT, buf);
    }

    public static void sendMorphState(EntityPlayerMP player, String state)
    {
        sendAnimationStateTrigger(player, player, state, STATE_TRIGGER_MORPH);

        for (EntityPlayerMP otherPlayer : Network.tracking(player))
        {
            if (otherPlayer != player)
            {
                sendAnimationStateTrigger(otherPlayer, player, state, STATE_TRIGGER_MORPH);
            }
        }
    }

    private static void sendAnimationStateTrigger(EntityPlayerMP receiver, Entity entity, String trigger, int type)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeInt(entity.getEntityId());
        buf.writeString(trigger);
        buf.writeInt(type);

        Network.sendToPlayer(receiver, CLIENT_ANIMATION_STATE_TRIGGER, buf);
    }

    public static void sendModelBlockState(EntityPlayerMP player, BlockPos pos, String trigger)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeBlockPos(pos);
        buf.writeString(trigger);

        Network.sendToPlayer(player, CLIENT_ANIMATION_STATE_MODEL_BLOCK_TRIGGER, buf);
    }

    public static void sendReloadModelBlocks(EntityPlayerMP player, int tickRandom)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeInt(tickRandom);

        Network.sendToPlayer(player, CLIENT_REFRESH_MODEL_BLOCKS, buf);
    }
}
