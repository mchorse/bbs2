package mchorse.bbs_mod.network;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.actions.ActionState;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.entity.GunProjectileEntity;
import mchorse.bbs_mod.entity.IEntityFormProvider;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.Films;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.items.GunProperties;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockPanel;
import mchorse.bbs_mod.ui.morphing.UIMorphingPanel;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.repos.RepositoryOperation;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.FriendlyByteBufs;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class ClientNetwork
{
    private static int ids = 0;
    private static Map<Integer, Consumer<BaseType>> callbacks = new HashMap<>();
    private static ClientPacketCrusher crusher = new ClientPacketCrusher();

    private static boolean isBBSModOnServer;

    /* Recently opened films in this world (synced by the server) */
    private static List<String> recentFilms = new ArrayList<>();

    public static void resetHandshake()
    {
        isBBSModOnServer = false;
        recentFilms.clear();
        crusher.reset();
    }

    public static boolean isIsBBSModOnServer()
    {
        return isBBSModOnServer;
    }

    public static List<String> getRecentFilms()
    {
        return Collections.unmodifiableList(recentFilms);
    }

    /* Network */

    public static void setup()
    {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> crusher.reset(handler));

        register(ServerNetwork.CLIENT_CLICKED_MODEL_BLOCK_PACKET, ClientNetwork::handleClientModelBlockPacket);
        register(ServerNetwork.CLIENT_PLAYER_FORM_PACKET, ClientNetwork::handlePlayerFormPacket);
        register(ServerNetwork.CLIENT_PLAY_FILM_PACKET, ClientNetwork::handlePlayFilmPacket);
        register(ServerNetwork.CLIENT_MANAGER_DATA_PACKET, ClientNetwork::handleManagerDataPacket);
        register(ServerNetwork.CLIENT_STOP_FILM_PACKET, ClientNetwork::handleStopFilmPacket);
        register(ServerNetwork.CLIENT_HANDSHAKE, ClientNetwork::handleHandshakePacket);
        register(ServerNetwork.CLIENT_RECORDED_ACTIONS, ClientNetwork::handleRecordedActionsPacket);
        register(ServerNetwork.CLIENT_ANIMATION_STATE_TRIGGER, ClientNetwork::handleFormTriggerPacket);
        register(ServerNetwork.CLIENT_CHEATS_PERMISSION, ClientNetwork::handleCheatsPermissionPacket);
        register(ServerNetwork.CLIENT_SHARED_FORM, ClientNetwork::handleShareFormPacket);
        register(ServerNetwork.CLIENT_ENTITY_FORM, ClientNetwork::handleEntityFormPacket);
        register(ServerNetwork.CLIENT_ACTORS, ClientNetwork::handleActorsPacket);
        register(ServerNetwork.CLIENT_GUN_PROPERTIES, ClientNetwork::handleGunPropertiesPacket);
        register(ServerNetwork.CLIENT_PAUSE_FILM, ClientNetwork::handlePauseFilmPacket);
        register(ServerNetwork.CLIENT_SELECTED_SLOT, ClientNetwork::handleSelectedSlotPacket);
        register(ServerNetwork.CLIENT_ANIMATION_STATE_MODEL_BLOCK_TRIGGER, ClientNetwork::handleAnimationStateModelBlockPacket);
        register(ServerNetwork.CLIENT_REFRESH_MODEL_BLOCKS, ClientNetwork::handleRefreshModelBlocksPacket);
        register(ServerNetwork.CLIENT_REQUEST_FILM_RESYNC, ClientNetwork::handleRequestFilmResync);
        register(ServerNetwork.CLIENT_RECENT_FILMS, ClientNetwork::handleRecentFilmsPacket);
    }

    /* Handlers */

    private static void register(Identifier identifier, BiConsumer<Minecraft, FriendlyByteBuf> handler)
    {
        ClientPlayNetworking.registerGlobalReceiver(BBSPayload.type(identifier), (payload, context) -> payload.handle((buf) -> handler.accept(context.client(), buf)));
    }

    private static void handleClientModelBlockPacket(Minecraft client, FriendlyByteBuf buf)
    {
        BlockPos pos = buf.readBlockPos();

        client.execute(() ->
        {
            BlockEntity entity = client.level.getBlockEntity(pos);

            if (!(entity instanceof ModelBlockEntity))
            {
                return;
            }

            UIBaseMenu menu = UIScreen.getCurrentMenu();
            UIDashboard dashboard = BBSModClient.getDashboard();

            if (menu != dashboard)
            {
                UIScreen.open(dashboard);
            }

            UIModelBlockPanel panel = dashboard.getPanels().getPanel(UIModelBlockPanel.class);

            dashboard.setPanel(panel);
            panel.fill((ModelBlockEntity) entity, true);
        });
    }

    private static void handlePlayerFormPacket(Minecraft client, FriendlyByteBuf buf)
    {
        crusher.receive(client.getConnection(), ServerNetwork.CLIENT_PLAYER_FORM_PACKET, buf, (bytes, packetByteBuf) ->
        {
            int id = packetByteBuf.readInt();
            Form form = FormUtils.fromData(DataStorageUtils.readFromBytes(bytes));

            final Form finalForm = form;

            client.execute(() ->
            {
                Entity entity = client.level.getEntity(id);
                Morph morph = Morph.getMorph(entity);

                if (morph != null)
                {
                    morph.setForm(finalForm);
                }
            });
        });
    }

    private static void handlePlayFilmPacket(Minecraft client, FriendlyByteBuf buf)
    {
        crusher.receive(client.getConnection(), ServerNetwork.CLIENT_PLAY_FILM_PACKET, buf, (bytes, packetByteBuf) ->
        {
            String filmId = packetByteBuf.readUtf();
            boolean withCamera = packetByteBuf.readBoolean();

            try
            {
                Film film = new Film();

                film.setId(filmId);
                film.fromData(DataStorageUtils.readFromBytes(bytes));

                client.execute(() -> Films.playFilm(film, withCamera));
            }
            catch (Exception e)
            {
                e.printStackTrace();
            }
        });
    }

    private static void handleManagerDataPacket(Minecraft client, FriendlyByteBuf buf)
    {
        crusher.receive(client.getConnection(), ServerNetwork.CLIENT_MANAGER_DATA_PACKET, buf, (bytes, packetByteBuf) ->
        {
            int callbackId = packetByteBuf.readInt();
            RepositoryOperation op = RepositoryOperation.values()[packetByteBuf.readInt()];
            BaseType data = DataStorageUtils.readFromBytes(bytes);

            client.execute(() ->
            {
                Consumer<BaseType> callback = callbacks.remove(callbackId);

                if (callback != null)
                {
                    callback.accept(data);
                }
            });
        });
    }

    private static void handleStopFilmPacket(Minecraft client, FriendlyByteBuf buf)
    {
        String filmId = buf.readUtf();

        client.execute(() -> Films.stopFilm(filmId));
    }

    private static void handleRequestFilmResync(Minecraft client, FriendlyByteBuf buf)
    {
        String filmId = buf.readUtf();

        client.execute(() ->
        {
            UIFilmPanel panel = BBSModClient.getDashboard().getPanel(UIFilmPanel.class);
            Film film = panel == null ? null : panel.getData();
            if (film != null && film.getId().equals(filmId))
            {
                sendSyncData(filmId, film);
            }
        });
    }

    private static void handleHandshakePacket(Minecraft client, FriendlyByteBuf buf)
    {
        isBBSModOnServer = true;
    }

    private static void handleRecentFilmsPacket(Minecraft client, FriendlyByteBuf buf)
    {
        int count = buf.readInt();
        List<String> list = new ArrayList<>();

        for (int i = 0; i < count; i++)
        {
            list.add(buf.readUtf());
        }

        client.execute(() ->
        {
            recentFilms.clear();
            recentFilms.addAll(list);

            /* Refresh the film editor's splash screen, if it was constructed already */
            UIDashboard dashboard = BBSModClient.getDashboardIfCreated();

            if (dashboard != null)
            {
                UIFilmPanel panel = dashboard.getPanel(UIFilmPanel.class);

                if (panel != null)
                {
                    panel.splash.refreshRecent();
                }
            }
        });
    }

    private static void handleRecordedActionsPacket(Minecraft client, FriendlyByteBuf buf)
    {
        crusher.receive(client.getConnection(), ServerNetwork.CLIENT_RECORDED_ACTIONS, buf, (bytes, packetByteBuf) ->
        {
            String filmId = packetByteBuf.readUtf();
            int replayId = packetByteBuf.readInt();
            int tick = packetByteBuf.readInt();
            BaseType data = DataStorageUtils.readFromBytes(bytes);

            client.execute(() ->
            {
                BBSModClient.getDashboard().getPanels().getPanel(UIFilmPanel.class).receiveActions(filmId, replayId, tick, data);
            });
        });
    }

    private static void handleFormTriggerPacket(Minecraft client, FriendlyByteBuf buf)
    {
        int id = buf.readInt();
        String triggerId = buf.readUtf();
        int type = buf.readInt();

        client.execute(() ->
        {
            if (client.level == null)
            {
                return;
            }

            Entity entity = client.level.getEntity(id);
            Morph morph = Morph.getMorph(entity);

            if (type == ServerNetwork.STATE_TRIGGER_MORPH && morph != null && morph.getForm() != null)
            {
                morph.getForm().playState(triggerId);
            }

            if (entity instanceof LivingEntity livingEntity && (type == ServerNetwork.STATE_TRIGGER_MAIN_HAND_ITEM || type == ServerNetwork.STATE_TRIGGER_OFF_HAND_ITEM))
            {
                ItemStack stackInHand = livingEntity.getItemInHand(type == ServerNetwork.STATE_TRIGGER_MAIN_HAND_ITEM ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
                ModelProperties properties = BBSModClient.getItemStackProperties(stackInHand);

                if (properties != null && properties.getForm() != null)
                {
                    properties.getForm().playState(triggerId);
                }
            }
        });
    }

    private static void handleCheatsPermissionPacket(Minecraft client, FriendlyByteBuf buf)
    {
        boolean cheats = buf.readBoolean();

        client.execute(() ->
        {
            client.player.setPermissions(cheats ? LevelBasedPermissionSet.OWNER : PermissionSet.NO_PERMISSIONS);
        });
    }

    private static void handleShareFormPacket(Minecraft client, FriendlyByteBuf buf)
    {
        crusher.receive(client.getConnection(), ServerNetwork.CLIENT_SHARED_FORM, buf, (bytes, packetByteBuf) ->
        {
            final Form finalForm = FormUtils.fromData(DataStorageUtils.readFromBytes(bytes));

            if (finalForm == null)
            {
                return;
            }

            client.execute(() ->
            {
                UIBaseMenu menu = UIScreen.getCurrentMenu();
                UIDashboard dashboard = BBSModClient.getDashboard();

                if (menu == null)
                {
                    UIScreen.open(dashboard);
                }

                dashboard.setPanel(dashboard.getPanel(UIMorphingPanel.class));
                BBSModClient.getFormCategories().getRecentForms().getCategories().get(0).addForm(finalForm);
                dashboard.context.notifyInfo(UIKeys.FORMS_SHARED_NOTIFICATION.format(finalForm.getDisplayName()));
            });
        });
    }

    private static void handleEntityFormPacket(Minecraft client, FriendlyByteBuf buf)
    {
        crusher.receive(client.getConnection(), ServerNetwork.CLIENT_ENTITY_FORM, buf, (bytes, packetByteBuf) ->
        {
            final Form finalForm = FormUtils.fromData(DataStorageUtils.readFromBytes(bytes));

            if (finalForm == null)
            {
                return;
            }

            int entityId = buf.readInt();

            client.execute(() ->
            {
                Entity entity = client.level.getEntity(entityId);

                if (entity instanceof IEntityFormProvider provider)
                {
                    provider.setForm(finalForm);
                }
            });
        });
    }

    private static void handleActorsPacket(Minecraft client, FriendlyByteBuf buf)
    {
        Map<String, Integer> actors = new HashMap<>();
        String filmId = buf.readUtf();

        for (int i = 0, c = buf.readInt(); i < c; i++)
        {
            String key = buf.readUtf();
            int entityId = buf.readInt();

            actors.put(key, entityId);
        }

        client.execute(() ->
        {
            UIDashboard dashboard = BBSModClient.getDashboard();
            UIFilmPanel panel = dashboard.getPanel(UIFilmPanel.class);

            panel.updateActors(filmId, actors);
            BBSModClient.getFilms().updateActors(filmId, actors);
        });
    }

    private static void handleGunPropertiesPacket(Minecraft client, FriendlyByteBuf buf)
    {
        GunProperties properties = new GunProperties();
        int entityId = buf.readInt();

        properties.fromNetwork(buf);

        client.execute(() ->
        {
            Entity entity = client.level.getEntity(entityId);

            if (entity instanceof GunProjectileEntity projectile)
            {
                projectile.setProperties(properties);
                projectile.refreshDimensions();
            }
        });
    }

    private static void handlePauseFilmPacket(Minecraft client, FriendlyByteBuf buf)
    {
        String filmId = buf.readUtf();

        client.execute(() ->
        {
            Films.togglePauseFilm(filmId);
        });
    }

    private static void handleSelectedSlotPacket(Minecraft client, FriendlyByteBuf buf)
    {
        int slot = buf.readInt();

        client.execute(() ->
        {
            client.player.getInventory().setSelectedSlot(slot);
        });
    }

    private static void handleAnimationStateModelBlockPacket(Minecraft client, FriendlyByteBuf buf)
    {
        BlockPos pos = buf.readBlockPos();
        String state = buf.readUtf();

        client.execute(() ->
        {
            BlockEntity blockEntity = client.level.getBlockEntity(pos);

            if (blockEntity instanceof ModelBlockEntity block)
            {
                if (block.getProperties().getForm() != null)
                {
                    block.getProperties().getForm().playState(state);
                }
            }
        });
    }

    private static void handleRefreshModelBlocksPacket(Minecraft client, FriendlyByteBuf buf)
    {
        int range = buf.readInt();

        client.execute(() ->
        {
            for (ModelBlockEntity mb : BBSRendering.capturedModelBlocks)
            {
                ModelProperties properties = mb.getProperties();
                int random = (int) (Math.random() * range);

                properties.setForm(FormUtils.copy(properties.getForm()));

                while (random > 0)
                {
                    properties.update(mb.getEntity());

                    random -= 1;
                }
            }
        });
    }

    /* API */
    
    public static void sendModelBlockForm(BlockPos pos, ModelBlockEntity modelBlock)
    {
        crusher.send(Minecraft.getInstance().player, ServerNetwork.SERVER_MODEL_BLOCK_FORM_PACKET, modelBlock.getProperties().toData(), (packetByteBuf) ->
        {
            packetByteBuf.writeBlockPos(pos);
        });
    }

    public static void sendPlayerForm(Form form)
    {
        MapType mapType = FormUtils.toData(form);

        crusher.send(Minecraft.getInstance().player, ServerNetwork.SERVER_PLAYER_FORM_PACKET, mapType == null ? new MapType() : mapType, (packetByteBuf) ->
        {});
    }

    public static void sendModelBlockTransforms(MapType data)
    {
        crusher.send(Minecraft.getInstance().player, ServerNetwork.SERVER_MODEL_BLOCK_TRANSFORMS_PACKET, data, (packetByteBuf) ->
        {});
    }

    public static void sendManagerDataLoad(String id, Consumer<BaseType> consumer)
    {
        MapType mapType = new MapType();

        mapType.putString("id", id);
        ClientNetwork.sendManagerData(RepositoryOperation.LOAD, mapType, consumer);
    }

    public static void sendManagerData(RepositoryOperation op, BaseType data, Consumer<BaseType> consumer)
    {
        int id = ids;

        callbacks.put(id, consumer);
        sendManagerData(id, op, data);

        ids += 1;
    }

    public static void sendManagerData(int callbackId, RepositoryOperation op, BaseType data)
    {
        crusher.send(Minecraft.getInstance().player, ServerNetwork.SERVER_MANAGER_DATA_PACKET, data, (packetByteBuf) ->
        {
            packetByteBuf.writeInt(callbackId);
            packetByteBuf.writeInt(op.ordinal());
        });
    }

    public static void sendActionRecording(String filmId, int replayId, int tick, int countdown, boolean state)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeUtf(filmId);
        buf.writeInt(replayId);
        buf.writeInt(tick);
        buf.writeInt(countdown);
        buf.writeBoolean(state);

        ClientPlayNetworking.send(BBSPayload.take(ServerNetwork.SERVER_ACTION_RECORDING, buf));
    }

    public static void sendToggleFilm(String filmId, boolean withCamera)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeUtf(filmId);
        buf.writeBoolean(withCamera);

        ClientPlayNetworking.send(BBSPayload.take(ServerNetwork.SERVER_TOGGLE_FILM, buf));
    }

    public static void sendActionState(String filmId, ActionState state, int tick)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeUtf(filmId);
        buf.writeByte(state.ordinal());
        buf.writeInt(tick);

        ClientPlayNetworking.send(BBSPayload.take(ServerNetwork.SERVER_ACTION_CONTROL, buf));
    }

    public static void sendSyncData(String filmId, BaseValue data)
    {
        crusher.send(Minecraft.getInstance().player, ServerNetwork.SERVER_FILM_DATA_SYNC, data.toData(), (packetByteBuf) ->
        {
            DataPath path = data.getPath();

            packetByteBuf.writeUtf(filmId);
            packetByteBuf.writeInt(path.strings.size());

            for (String string : path.strings)
            {
                packetByteBuf.writeUtf(string);
            }
        });
    }

    public static void sendTeleport(Player entity, double x, double y, double z)
    {
        sendTeleport(x, y, z, entity.getYHeadRot(), entity.getYHeadRot(), entity.getXRot());
    }

    public static void sendTeleport(double x, double y, double z, float yaw, float bodyYaw, float pitch)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeFloat(yaw);
        buf.writeFloat(bodyYaw);
        buf.writeFloat(pitch);

        ClientPlayNetworking.send(BBSPayload.take(ServerNetwork.SERVER_PLAYER_TP, buf));
    }

    public static void sendFormTrigger(String triggerId, int type)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeUtf(triggerId);
        buf.writeInt(type);

        ClientPlayNetworking.send(BBSPayload.take(ServerNetwork.SERVER_ANIMATION_STATE_TRIGGER, buf));
    }

    public static void sendSharedForm(Form form, UUID uuid)
    {
        MapType mapType = FormUtils.toData(form);

        crusher.send(Minecraft.getInstance().player, ServerNetwork.SERVER_SHARED_FORM, mapType == null ? new MapType() : mapType, (packetByteBuf) ->
        {
            packetByteBuf.writeUUID(uuid);
        });
    }

    public static void sendZoom(boolean zoom)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeBoolean(zoom);

        ClientPlayNetworking.send(BBSPayload.take(ServerNetwork.SERVER_ZOOM, buf));
    }

    public static void sendPauseFilm(String filmId)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeUtf(filmId);

        ClientPlayNetworking.send(BBSPayload.take(ServerNetwork.SERVER_PAUSE_FILM, buf));
    }

    public static void sendApplyFilmPlayerSettingsToPlayer(Film film)
    {
        FriendlyByteBuf buf = FriendlyByteBufs.create();

        buf.writeFloat(film.hp.get());
        buf.writeFloat(film.hunger.get());
        buf.writeInt(film.xpLevel.get());
        buf.writeFloat(film.xpProgress.get());

        byte[] invBytes = DataStorageUtils.writeToBytes(film.inventory.toData());

        buf.writeInt(invBytes.length);
        buf.writeBytes(invBytes);

        ClientPlayNetworking.send(BBSPayload.take(ServerNetwork.SERVER_APPLY_FILM_PLAYER_SETTINGS, buf));
    }
}
