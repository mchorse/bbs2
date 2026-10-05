package mchorse.bbs_mod.network;

import java.util.function.BiConsumer;

import net.minecraftforge.fml.common.network.FMLNetworkEvent;

import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import net.minecraft.util.ResourceLocation;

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
import net.minecraft.tileentity.TileEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

public class ClientNetwork
{
    private static final Map<ResourceLocation, BiConsumer<Minecraft, PacketBuffer>> RECEIVERS = new HashMap<>();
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
        Network.registerListener(new PacketListener());
        RECEIVERS.put(ServerNetwork.CLIENT_CLICKED_MODEL_BLOCK_PACKET, ClientNetwork::handleClientModelBlockPacket);
        RECEIVERS.put(ServerNetwork.CLIENT_PLAYER_FORM_PACKET, ClientNetwork::handlePlayerFormPacket);
        RECEIVERS.put(ServerNetwork.CLIENT_PLAY_FILM_PACKET, ClientNetwork::handlePlayFilmPacket);
        RECEIVERS.put(ServerNetwork.CLIENT_MANAGER_DATA_PACKET, ClientNetwork::handleManagerDataPacket);
        RECEIVERS.put(ServerNetwork.CLIENT_STOP_FILM_PACKET, ClientNetwork::handleStopFilmPacket);
        RECEIVERS.put(ServerNetwork.CLIENT_HANDSHAKE, ClientNetwork::handleHandshakePacket);
        RECEIVERS.put(ServerNetwork.CLIENT_RECORDED_ACTIONS, ClientNetwork::handleRecordedActionsPacket);
        RECEIVERS.put(ServerNetwork.CLIENT_ANIMATION_STATE_TRIGGER, ClientNetwork::handleFormTriggerPacket);
        RECEIVERS.put(ServerNetwork.CLIENT_CHEATS_PERMISSION, ClientNetwork::handleCheatsPermissionPacket);
        RECEIVERS.put(ServerNetwork.CLIENT_SHARED_FORM, ClientNetwork::handleShareFormPacket);
        RECEIVERS.put(ServerNetwork.CLIENT_ENTITY_FORM, ClientNetwork::handleEntityFormPacket);
        RECEIVERS.put(ServerNetwork.CLIENT_ACTORS, ClientNetwork::handleActorsPacket);
        RECEIVERS.put(ServerNetwork.CLIENT_GUN_PROPERTIES, ClientNetwork::handleGunPropertiesPacket);
        RECEIVERS.put(ServerNetwork.CLIENT_PAUSE_FILM, ClientNetwork::handlePauseFilmPacket);
        RECEIVERS.put(ServerNetwork.CLIENT_SELECTED_SLOT, ClientNetwork::handleSelectedSlotPacket);
        RECEIVERS.put(ServerNetwork.CLIENT_ANIMATION_STATE_MODEL_BLOCK_TRIGGER, ClientNetwork::handleAnimationStateModelBlockPacket);
        RECEIVERS.put(ServerNetwork.CLIENT_REFRESH_MODEL_BLOCKS, ClientNetwork::handleRefreshModelBlocksPacket);
        RECEIVERS.put(ServerNetwork.CLIENT_REQUEST_FILM_RESYNC, ClientNetwork::handleRequestFilmResync);
        RECEIVERS.put(ServerNetwork.CLIENT_RECENT_FILMS, ClientNetwork::handleRecentFilmsPacket);
    }

    /* Handlers */

    private static void handleClientModelBlockPacket(Minecraft client, PacketBuffer buf)
    {
        BlockPos pos = buf.readBlockPos();

        client.addScheduledTask(() ->
        {
            TileEntity entity = client.world.getTileEntity(pos);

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

    private static void handlePlayerFormPacket(Minecraft client, PacketBuffer buf)
    {
        crusher.receive(buf, (bytes, packetByteBuf) ->
        {
            int id = packetByteBuf.readInt();
            Form form = FormUtils.fromData(DataStorageUtils.readFromBytes(bytes));

            final Form finalForm = form;

            client.addScheduledTask(() ->
            {
                Entity entity = client.world.getEntityByID(id);
                Morph morph = Morph.getMorph(entity);

                if (morph != null)
                {
                    morph.setForm(finalForm);
                }
            });
        });
    }

    private static void handlePlayFilmPacket(Minecraft client, PacketBuffer buf)
    {
        crusher.receive(buf, (bytes, packetByteBuf) ->
        {
            String filmId = packetByteBuf.readString(32767);
            boolean withCamera = packetByteBuf.readBoolean();

            try
            {
                Film film = new Film();

                film.setId(filmId);
                film.fromData(DataStorageUtils.readFromBytes(bytes));

                client.addScheduledTask(() -> Films.playFilm(film, withCamera));
            }
            catch (Exception e)
            {
                e.printStackTrace();
            }
        });
    }

    private static void handleManagerDataPacket(Minecraft client, PacketBuffer buf)
    {
        crusher.receive(buf, (bytes, packetByteBuf) ->
        {
            int callbackId = packetByteBuf.readInt();
            RepositoryOperation op = RepositoryOperation.values()[packetByteBuf.readInt()];
            BaseType data = DataStorageUtils.readFromBytes(bytes);

            client.addScheduledTask(() ->
            {
                Consumer<BaseType> callback = callbacks.remove(callbackId);

                if (callback != null)
                {
                    callback.accept(data);
                }
            });
        });
    }

    private static void handleStopFilmPacket(Minecraft client, PacketBuffer buf)
    {
        String filmId = buf.readString(32767);

        client.addScheduledTask(() -> Films.stopFilm(filmId));
    }

    private static void handleRequestFilmResync(Minecraft client, PacketBuffer buf)
    {
        String filmId = buf.readString(32767);

        client.addScheduledTask(() ->
        {
            UIFilmPanel panel = BBSModClient.getDashboard().getPanel(UIFilmPanel.class);
            Film film = panel == null ? null : panel.getData();
            if (film != null && film.getId().equals(filmId))
            {
                sendSyncData(filmId, film);
            }
        });
    }

    private static void handleHandshakePacket(Minecraft client, PacketBuffer buf)
    {
        isBBSModOnServer = true;
    }

    private static void handleRecentFilmsPacket(Minecraft client, PacketBuffer buf)
    {
        int count = buf.readInt();
        List<String> list = new ArrayList<>();

        for (int i = 0; i < count; i++)
        {
            list.add(buf.readString(32767));
        }

        client.addScheduledTask(() ->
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

    private static void handleRecordedActionsPacket(Minecraft client, PacketBuffer buf)
    {
        crusher.receive(buf, (bytes, packetByteBuf) ->
        {
            String filmId = packetByteBuf.readString(32767);
            int replayId = packetByteBuf.readInt();
            int tick = packetByteBuf.readInt();
            BaseType data = DataStorageUtils.readFromBytes(bytes);

            client.addScheduledTask(() ->
            {
                BBSModClient.getDashboard().getPanels().getPanel(UIFilmPanel.class).receiveActions(filmId, replayId, tick, data);
            });
        });
    }

    private static void handleFormTriggerPacket(Minecraft client, PacketBuffer buf)
    {
        int id = buf.readInt();
        String triggerId = buf.readString(32767);
        int type = buf.readInt();

        client.addScheduledTask(() ->
        {
            if (client.world == null)
            {
                return;
            }

            Entity entity = client.world.getEntityByID(id);
            Morph morph = Morph.getMorph(entity);

            if (type == ServerNetwork.STATE_TRIGGER_MORPH && morph != null && morph.getForm() != null)
            {
                morph.getForm().playState(triggerId);
            }

            if (entity instanceof EntityLivingBase livingEntity && (type == ServerNetwork.STATE_TRIGGER_MAIN_HAND_ITEM || type == ServerNetwork.STATE_TRIGGER_OFF_HAND_ITEM))
            {
                ItemStack stackInHand = livingEntity.getHeldItem(type == ServerNetwork.STATE_TRIGGER_MAIN_HAND_ITEM ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND);
                ModelProperties properties = BBSModClient.getItemStackProperties(stackInHand);

                if (properties != null && properties.getForm() != null)
                {
                    properties.getForm().playState(triggerId);
                }
            }
        });
    }

    private static void handleCheatsPermissionPacket(Minecraft client, PacketBuffer buf)
    {
        boolean cheats = buf.readBoolean();

        client.addScheduledTask(() ->
        {
            client.player.setPermissionLevel(cheats ? 4 : 0);
        });
    }

    private static void handleShareFormPacket(Minecraft client, PacketBuffer buf)
    {
        crusher.receive(buf, (bytes, packetByteBuf) ->
        {
            final Form finalForm = FormUtils.fromData(DataStorageUtils.readFromBytes(bytes));

            if (finalForm == null)
            {
                return;
            }

            client.addScheduledTask(() ->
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

    private static void handleEntityFormPacket(Minecraft client, PacketBuffer buf)
    {
        crusher.receive(buf, (bytes, packetByteBuf) ->
        {
            final Form finalForm = FormUtils.fromData(DataStorageUtils.readFromBytes(bytes));

            if (finalForm == null)
            {
                return;
            }

            int entityId = buf.readInt();

            client.addScheduledTask(() ->
            {
                Entity entity = client.world.getEntityByID(entityId);

                if (entity instanceof IEntityFormProvider provider)
                {
                    provider.setForm(finalForm);
                }
            });
        });
    }

    private static void handleActorsPacket(Minecraft client, PacketBuffer buf)
    {
        Map<String, Integer> actors = new HashMap<>();
        String filmId = buf.readString(32767);

        for (int i = 0, c = buf.readInt(); i < c; i++)
        {
            String key = buf.readString(32767);
            int entityId = buf.readInt();

            actors.put(key, entityId);
        }

        client.addScheduledTask(() ->
        {
            UIDashboard dashboard = BBSModClient.getDashboard();
            UIFilmPanel panel = dashboard.getPanel(UIFilmPanel.class);

            panel.updateActors(filmId, actors);
            BBSModClient.getFilms().updateActors(filmId, actors);
        });
    }

    private static void handleGunPropertiesPacket(Minecraft client, PacketBuffer buf)
    {
        GunProperties properties = new GunProperties();
        int entityId = buf.readInt();

        properties.fromNetwork(buf);

        client.addScheduledTask(() ->
        {
            Entity entity = client.world.getEntityByID(entityId);

            if (entity instanceof GunProjectileEntity projectile)
            {
                projectile.setProperties(properties);
                projectile.calculateDimensions();
            }
        });
    }

    private static void handlePauseFilmPacket(Minecraft client, PacketBuffer buf)
    {
        String filmId = buf.readString(32767);

        client.addScheduledTask(() ->
        {
            Films.togglePauseFilm(filmId);
        });
    }

    private static void handleSelectedSlotPacket(Minecraft client, PacketBuffer buf)
    {
        int slot = buf.readInt();

        client.addScheduledTask(() ->
        {
            client.player.inventory.currentItem = slot;
        });
    }

    private static void handleAnimationStateModelBlockPacket(Minecraft client, PacketBuffer buf)
    {
        BlockPos pos = buf.readBlockPos();
        String state = buf.readString(32767);

        client.addScheduledTask(() ->
        {
            TileEntity blockEntity = client.world.getTileEntity(pos);

            if (blockEntity instanceof ModelBlockEntity block)
            {
                if (block.getProperties().getForm() != null)
                {
                    block.getProperties().getForm().playState(state);
                }
            }
        });
    }

    private static void handleRefreshModelBlocksPacket(Minecraft client, PacketBuffer buf)
    {
        int range = buf.readInt();

        client.addScheduledTask(() ->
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
        crusher.send(Minecraft.getMinecraft().player, ServerNetwork.SERVER_MODEL_BLOCK_FORM_PACKET, modelBlock.getProperties().toData(), (packetByteBuf) ->
        {
            packetByteBuf.writeBlockPos(pos);
        });
    }

    public static void sendPlayerForm(Form form)
    {
        MapType mapType = FormUtils.toData(form);

        crusher.send(Minecraft.getMinecraft().player, ServerNetwork.SERVER_PLAYER_FORM_PACKET, mapType == null ? new MapType() : mapType, (packetByteBuf) ->
        {});
    }

    public static void sendModelBlockTransforms(MapType data)
    {
        crusher.send(Minecraft.getMinecraft().player, ServerNetwork.SERVER_MODEL_BLOCK_TRANSFORMS_PACKET, data, (packetByteBuf) ->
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
        crusher.send(Minecraft.getMinecraft().player, ServerNetwork.SERVER_MANAGER_DATA_PACKET, data, (packetByteBuf) ->
        {
            packetByteBuf.writeInt(callbackId);
            packetByteBuf.writeInt(op.ordinal());
        });
    }

    public static void sendActionRecording(String filmId, int replayId, int tick, int countdown, boolean state)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeString(filmId);
        buf.writeInt(replayId);
        buf.writeInt(tick);
        buf.writeInt(countdown);
        buf.writeBoolean(state);

        Network.sendToServer(ServerNetwork.SERVER_ACTION_RECORDING, buf);
    }

    public static void sendToggleFilm(String filmId, boolean withCamera)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeString(filmId);
        buf.writeBoolean(withCamera);

        Network.sendToServer(ServerNetwork.SERVER_TOGGLE_FILM, buf);
    }

    public static void sendActionState(String filmId, ActionState state, int tick)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeString(filmId);
        buf.writeByte(state.ordinal());
        buf.writeInt(tick);

        Network.sendToServer(ServerNetwork.SERVER_ACTION_CONTROL, buf);
    }

    public static void sendSyncData(String filmId, BaseValue data)
    {
        crusher.send(Minecraft.getMinecraft().player, ServerNetwork.SERVER_FILM_DATA_SYNC, data.toData(), (packetByteBuf) ->
        {
            DataPath path = data.getPath();

            packetByteBuf.writeString(filmId);
            packetByteBuf.writeInt(path.strings.size());

            for (String string : path.strings)
            {
                packetByteBuf.writeString(string);
            }
        });
    }

    public static void sendTeleport(EntityPlayer entity, double x, double y, double z)
    {
        sendTeleport(x, y, z, entity.getRotationYawHead(), entity.getRotationYawHead(), entity.rotationPitch);
    }

    public static void sendTeleport(double x, double y, double z, float yaw, float bodyYaw, float pitch)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeFloat(yaw);
        buf.writeFloat(bodyYaw);
        buf.writeFloat(pitch);

        Network.sendToServer(ServerNetwork.SERVER_PLAYER_TP, buf);
    }

    public static void sendFormTrigger(String triggerId, int type)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeString(triggerId);
        buf.writeInt(type);

        Network.sendToServer(ServerNetwork.SERVER_ANIMATION_STATE_TRIGGER, buf);
    }

    public static void sendSharedForm(Form form, UUID uuid)
    {
        MapType mapType = FormUtils.toData(form);

        crusher.send(Minecraft.getMinecraft().player, ServerNetwork.SERVER_SHARED_FORM, mapType == null ? new MapType() : mapType, (packetByteBuf) ->
        {
            packetByteBuf.writeUniqueId(uuid);
        });
    }

    public static void sendZoom(boolean zoom)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeBoolean(zoom);

        Network.sendToServer(ServerNetwork.SERVER_ZOOM, buf);
    }

    public static void sendPauseFilm(String filmId)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeString(filmId);

        Network.sendToServer(ServerNetwork.SERVER_PAUSE_FILM, buf);
    }

    public static void sendApplyFilmPlayerSettingsToPlayer(Film film)
    {
        PacketBuffer buf = Network.createBuffer();

        buf.writeFloat(film.hp.get());
        buf.writeFloat(film.hunger.get());
        buf.writeInt(film.xpLevel.get());
        buf.writeFloat(film.xpProgress.get());

        byte[] invBytes = DataStorageUtils.writeToBytes(film.inventory.toData());

        buf.writeInt(invBytes.length);
        buf.writeBytes(invBytes);

        Network.sendToServer(ServerNetwork.SERVER_APPLY_FILM_PLAYER_SETTINGS, buf);
    }
    public static class PacketListener
    {
        @SubscribeEvent
        public void onPacket(FMLNetworkEvent.ClientCustomPacketEvent event)
        {
            Minecraft client = Minecraft.getMinecraft();
            PacketBuffer buffer = new PacketBuffer(event.getPacket().payload().copy());

            client.addScheduledTask(() ->
            {
                try
                {
                    ResourceLocation id = new ResourceLocation(buffer.readString(256));
                    BiConsumer<Minecraft, PacketBuffer> receiver = RECEIVERS.get(id);

                    if (receiver != null)
                    {
                        receiver.accept(client, buffer);
                    }
                }
                catch (RuntimeException e)
                {
                    e.printStackTrace();
                }
                finally
                {
                    buffer.release();
                }
            });
        }
    }
}
