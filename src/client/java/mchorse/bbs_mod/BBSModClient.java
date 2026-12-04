package mchorse.bbs_mod;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import mchorse.bbs_mod.actions.ActionState;
import mchorse.bbs_mod.data.MinecraftData;
import mchorse.bbs_mod.actions.types.chat.ChatActionClip;
import mchorse.bbs_mod.audio.SoundManager;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.camera.clips.ClipFactoryData;
import mchorse.bbs_mod.camera.clips.misc.AudioClientClip;
import mchorse.bbs_mod.camera.clips.misc.CurveClientClip;
import mchorse.bbs_mod.camera.clips.misc.TrackerClientClip;
import mchorse.bbs_mod.camera.clips.misc.VideoClientClip;
import mchorse.bbs_mod.camera.controller.CameraController;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.CoreShaderOpacity;
import mchorse.bbs_mod.client.BBSWorldEnvironment;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.client.renderer.ModelBlockEntityRenderer;
import mchorse.bbs_mod.client.renderer.entity.ActorEntityRenderer;
import mchorse.bbs_mod.client.renderer.entity.GunProjectileEntityRenderer;
import mchorse.bbs_mod.client.renderer.item.GunItemRenderer;
import mchorse.bbs_mod.client.renderer.item.ModelBlockItemRenderer;
import mchorse.bbs_mod.cubic.model.ModelManager;
import mchorse.bbs_mod.events.BBSAddonMod;
import mchorse.bbs_mod.events.register.RegisterClientSettingsEvent;
import mchorse.bbs_mod.events.register.RegisterL10nEvent;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.Films;
import mchorse.bbs_mod.film.Recorder;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.fonts.FontManager;
import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.FormThumbnails;
import mchorse.bbs_mod.forms.categories.UserFormCategory;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.structure.StructureManager;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.FramebufferManager;
import mchorse.bbs_mod.graphics.texture.TextureManager;
import mchorse.bbs_mod.items.GunProperties;
import mchorse.bbs_mod.items.GunZoom;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.particles.ParticleManager;
import mchorse.bbs_mod.resources.AssetProvider;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.resources.packs.URLError;
import mchorse.bbs_mod.resources.packs.URLRepository;
import mchorse.bbs_mod.resources.packs.URLSourcePack;
import mchorse.bbs_mod.resources.packs.URLTextureErrorCallback;
import mchorse.bbs_mod.selectors.EntitySelectors;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDataDashboardPanel;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.controller.MotionPath;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockEditorMenu;
import mchorse.bbs_mod.ui.morphing.UIMorphingPanel;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;
import mchorse.bbs_mod.ui.utils.keys.KeybindSettings;
import mchorse.bbs_mod.utils.FFMpegInstaller;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.ScreenshotRecorder;
import mchorse.bbs_mod.utils.VideoRecorder;
import mchorse.bbs_mod.utils.WorldExportWindowSession;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.MinecraftSourcePack;
import mchorse.bbs_mod.video.VideoManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import mchorse.bbs_mod.client.renderer.item.BBSItemModel;
import mchorse.bbs_mod.client.renderer.item.FormItemRenderer;
import net.minecraft.client.renderer.item.ItemModels;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import mchorse.bbs_mod.graphics.gui.BBSGuiRenderer;
import mchorse.bbs_mod.graphics.gui.BBSGuiTextureRenderer;
import mchorse.bbs_mod.graphics.shader.BBSGeometry;
import mchorse.bbs_mod.graphics.BBSNativeDraw;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import mchorse.bbs_mod.client.BBSWorldRendering;
import net.fabricmc.fabric.impl.client.rendering.BlockEntityRendererRegistryImpl;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import mchorse.bbs_mod.graphics.window.BBSInput;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.util.Collections;
import java.util.List;

public class BBSModClient implements ClientModInitializer
{
    private static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "main"));
    private static final WorldExportWindowSession worldExportWindowSession = new WorldExportWindowSession();

    private static TextureManager textures;
    private static FramebufferManager framebuffers;
    private static SoundManager sounds;
    private static VideoManager videos;
    private static FontManager fonts;
    private static L10n l10n;

    private static ModelManager models;
    private static StructureManager structures;
    private static FormCategories formCategories;
    private static ScreenshotRecorder screenshotRecorder;
    private static VideoRecorder videoRecorder;
    private static EntitySelectors selectors;

    private static ParticleManager particles;

    private static KeyMapping keyDashboard;
    private static KeyMapping keyItemEditor;
    private static KeyMapping keyPlayFilm;
    private static KeyMapping keyPauseFilm;
    private static KeyMapping keyRecordReplay;
    private static KeyMapping keyRecordVideo;
    private static KeyMapping keyPlayFilmAndRecord;
    private static KeyMapping keyOpenReplays;
    private static KeyMapping keyOpenMorphing;
    private static KeyMapping keyDemorph;
    private static KeyMapping keyTeleport;
    private static KeyMapping keyZoom;

    private static UIDashboard dashboard;

    private static CameraController cameraController = new CameraController();
    private static ModelBlockItemRenderer modelBlockItemRenderer = new ModelBlockItemRenderer();
    private static GunItemRenderer gunItemRenderer = new GunItemRenderer();
    private static Films films;
    private static GunZoom gunZoom;
    private static String playFilmAndRecordFilmId;

    private static PendingVideoExportState pendingVideoExportState = PendingVideoExportState.NONE;
    private static long pendingVideoExportStartAtMs;
    private static int pendingVideoExportWidth;
    private static int pendingVideoExportHeight;

    private static float originalFramebufferScale;

    public static TextureManager getTextures()
    {
        return textures;
    }

    public static FramebufferManager getFramebuffers()
    {
        return framebuffers;
    }

    public static SoundManager getSounds()
    {
        return sounds;
    }

    public static L10n getL10n()
    {
        return l10n;
    }

    public static ModelManager getModels()
    {
        return models;
    }

    public static StructureManager getStructures()
    {
        return structures;
    }

    public static FormCategories getFormCategories()
    {
        return formCategories;
    }

    public static ScreenshotRecorder getScreenshotRecorder()
    {
        return screenshotRecorder;
    }

    public static VideoRecorder getVideoRecorder()
    {
        return videoRecorder;
    }

    public static VideoManager getVideos()
    {
        return videos;
    }

    public static FontManager getFonts()
    {
        return fonts;
    }

    public static EntitySelectors getSelectors()
    {
        return selectors;
    }

    public static ParticleManager getParticles()
    {
        return particles;
    }

    public static CameraController getCameraController()
    {
        return cameraController;
    }

    public static Films getFilms()
    {
        return films;
    }

    public static GunZoom getGunZoom()
    {
        return gunZoom;
    }

    public static KeyMapping getKeyZoom()
    {
        return keyZoom;
    }

    public static KeyMapping getKeyRecordVideo()
    {
        return keyRecordVideo;
    }

    public static boolean isVideoExportDelayPending()
    {
        return pendingVideoExportState != PendingVideoExportState.NONE;
    }

    public static long getVideoExportDelayRemainingMs()
    {
        if (!isVideoExportDelayPending())
        {
            return 0L;
        }

        return Math.max(0L, pendingVideoExportStartAtMs - System.currentTimeMillis());
    }

    /** Returns the dashboard without creating it. Used to avoid creating UI when handling keys (e.g. F6) before user has opened BBS. */
    public static UIDashboard getDashboardIfCreated()
    {
        return dashboard;
    }

    public static UIDashboard getDashboard()
    {
        if (dashboard == null)
        {
            dashboard = new UIDashboard();
        }

        return dashboard;
    }

    public static int getGUIScale()
    {
        int scale = BBSSettings.userIntefaceScale.get();

        if (scale == 0)
        {
            return Minecraft.getInstance().options.guiScale().get();
        }

        return scale;
    }

    public static FormItemRenderer getFormItemRenderer(ItemStack stack)
    {
        return stack.is(BBSMod.MODEL_BLOCK_ITEM) ? modelBlockItemRenderer : stack.is(BBSMod.GUN_ITEM) ? gunItemRenderer : null;
    }

    public static float getOriginalFramebufferScale()
    {
        return Math.max(originalFramebufferScale, 1);
    }

    public static ModelProperties getItemStackProperties(ItemStack stack)
    {
        ModelBlockItemRenderer.Item item = modelBlockItemRenderer.get(stack);

        if (item != null)
        {
            return item.entity.getProperties();
        }

        GunItemRenderer.Item gunItem = gunItemRenderer.get(stack);

        if (gunItem != null)
        {
            return gunItem.properties;
        }

        return null;
    }

    public static void onEndKey(long window, int key, int scancode, int action, int modifiers, CallbackInfo info)
    {
        if (action != BBSInput.PRESS || key == BBSInput.KEY_UNKNOWN)
        {
            return;
        }

        LocalPlayer player = Minecraft.getInstance().player;

        if (player == null || Minecraft.getInstance().gui.screen() != null)
        {
            return;
        }

        Morph morph = Morph.getMorph(player);

        /* Animation state trigger */
        if (morph != null && morph.getForm() != null && morph.getForm().findState(key, (form, state) ->
        {
            ClientNetwork.sendFormTrigger(state.id.get(), ServerNetwork.STATE_TRIGGER_MORPH);
            form.playState(state);
        }))
            return;

        /* Animation state trigger for items*/
        ModelProperties main = getItemStackProperties(player.getItemInHand(InteractionHand.MAIN_HAND));
        ModelProperties offhand = getItemStackProperties(player.getItemInHand(InteractionHand.OFF_HAND));

        if (main != null && main.getForm() != null && main.getForm().findState(key, (form, state) ->
        {
            ClientNetwork.sendFormTrigger(state.id.get(), ServerNetwork.STATE_TRIGGER_MAIN_HAND_ITEM);
            form.playState(state);
        }))
            return;

        if (offhand != null && offhand.getForm() != null && offhand.getForm().findState(key, (form, state) ->
        {
            ClientNetwork.sendFormTrigger(state.id.get(), ServerNetwork.STATE_TRIGGER_OFF_HAND_ITEM);
            form.playState(state);
        }))
            return;

        /* Change form based on the hotkey */
        for (Form form : BBSModClient.getFormCategories().getRecentForms().getCategories().get(0).getForms())
        {
            if (form.hotkey.get() == key)
            {
                ClientNetwork.sendPlayerForm(form);

                return;
            }
        }

        for (UserFormCategory category : BBSModClient.getFormCategories().getUserForms().categories)
        {
            for (Form form : category.getForms())
            {
                if (form.hotkey.get() == key)
                {
                    ClientNetwork.sendPlayerForm(form);

                    return;
                }
            }
        }
    }

    public static String getLanguageKey()
    {
        return getLanguageKey(BBSSettings.language.get());
    }

    public static String getLanguageKey(String key)
    {
        if (key.isEmpty())
        {
            key = Minecraft.getInstance().options.languageCode;
        }

        return key;
    }

    public static void reloadLanguage(String language)
    {
        l10n.reload(language, BBSMod.getProvider());
    }

    public static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker delta)
    {
        BBSRendering.renderHud(graphics, delta.getGameTimeDeltaPartialTick(false));

        if (gunZoom != null)
        {
            gunZoom.update(keyZoom.isDown(), Minecraft.getInstance().getDeltaTracker().getRealtimeDeltaTicks());

            if (gunZoom.canBeRemoved())
            {
                ClientNetwork.sendZoom(false);
                gunZoom = null;
            }
        }
    }

    @Override
    public void onInitializeClient()
    {
        BBSShaders.initialize();
        PictureInPictureRendererRegistry.register(context -> new BBSGuiRenderer());
        PictureInPictureRendererRegistry.register(context -> new BBSGuiTextureRenderer());

        MinecraftData.setClientRegistries(() ->
        {
            Minecraft client = Minecraft.getInstance();

            return client.getConnection() == null ? null : client.getConnection().registryAccess();
        });

        AssetProvider provider = BBSMod.getProvider();

        FabricLoader.getInstance()
            .getEntrypointContainers("bbs-client-addon", BBSAddonMod.class)
            .forEach((container) -> BBSMod.events.register(container.getEntrypoint()));

        textures = new TextureManager(provider);
        framebuffers = new FramebufferManager();
        sounds = new SoundManager(provider);
        videos = new VideoManager();
        fonts = new FontManager();
        l10n = new L10n();
        l10n.register((lang) -> Collections.singletonList(Link.assets("strings/" + lang + ".json")));
        l10n.reload();

        BBSMod.events.post(new RegisterL10nEvent(l10n));

        File parentFile = BBSMod.getSettingsFolder().getParentFile();

        particles = new ParticleManager(() -> new File(BBSMod.getAssetsFolder(), "particles"));

        models = new ModelManager(provider);
        structures = new StructureManager();
        formCategories = new FormCategories();
        screenshotRecorder = new ScreenshotRecorder(new File(parentFile, "screenshots"));
        videoRecorder = new VideoRecorder();
        selectors = new EntitySelectors();
        selectors.read();
        films = new Films();

        /* Chat action clips post straight into the local chat with no message
         * indicator, so the line shows up clean (without the system-message
         * "white line"). Bridged here so the common clip class stays free of
         * client-only chat classes. */
        ChatActionClip.postMessageClient = (text) ->
        {
            Minecraft mc = Minecraft.getInstance();

            if (mc.gui != null)
            {
                mc.gui.hud.getChat().addClientSystemMessage(text);
            }
        };

        BBSResources.init();

        URLRepository repository = new URLRepository(new File(parentFile, "url_cache"));

        provider.register(new URLSourcePack("http", repository));
        provider.register(new URLSourcePack("https", repository));

        KeybindSettings.registerClasses();

        BBSMod.setupConfig(Icons.KEY_CAP, "keybinds", new File(BBSMod.getSettingsFolder(), "keybinds.json"), KeybindSettings::register);

        BBSMod.events.post(new RegisterClientSettingsEvent());

        BBSSettings.language.postCallback((v, f) -> reloadLanguage(getLanguageKey()));
        BBSSettings.fixCoreShaderOpacity.postCallback((v, f) -> CoreShaderOpacity.requestReload());
        BBSSettings.helpButton.postCallback((v, f) ->
        {
            if (dashboard != null)
            {
                dashboard.setHelpButtonEnabled(BBSSettings.helpButton.get());
            }
        });
        BBSSettings.editorTabBar.postCallback((v, f) ->
        {
            if (dashboard != null && dashboard.getPanels().panel instanceof UIDataDashboardPanel<?> panel)
            {
                panel.resize();
            }
        });

        BBSSettings.keystrokeMode.modes(
            UIKeys.ENGINE_KEYSTROKES_POSITION_AUTO,
            UIKeys.ENGINE_KEYSTROKES_POSITION_BOTTOM_LEFT,
            UIKeys.ENGINE_KEYSTROKES_POSITION_BOTTOM_RIGHT,
            UIKeys.ENGINE_KEYSTROKES_POSITION_TOP_RIGHT,
            UIKeys.ENGINE_KEYSTROKES_POSITION_TOP_LEFT
        );

        BBSSettings.rotate3dSphereMode.modes(
            UIKeys.ENGINE_ROTATE_3D_SPHERE_MODE_TRACKBALL,
            UIKeys.ENGINE_ROTATE_3D_SPHERE_MODE_ARCBALL
        );

        UIKeys.C_KEYBIND_CATGORIES.load(KeyCombo.getCategoryKeys());
        UIKeys.C_KEYBIND_CATGORIES_TOOLTIP.load(KeyCombo.getCategoryKeys());

        /* Replace audio clip with client version that plays audio */
        BBSMod.getFactoryCameraClips()
            .register(Link.bbs("audio"), AudioClientClip.class, new ClipFactoryData(Icons.SOUND, 0xffc825))
            .register(Link.bbs("tracker"), TrackerClientClip.class, new ClipFactoryData(Icons.USER, 0x4cedfc))
            .register(Link.bbs("curve"), CurveClientClip.class, new ClipFactoryData(Icons.ARC, 0xff1493))
            .register(Link.bbs("video"), VideoClientClip.class, new ClipFactoryData(Icons.VIDEO_CAMERA, 0xff1493));

        /* Keybinds */
        keyDashboard = this.createKey("dashboard", BBSInput.KEY_0);
        keyItemEditor = this.createKey("item_editor", BBSInput.KEY_HOME);
        keyPlayFilm = this.createKey("play_film", BBSInput.KEY_RIGHT_CONTROL);
        keyPauseFilm = this.createKey("pause_film", BBSInput.KEY_BACKSLASH);
        keyRecordReplay = this.createKey("record_replay", BBSInput.KEY_RIGHT_ALT);
        keyRecordVideo = this.createKey("record_video", BBSInput.KEY_F4);
        keyPlayFilmAndRecord = this.createKey("play_film_and_record", BBSInput.KEY_F6);
        keyOpenReplays = this.createKey("open_replays", BBSInput.KEY_RIGHT_SHIFT);
        keyOpenMorphing = this.createKey("open_morphing", BBSInput.KEY_B);
        keyDemorph = this.createKey("demorph", BBSInput.KEY_PERIOD);
        keyTeleport = this.createKey("teleport", BBSInput.KEY_Y);
        keyZoom = this.createKeyMouse("zoom", 2);

        LevelExtractionEvents.END_EXTRACTION.register(BBSWorldRendering::extract);

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() ->
        {
            if (dashboard != null)
            {
                dashboard.delete();
            }

            dashboard = null;
            films = new Films();
            this.stopVideoRecording();
            playFilmAndRecordFilmId = null;

            ClientNetwork.resetHandshake();
            films.reset();
            cameraController.reset();
            structures.delete();
            modelBlockItemRenderer.clear();
            gunItemRenderer.clear();
            BBSWorldEnvironment.reset();
            videos.delete();
            FormThumbnails.clear();
            MotionPath.reset();
        }));

        ClientTickEvents.START_CLIENT_TICK.register((client) ->
        {
            CoreShaderOpacity.reloadIfRequested(client);
            videos.update();
            fonts.update();
            BBSRendering.startTick();
        });

        ClientTickEvents.END_LEVEL_TICK.register((client) ->
        {
            Minecraft mc = Minecraft.getInstance();

            if (!mc.isPaused())
            {
                films.updateEndWorld();
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register((client) ->
        {
            Minecraft mc = Minecraft.getInstance();

            /* runs regardless of world/pause state, since the watch dog itself runs for the
             * whole game session (not just while a world is loaded), and its event queue
             * needs to keep draining even while a dashboard panel has the game paused */
            BBSResources.tick();

            /* also not pause-gated: the ffmpeg download keeps going while a dashboard
             * panel has the game paused, and its progress notification must keep up */
            FFMpegInstaller.update();

            if (mc.gui.screen() instanceof UIScreen screen)
            {
                screen.update();
            }

            cameraController.update();

            if (!mc.isPaused())
            {
                films.update();
                modelBlockItemRenderer.update();
                gunItemRenderer.update();
                textures.update();
            }

            if (playFilmAndRecordFilmId != null && this.hasPendingPlayFilmAndRecord() && !films.has(playFilmAndRecordFilmId))
            {
                this.stopVideoRecording();
                this.clearPlayFilmAndRecordSessionState();
            }

            this.updatePendingVideoRecording();

            if (playFilmAndRecordFilmId != null && !videoRecorder.isRecording() && !this.hasPendingPlayFilmAndRecord())
            {
                this.restoreWorldExportWindowSize();
                this.clearPlayFilmAndRecordSessionState();
            }

            while (keyDashboard.consumeClick()) UIScreen.open(getDashboard());
            while (keyItemEditor.consumeClick()) this.keyOpenModelBlockEditor(mc);
            while (keyPlayFilm.consumeClick()) this.keyPlayFilm();
            while (keyPauseFilm.consumeClick()) this.keyPauseFilm();
            while (keyRecordReplay.consumeClick()) this.keyRecordReplay();
            while (keyRecordVideo.consumeClick()) this.keyRecordVideo(mc);
            while (keyPlayFilmAndRecord.consumeClick()) this.keyPlayFilmAndRecord();
            while (keyOpenReplays.consumeClick()) this.keyOpenReplays();
            while (keyOpenMorphing.consumeClick())
            {
                UIDashboard dashboard = getDashboard();

                UIScreen.open(dashboard);
                dashboard.setPanel(dashboard.getPanel(UIMorphingPanel.class));
            }
            while (keyDemorph.consumeClick()) ClientNetwork.sendPlayerForm(null);
            while (keyTeleport.consumeClick()) this.keyTeleport();

            if (mc.player != null)
            {
                boolean zoom = keyZoom.isDown();
                ItemStack stack = mc.player.getMainHandItem();

                if (gunZoom == null && zoom && stack.getItem() == BBSMod.GUN_ITEM)
                {
                    GunProperties properties = GunProperties.get(stack);

                    ClientNetwork.sendZoom(true);
                    gunZoom = new GunZoom(properties.fovTarget, properties.fovInterp, properties.fovDuration);
                }
            }
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register((e) ->
        {
            BBSResources.stopWatchdog();
            BBSGeometry.closeAll();
            BBSNativeDraw.closeRenderer();
        });
        ClientLifecycleEvents.CLIENT_STARTED.register((e) ->
        {
            provider.register(new MinecraftSourcePack());

            Window window = Minecraft.getInstance().getWindow();

            originalFramebufferScale = window.getWidth() / window.getScreenWidth();
        });

        URLTextureErrorCallback.EVENT.register((url, error) ->
        {
            UIBaseMenu menu = UIScreen.getCurrentMenu();

            if (menu != null)
            {
                url = url.substring(0, MathUtils.clamp(url.length(), 0, 40));

                if (error == URLError.FFMPEG)
                {
                    menu.context.notifyError(UIKeys.TEXTURE_URL_ERROR_FFMPEG.format(url));
                }
                else if (error == URLError.HTTP_ERROR)
                {
                    menu.context.notifyError(UIKeys.TEXTURE_URL_ERROR_HTTP.format(url));
                }
            }
        });

        BBSRendering.setup();

        /* Network */
        ClientNetwork.setup();

        /* Entity renderers */
        EntityRendererRegistry.register(BBSMod.ACTOR_ENTITY, ActorEntityRenderer::new);
        EntityRendererRegistry.register(BBSMod.GUN_PROJECTILE_ENTITY, GunProjectileEntityRenderer::new);

        BlockEntityRendererRegistryImpl.register(BBSMod.MODEL_BLOCK_ENTITY, ModelBlockEntityRenderer::new);

        ItemModels.ID_MAPPER.put(Identifier.fromNamespaceAndPath("bbs", "form"), BBSItemModel.Unbaked.CODEC);

        /* Create folders */
        BBSMod.getAudioFolder().mkdirs();
        BBSMod.getAssetsPath("textures").mkdirs();

        for (String path : List.of("alex", "alex_simple", "steve", "steve_simple"))
        {
            BBSMod.getAssetsPath("models/emoticons/" + path + "/").mkdirs();
        }

        for (String path : List.of("alex", "alex_bends", "eyes", "eyes_1px", "steve", "steve_bends"))
        {
            BBSMod.getAssetsPath("models/player/" + path + "/").mkdirs();
        }
    }

    private void keyRecordVideo(Minecraft mc)
    {
        if (this.hasPendingVideoRecording())
        {
            if (this.hasPendingPlayFilmAndRecord() || playFilmAndRecordFilmId != null)
            {
                this.stopPlayFilmAndRecordSession(true);
            }
            else
            {
                this.stopVideoRecording();
            }

            return;
        }

        if (videoRecorder.isRecording())
        {
            this.stopVideoRecording();

            return;
        }

        Window window = mc.getWindow();
        VideoSize videoSize = this.getWorldExportVideoSize(window);

        this.applyWorldExportWindowSize(videoSize);
        this.startVideoRecording(videoSize.width, videoSize.height, false);
    }

    private KeyMapping createKey(String id, int key)
    {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key." + BBSMod.MOD_ID + "." + id, InputConstants.Type.KEYBOARD, BBSInput.toNativeKey(key), KEY_CATEGORY));
    }

    private KeyMapping createKeyMouse(String id, int button)
    {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key." + BBSMod.MOD_ID + "." + id, InputConstants.Type.MOUSE, BBSInput.toNativeMouseButton(button), KEY_CATEGORY));
    }

    private void keyOpenModelBlockEditor(Minecraft mc)
    {
        ItemStack stack = mc.player.getItemBySlot(EquipmentSlot.MAINHAND);
        ModelBlockItemRenderer.Item item = modelBlockItemRenderer.get(stack);
        GunItemRenderer.Item gunItem = gunItemRenderer.get(stack);

        if (item != null)
        {
            UIScreen.open(new UIModelBlockEditorMenu(item.entity.getProperties()));
        }
        else if (gunItem != null)
        {
            UIScreen.open(new UIModelBlockEditorMenu(gunItem.properties));
        }
    }

    private void keyPlayFilm()
    {
        if (getDashboardIfCreated() == null)
        {
            return;
        }

        UIFilmPanel panel = getDashboard().getPanel(UIFilmPanel.class);
        if (panel.getData() != null)
        {
            Films.playFilm(panel.getData().getId(), false);
        }
    }

    /**
     * Start video recording and film playback together (Ctrl+F4).
     * Recording stops automatically when the film finishes.
     */
    private void keyPlayFilmAndRecord()
    {
        if (getDashboardIfCreated() == null)
        {
            return;
        }

        UIFilmPanel panel = getDashboard().getPanel(UIFilmPanel.class);
        if (panel.getData() == null)
        {
            return;
        }

        Film film = panel.getData();
        boolean sameComboSession = film.getId().equals(playFilmAndRecordFilmId);

        if (sameComboSession && (videoRecorder.isRecording() || this.hasPendingPlayFilmAndRecord()))
        {
            this.stopPlayFilmAndRecordSession(true);

            return;
        }

        if (videoRecorder.isRecording() || this.hasPendingVideoRecording() || playFilmAndRecordFilmId != null)
        {
            return;
        }

        Window window = Minecraft.getInstance().getWindow();
        VideoSize videoSize = this.getWorldExportVideoSize(window);

        playFilmAndRecordFilmId = film.getId();

        this.applyWorldExportWindowSize(videoSize);

        if (!this.startVideoRecording(videoSize.width, videoSize.height, true))
        {
            return;
        }

        Films.playFilm(film.getId(), false);
        getFilms().setStopVideoRecordingWhenFilmFinished(film.getId());
    }

    private boolean startVideoRecording(int width, int height, boolean playFilmAndRecord)
    {
        float delaySeconds = Math.max(0F, BBSSettings.videoDelay.get());
        long delayMs = (long) (delaySeconds * 1000F);

        if (delayMs <= 0L)
        {
            return this.beginVideoRecording(width, height);
        }

        this.clearPendingVideoRecording();

        pendingVideoExportState = playFilmAndRecord ? PendingVideoExportState.FILM_WAIT_FIRST_TICK : PendingVideoExportState.VIDEO_DELAY;
        pendingVideoExportStartAtMs = System.currentTimeMillis() + delayMs;
        pendingVideoExportWidth = width;
        pendingVideoExportHeight = height;

        /* Keep export resolution during warmup so first captured frame is already settled. */
        BBSRendering.setExporting(true);
        BBSRendering.setCustomSize(true, width, height);

        return true;
    }

    private boolean beginVideoRecording(int width, int height)
    {
        try
        {
            videoRecorder.startRecording(null, BBSRendering.getTexture(), width, height);
            BBSRendering.setExporting(videoRecorder.isRecording());
            BBSRendering.setCustomSize(videoRecorder.isRecording(), width, height);

            return true;
        }
        catch (Exception e)
        {
            e.printStackTrace();
            this.stopPlayFilmAndRecordSession(true);

            String message = e.getMessage();

            Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(Component.literal(UIKeys.GENERAL_ERROR.get() + ": " + (message == null ? e.toString() : message)));

            return false;
        }
    }

    private void updatePendingVideoRecording()
    {
        if (!this.hasPendingVideoRecording())
        {
            return;
        }

        if (pendingVideoExportState == PendingVideoExportState.FILM_WAIT_FIRST_TICK)
        {
            if (!this.pausePlayFilmAndRecordAfterFirstTick())
            {
                return;
            }

            pendingVideoExportState = PendingVideoExportState.FILM_DELAY_PAUSED;
        }

        if (System.currentTimeMillis() < pendingVideoExportStartAtMs)
        {
            return;
        }

        int width = pendingVideoExportWidth;
        int height = pendingVideoExportHeight;
        PendingVideoExportState previousState = pendingVideoExportState;

        this.clearPendingVideoRecording();

        if (this.beginVideoRecording(width, height) && previousState == PendingVideoExportState.FILM_DELAY_PAUSED)
        {
            this.resumePlayFilmAndRecordAfterDelay();
        }
    }

    private boolean pausePlayFilmAndRecordAfterFirstTick()
    {
        if (playFilmAndRecordFilmId == null)
        {
            return true;
        }

        BaseFilmController controller = films.getController(playFilmAndRecordFilmId);

        if (controller == null || controller.getTick() < 1)
        {
            return false;
        }

        if (!controller.paused)
        {
            controller.togglePause();
        }

        if (ClientNetwork.isIsBBSModOnServer())
        {
            ClientNetwork.sendActionState(playFilmAndRecordFilmId, ActionState.PAUSE, controller.getTick());
        }

        return true;
    }

    private void resumePlayFilmAndRecordAfterDelay()
    {
        if (playFilmAndRecordFilmId == null)
        {
            return;
        }

        BaseFilmController controller = this.getFilms().getController(playFilmAndRecordFilmId);
        int tick = 0;

        if (controller != null)
        {
            tick = Math.max(controller.getTick(), 0);

            if (controller.paused)
            {
                controller.togglePause();
            }
        }

        if (ClientNetwork.isIsBBSModOnServer())
        {
            ClientNetwork.sendActionState(playFilmAndRecordFilmId, ActionState.PLAY, tick);
        }
    }

    private int getEvenVideoDimension(int value)
    {
        value = Math.max(value, 2);

        return value % 2 == 0 ? value : value - 1;
    }

    private VideoSize getWorldExportVideoSize(Window window)
    {
        if (BBSSettings.worldExportResizeWindow.get())
        {
            int width = this.getEvenVideoDimension(BBSSettings.videoWidth.get());
            int height = this.getEvenVideoDimension(BBSSettings.videoHeight.get());

            return new VideoSize(width, height);
        }

        int width = this.getEvenVideoDimension(window.getScreenWidth());
        int height = this.getEvenVideoDimension(window.getScreenHeight());

        return new VideoSize(width, height);
    }

    private void applyWorldExportWindowSize(VideoSize videoSize)
    {
        if (BBSSettings.worldExportResizeWindow.get())
        {
            worldExportWindowSession.begin(videoSize.width, videoSize.height);

            return;
        }

        worldExportWindowSession.clear();
    }

    private void restoreWorldExportWindowSize()
    {
        worldExportWindowSession.restore();
    }

    private boolean hasPendingVideoRecording()
    {
        return pendingVideoExportState != PendingVideoExportState.NONE;
    }

    private boolean hasPendingPlayFilmAndRecord()
    {
        return pendingVideoExportState == PendingVideoExportState.FILM_WAIT_FIRST_TICK || pendingVideoExportState == PendingVideoExportState.FILM_DELAY_PAUSED;
    }

    private void clearPendingVideoRecording()
    {
        pendingVideoExportState = PendingVideoExportState.NONE;
        pendingVideoExportStartAtMs = 0L;
        pendingVideoExportWidth = 0;
        pendingVideoExportHeight = 0;
    }

    private void stopPlayFilmAndRecordSession(boolean stopFilm)
    {
        this.stopVideoRecording();

        if (stopFilm && playFilmAndRecordFilmId != null && films.has(playFilmAndRecordFilmId))
        {
            Films.playFilm(playFilmAndRecordFilmId, false);
        }

        this.clearPlayFilmAndRecordSessionState();
    }

    private void clearPlayFilmAndRecordSessionState()
    {
        this.getFilms().clearStopVideoRecordingWhenFilmFinished();
        playFilmAndRecordFilmId = null;
    }

    private void stopVideoRecording()
    {
        this.clearPendingVideoRecording();

        if (videoRecorder.isRecording())
        {
            videoRecorder.stopRecording();
        }

        BBSRendering.setExporting(false);
        BBSRendering.setCustomSize(false, 0, 0);
        this.restoreWorldExportWindowSize();
    }

    private void keyPauseFilm()
    {
        if (getDashboardIfCreated() == null)
        {
            return;
        }

        UIFilmPanel panel = getDashboard().getPanel(UIFilmPanel.class);
        if (panel.getData() != null)
        {
            Films.pauseFilm(panel.getData().getId());
        }
    }

    private void keyRecordReplay()
    {
        UIDashboard dashboard = getDashboard();
        UIFilmPanel panel = dashboard.getPanel(UIFilmPanel.class);

        if (panel != null && panel.getData() != null)
        {
            Recorder recorder = getFilms().getRecorder();

            if (recorder != null)
            {
                recorder = BBSModClient.getFilms().stopRecording();

                if (recorder == null || recorder.hasNotStarted() || panel.getData() == null)
                {
                    return;
                }

                panel.applyRecordedKeyframes(recorder, panel.getData());
            }
            else
            {
                Replay replay = panel.replayEditor.getReplay();
                int index = panel.getData().replays.getList().indexOf(replay);

                if (index >= 0)
                {
                    getFilms().startRecording(panel.getData(), index, 0);
                }
            }
        }
    }

    private void keyOpenReplays()
    {
        UIDashboard dashboard = getDashboard();

        UIScreen.open(dashboard);

        if (dashboard.getPanels().panel instanceof UIFilmPanel panel && panel.getData() != null)
        {
            panel.showPanel(panel.replayEditor);
        }
        else
        {
            dashboard.setPanel(dashboard.getPanel(UIFilmPanel.class));
        }
    }

    private void keyTeleport()
    {
        UIDashboard dashboard = getDashboard();
        UIFilmPanel panel = dashboard.getPanel(UIFilmPanel.class);

        if (panel != null)
        {
            panel.replayEditor.teleport();
        }
    }

    private enum PendingVideoExportState
    {
        NONE,
        VIDEO_DELAY,
        FILM_WAIT_FIRST_TICK,
        FILM_DELAY_PAUSED
    }

    private static class VideoSize
    {
        private final int width;
        private final int height;

        private VideoSize(int width, int height)
        {
            this.width = width;
            this.height = height;
        }
    }
}
