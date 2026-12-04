package mchorse.bbs_mod;

import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraft.util.NonNullList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.block.material.Material;
import mchorse.bbs_mod.proxy.CommonProxy;
import mchorse.bbs_mod.network.Network;
import mchorse.bbs_mod.entity.IEntityFormProvider;

import mchorse.bbs_mod.actions.ActionHandler;
import mchorse.bbs_mod.actions.ActionManager;
import mchorse.bbs_mod.actions.types.AttackActionClip;
import mchorse.bbs_mod.actions.types.DamageActionClip;
import mchorse.bbs_mod.actions.types.SwipeActionClip;
import mchorse.bbs_mod.actions.types.blocks.BreakBlockActionClip;
import mchorse.bbs_mod.actions.types.blocks.InteractBlockActionClip;
import mchorse.bbs_mod.actions.types.blocks.PlaceBlockActionClip;
import mchorse.bbs_mod.actions.types.chat.ChatActionClip;
import mchorse.bbs_mod.actions.types.chat.CommandActionClip;
import mchorse.bbs_mod.actions.types.item.ItemDropActionClip;
import mchorse.bbs_mod.actions.types.item.UseBlockItemActionClip;
import mchorse.bbs_mod.actions.types.item.UseItemActionClip;
import mchorse.bbs_mod.blocks.ModelBlock;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.camera.clips.ClipFactoryData;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.clips.misc.CurveClip;
import mchorse.bbs_mod.camera.clips.misc.FilterClip;
import mchorse.bbs_mod.camera.clips.misc.ImageClip;
import mchorse.bbs_mod.camera.clips.misc.SubtitleClip;
import mchorse.bbs_mod.camera.clips.misc.VideoClip;
import mchorse.bbs_mod.camera.clips.modifiers.DollyZoomClip;
import mchorse.bbs_mod.camera.clips.modifiers.DragClip;
import mchorse.bbs_mod.camera.clips.modifiers.ForwardClip;
import mchorse.bbs_mod.camera.clips.modifiers.LookClip;
import mchorse.bbs_mod.camera.clips.modifiers.MathClip;
import mchorse.bbs_mod.camera.clips.modifiers.OrbitClip;
import mchorse.bbs_mod.camera.clips.modifiers.RemapperClip;
import mchorse.bbs_mod.camera.clips.modifiers.ShakeClip;
import mchorse.bbs_mod.camera.clips.modifiers.TrackerClip;
import mchorse.bbs_mod.camera.clips.overwrite.MovementClip;
import mchorse.bbs_mod.camera.clips.overwrite.PathClip;
import mchorse.bbs_mod.entity.ActorEntity;
import mchorse.bbs_mod.entity.GunProjectileEntity;
import mchorse.bbs_mod.events.BBSAddonMod;
import mchorse.bbs_mod.events.EventBus;
import mchorse.bbs_mod.events.register.RegisterFormsEvent;
import mchorse.bbs_mod.events.register.RegisterSettingsEvent;
import mchorse.bbs_mod.events.register.RegisterSourcePacksEvent;
import mchorse.bbs_mod.film.FilmManager;
import mchorse.bbs_mod.forms.FormArchitect;
import mchorse.bbs_mod.forms.forms.AnchorForm;
import mchorse.bbs_mod.forms.forms.BillboardForm;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.ExtrudedForm;
import mchorse.bbs_mod.forms.forms.FramebufferForm;
import mchorse.bbs_mod.forms.forms.ItemForm;
import mchorse.bbs_mod.forms.forms.LabelForm;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.ParticleForm;
import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.forms.forms.TrailForm;
import mchorse.bbs_mod.forms.forms.VanillaParticleForm;
import mchorse.bbs_mod.forms.forms.VideoForm;
import mchorse.bbs_mod.items.GunItem;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.resources.AssetProvider;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.resources.packs.ExternalAssetsSourcePack;
import mchorse.bbs_mod.resources.packs.InternalAssetsSourcePack;
import mchorse.bbs_mod.settings.Settings;
import mchorse.bbs_mod.settings.SettingsBuilder;
import mchorse.bbs_mod.settings.SettingsManager;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.RecentIds;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.factory.MapFactory;
import net.minecraft.block.Block;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.Item;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@Mod(modid = BBSMod.MOD_ID, name = "BBS", version = BBSBuild.VERSION, acceptedMinecraftVersions = "[1.12.2]")
public class BBSMod
{
    public static final String MOD_ID = "bbs";

    public static final EventBus events = new EventBus();

    public static final ResourceLocation ACTOR_ENTITY = new ResourceLocation(MOD_ID, "actor");
    public static final ResourceLocation GUN_PROJECTILE_ENTITY = new ResourceLocation(MOD_ID, "gun_projectile");
    public static final Block MODEL_BLOCK = new ModelBlock();
    public static final Block CHROMA_RED_BLOCK = createChromaBlock();
    public static final Block CHROMA_GREEN_BLOCK = createChromaBlock();
    public static final Block CHROMA_BLUE_BLOCK = createChromaBlock();
    public static final Block CHROMA_CYAN_BLOCK = createChromaBlock();
    public static final Block CHROMA_MAGENTA_BLOCK = createChromaBlock();
    public static final Block CHROMA_YELLOW_BLOCK = createChromaBlock();
    public static final Block CHROMA_BLACK_BLOCK = createChromaBlock();
    public static final Block CHROMA_WHITE_BLOCK = createChromaBlock();

    public static final ItemBlock MODEL_BLOCK_ITEM = new ItemBlock(MODEL_BLOCK);
    public static final GunItem GUN_ITEM = new GunItem();
    public static final ItemBlock CHROMA_RED_BLOCK_ITEM = new ItemBlock(CHROMA_RED_BLOCK);
    public static final ItemBlock CHROMA_GREEN_BLOCK_ITEM = new ItemBlock(CHROMA_GREEN_BLOCK);
    public static final ItemBlock CHROMA_BLUE_BLOCK_ITEM = new ItemBlock(CHROMA_BLUE_BLOCK);
    public static final ItemBlock CHROMA_CYAN_BLOCK_ITEM = new ItemBlock(CHROMA_CYAN_BLOCK);
    public static final ItemBlock CHROMA_MAGENTA_BLOCK_ITEM = new ItemBlock(CHROMA_MAGENTA_BLOCK);
    public static final ItemBlock CHROMA_YELLOW_BLOCK_ITEM = new ItemBlock(CHROMA_YELLOW_BLOCK);
    public static final ItemBlock CHROMA_BLACK_BLOCK_ITEM = new ItemBlock(CHROMA_BLACK_BLOCK);
    public static final ItemBlock CHROMA_WHITE_BLOCK_ITEM = new ItemBlock(CHROMA_WHITE_BLOCK);

    public static final String BBS_EDITING_RULE = "bbsEditing";
    public static final CreativeTabs ITEM_GROUP = new BBSCreativeTab();

    public static final SoundEvent CLICK = registerSound("click");

    private static ActionManager actions;

    /* Important folders */
    private static File gameFolder;
    private static File assetsFolder;
    private static File settingsFolder;

    /* Core services */
    private static AssetProvider provider;
    private static ExternalAssetsSourcePack originalSourcePack;

    /* Foundation services */
    private static SettingsManager settings;
    private static FormArchitect forms;

    /* Data */
    private static FilmManager films;
    private static RecentIds recentFilms;

    private static List<Runnable> runnables = new ArrayList<>();

    private static MapFactory<Clip, ClipFactoryData> factoryCameraClips;
    private static MapFactory<Clip, ClipFactoryData> factoryActionClips;

    @SidedProxy(clientSide = "mchorse.bbs_mod.proxy.ClientProxy", serverSide = "mchorse.bbs_mod.proxy.CommonProxy")
    public static CommonProxy proxy;

    private static File worldFolder;

    private static SoundEvent registerSound(String path)
    {
        ResourceLocation id = new ResourceLocation(MOD_ID, path);

        return new SoundEvent(id).setRegistryName(id);
    }

    public static File getWorldFolder()
    {
        return worldFolder;
    }

    private static Block createChromaBlock()
    {
        return new Block(Material.ROCK).setBlockUnbreakable().setResistance(3600000F);
    }

    private static ItemStack createModelBlockStack(Link texture)
    {
        ItemStack stack = new ItemStack(MODEL_BLOCK_ITEM);
        ModelBlockEntity entity = new ModelBlockEntity(BlockPos.ORIGIN, MODEL_BLOCK.getDefaultState());
        NBTTagCompound nbt = new NBTTagCompound();
        BillboardForm form = new BillboardForm();
        ModelProperties properties = entity.getProperties();

        form.transform.get().translate.set(0F, 0.5F, 0F);
        form.texture.set(texture);
        properties.setForm(form);
        properties.getTransformFirstPerson().translate.set(0F, 0F, -0.25F);

        NBTTagCompound compound = entity.writeToNBT(new NBTTagCompound());

        nbt.setTag("BlockEntityTag", compound);
        stack.setTagCompound(nbt);

        return stack;
    }

    /**
     * Main folder, where all the other folders are located.
     */
    public static File getGameFolder()
    {
        return gameFolder;
    }

    public static File getGamePath(String path)
    {
        return new File(gameFolder, path);
    }

    /**
     * Assets folder within game's folder. It's used to store any assets that can
     * be loaded by {@link #provider}.
     */
    public static File getAssetsFolder()
    {
        return getOriginalSourcePack().getFolder();
    }

    public static File getAudioFolder()
    {
        return getAssetsPath("audio");
    }

    public static File getAssetsPath(String path)
    {
        return new File(getAssetsFolder(), path);
    }

    public static File getAudioCacheFolder()
    {
        return getSettingsPath("audio_cache");
    }

    /**
     * Config folder within game's folder. It's used to store any configuration
     * files.
     */
    public static File getSettingsFolder()
    {
        return settingsFolder;
    }

    public static File getSettingsPath(String path)
    {
        return new File(settingsFolder, path);
    }

    public static File getExportFolder()
    {
        return getGamePath("export");
    }

    public static ActionManager getActions()
    {
        return actions;
    }

    public static AssetProvider getProvider()
    {
        return provider;
    }

    public static ExternalAssetsSourcePack getOriginalSourcePack()
    {
        return originalSourcePack;
    }

    public static SettingsManager getSettings()
    {
        return settings;
    }

    public static FormArchitect getForms()
    {
        return forms;
    }

    public static FilmManager getFilms()
    {
        return films;
    }

    public static RecentIds getRecentFilms()
    {
        return recentFilms;
    }

    public static String getVersion()
    {
        return BBSBuild.VERSION;
    }

    public static String getGitCommit()
    {
        return BBSBuild.GIT_COMMIT;
    }

    public static MapFactory<Clip, ClipFactoryData> getFactoryCameraClips()
    {
        return factoryCameraClips;
    }

    public static MapFactory<Clip, ClipFactoryData> getFactoryActionClips()
    {
        return factoryActionClips;
    }

    public static Settings setupConfig(Icon icon, String id, File destination, Consumer<SettingsBuilder> registerer)
    {
        SettingsBuilder builder = new SettingsBuilder(icon, id, destination);
        Settings settings = builder.getSettings();

        registerer.accept(builder);

        BBSMod.settings.modules.put(settings.getId(), settings);
        BBSMod.settings.load(settings, settings.file);

        return settings;
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event)
    {
        /* Core */
        gameFolder = event.getModConfigurationDirectory().getParentFile();
        assetsFolder = new File(gameFolder, "config/bbs/assets");
        settingsFolder = new File(gameFolder, "config/bbs/settings");

        assetsFolder.mkdirs();

        MinecraftForge.EVENT_BUS.register(this);

        for (ModContainer container : Loader.instance().getActiveModList())
        {
            if (container.getMod() instanceof BBSAddonMod)
            {
                events.register(container.getMod());
            }
        }

        actions = new ActionManager();

        originalSourcePack = new ExternalAssetsSourcePack(Link.ASSETS, assetsFolder).providesFiles();
        provider = new AssetProvider();
        provider.register(originalSourcePack);
        provider.register(new InternalAssetsSourcePack());

        events.post(new RegisterSourcePacksEvent(provider));

        settings = new SettingsManager();
        forms = new FormArchitect();
        forms
            .register(Link.bbs("billboard"), BillboardForm.class, null)
            .register(Link.bbs("label"), LabelForm.class, null)
            .register(Link.bbs("model"), ModelForm.class, null)
            .register(Link.bbs("particle"), ParticleForm.class, null)
            .register(Link.bbs("extruded"), ExtrudedForm.class, null)
            .register(Link.bbs("block"), BlockForm.class, null)
            .register(Link.bbs("item"), ItemForm.class, null)
            .register(Link.bbs("anchor"), AnchorForm.class, null)
            .register(Link.bbs("mob"), MobForm.class, null)
            .register(Link.bbs("vanilla_particles"), VanillaParticleForm.class, null)
            .register(Link.bbs("trail"), TrailForm.class, null)
            .register(Link.bbs("structure"), StructureForm.class, null)
            .register(Link.bbs("framebuffer"), FramebufferForm.class, null)
            .register(Link.bbs("video"), VideoForm.class, null);

        events.post(new RegisterFormsEvent(forms));

        films = new FilmManager(() -> new File(worldFolder, "bbs/films"));
        recentFilms = new RecentIds(() -> new File(worldFolder, "bbs/recent_films.json"));

        /* Register camera clips */
        factoryCameraClips = new MapFactory<Clip, ClipFactoryData>()
            .register(Link.bbs("movement"), MovementClip.class, new ClipFactoryData(Icons.FRUSTUM, Colors.GARFIELD))
            .register(Link.bbs("audio"), AudioClip.class, new ClipFactoryData(Icons.SOUND, 0xffffff))
            .register(Link.bbs("shake"), ShakeClip.class, new ClipFactoryData(Icons.EXCHANGE, 0x159e64))
            .register(Link.bbs("tracker"), TrackerClip.class, new ClipFactoryData(Icons.USER, 0xffffff))
            .register(Link.bbs("drag"), DragClip.class, new ClipFactoryData(Icons.FADING, 0x4baff7))
            .register(Link.bbs("look"), LookClip.class, new ClipFactoryData(Icons.VISIBLE, 0x197fff))
            .register(Link.bbs("path"), PathClip.class, new ClipFactoryData(Icons.GALLERY, 0x6820ad))
            .register(Link.bbs("orbit"), OrbitClip.class, new ClipFactoryData(Icons.GLOBE, 0xd82253))
            .register(Link.bbs("curve"), CurveClip.class, new ClipFactoryData(Icons.ARC, 0xff1493))
            .register(Link.bbs("forward"), ForwardClip.class, new ClipFactoryData(Icons.ACTION, 0xf861a9))
            .register(Link.bbs("remapper"), RemapperClip.class, new ClipFactoryData(Icons.TIME, 0x222222))
            .register(Link.bbs("subtitle"), SubtitleClip.class, new ClipFactoryData(Icons.FONT, 0x888899))
            .register(Link.bbs("filter"), FilterClip.class, new ClipFactoryData(Icons.FILTER, 0xcccccc))
            .register(Link.bbs("dolly_zoom"), DollyZoomClip.class, new ClipFactoryData(Icons.VIDEO_CAMERA, 0x7d56c9))
            .register(Link.bbs("math"), MathClip.class, new ClipFactoryData(Icons.GRAPH, 0x6820ad))
            .register(Link.bbs("image"), ImageClip.class, new ClipFactoryData(Icons.LANDSCAPE, Colors.RED))
            .register(Link.bbs("video"), VideoClip.class, new ClipFactoryData(Icons.VIDEO_CAMERA, 0xff1493));

        factoryActionClips = new MapFactory<Clip, ClipFactoryData>()
            .register(Link.bbs("chat"), ChatActionClip.class, new ClipFactoryData(Icons.BUBBLE, Colors.YELLOW))
            .register(Link.bbs("command"), CommandActionClip.class, new ClipFactoryData(Icons.PROPERTIES, Colors.ACTIVE))
            .register(Link.bbs("place_block"), PlaceBlockActionClip.class, new ClipFactoryData(Icons.BLOCK, Colors.INACTIVE))
            .register(Link.bbs("interact_block"), InteractBlockActionClip.class, new ClipFactoryData(Icons.FULLSCREEN, Colors.MAGENTA))
            .register(Link.bbs("break_block"), BreakBlockActionClip.class, new ClipFactoryData(Icons.BULLET, Colors.GREEN))
            .register(Link.bbs("use_item"), UseItemActionClip.class, new ClipFactoryData(Icons.POINTER, Colors.BLUE))
            .register(Link.bbs("use_block_item"), UseBlockItemActionClip.class, new ClipFactoryData(Icons.BUCKET, Colors.CYAN))
            .register(Link.bbs("drop_item"), ItemDropActionClip.class, new ClipFactoryData(Icons.ARROW_DOWN, Colors.DEEP_PINK))
            .register(Link.bbs("attack"), AttackActionClip.class, new ClipFactoryData(Icons.DROP, Colors.RED))
            .register(Link.bbs("damage"), DamageActionClip.class, new ClipFactoryData(Icons.SKULL, Colors.CURSOR))
            .register(Link.bbs("swipe"), SwipeActionClip.class, new ClipFactoryData(Icons.LIMB, Colors.ORANGE));

        setupConfig(Icons.SETTINGS, "bbs", new File(settingsFolder, "bbs.json"), BBSSettings::register);
        setupConfig(Icons.LAYOUT, "sections", new File(settingsFolder, "sections.json"), BBSSettings::registerSections);

        events.post(new RegisterSettingsEvent());

        Network.setup();
        ServerNetwork.setup();
        ActionHandler.registerHandlers(actions);
        EntityRegistry.registerModEntity(ACTOR_ENTITY, ActorEntity.class, "actor", 0, this, 256, 1, true);
        EntityRegistry.registerModEntity(GUN_PROJECTILE_ENTITY, GunProjectileEntity.class, "gun_projectile", 1, this, 384, 1, true);
        TileEntity.register(new ResourceLocation(MOD_ID, "model_block_entity").toString(), ModelBlockEntity.class);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event)
    {
        proxy.init();
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event)
    {
        worldFolder = event.getServer().getWorld(0).getSaveHandler().getWorldDirectory();
        event.registerServerCommand(new BBSCommands());
    }

    /**
     * Stopping, not stopped: the worlds are saved before {@link FMLServerStoppedEvent}
     */
    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event)
    {
        actions.reset();
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event)
    {
        ServerNetwork.reset();
        runnables.clear();
    }

    @SubscribeEvent
    public void registerBlocks(RegistryEvent.Register<Block> event)
    {
        Block[] blocks = {MODEL_BLOCK, CHROMA_RED_BLOCK, CHROMA_GREEN_BLOCK, CHROMA_BLUE_BLOCK, CHROMA_CYAN_BLOCK, CHROMA_MAGENTA_BLOCK, CHROMA_YELLOW_BLOCK, CHROMA_BLACK_BLOCK, CHROMA_WHITE_BLOCK};
        String[] names = {"model", "chroma_red", "chroma_green", "chroma_blue", "chroma_cyan", "chroma_magenta", "chroma_yellow", "chroma_black", "chroma_white"};

        for (int i = 0; i < blocks.length; i++)
        {
            event.getRegistry().register(blocks[i].setRegistryName(MOD_ID, names[i]).setTranslationKey(MOD_ID + "." + names[i]).setCreativeTab(ITEM_GROUP));
        }
    }

    @SubscribeEvent
    public void registerItems(RegistryEvent.Register<Item> event)
    {
        ItemBlock[] blocks = {MODEL_BLOCK_ITEM, CHROMA_RED_BLOCK_ITEM, CHROMA_GREEN_BLOCK_ITEM, CHROMA_BLUE_BLOCK_ITEM, CHROMA_CYAN_BLOCK_ITEM, CHROMA_MAGENTA_BLOCK_ITEM, CHROMA_YELLOW_BLOCK_ITEM, CHROMA_BLACK_BLOCK_ITEM, CHROMA_WHITE_BLOCK_ITEM};

        for (ItemBlock item : blocks)
        {
            event.getRegistry().register(item.setRegistryName(item.getBlock().getRegistryName()));
        }

        event.getRegistry().register(GUN_ITEM.setRegistryName(MOD_ID, "gun").setTranslationKey(MOD_ID + ".gun").setCreativeTab(ITEM_GROUP));
    }

    @SubscribeEvent
    public void registerSounds(RegistryEvent.Register<SoundEvent> event)
    {
        event.getRegistry().register(CLICK);
    }

    @SubscribeEvent
    public void worldLoaded(WorldEvent.Load event)
    {
        GameRules rules = event.getWorld().getGameRules();

        if (!rules.hasRule(BBS_EDITING_RULE))
        {
            rules.addGameRule(BBS_EDITING_RULE, "true", GameRules.ValueType.BOOLEAN_VALUE);
        }
    }

    @SubscribeEvent
    public void playerJoined(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent event)
    {
        if (event.player instanceof EntityPlayerMP player)
        {
            ServerNetwork.sendHandshake(player.getServer(), player);
            ServerNetwork.sendRecentFilms(player.getServer(), player);
            ServerNetwork.sendMorphToTracked(player, Morph.getMorph(player).getForm());
        }
    }

    @SubscribeEvent
    public void playerLeft(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent event)
    {
        if (event.player instanceof EntityPlayerMP player)
        {
            actions.stopFor(player);
        }

        ServerNetwork.disconnect(event.player.getUniqueID());
    }

    @SubscribeEvent
    public void serverTick(TickEvent.ServerTickEvent event)
    {
        if (event.phase == TickEvent.Phase.START)
        {
            actions.tick();
        }
        else
        {
            List<Runnable> pending = new ArrayList<>(runnables);

            runnables.clear();
            pending.forEach(Runnable::run);
        }
    }

    @SubscribeEvent
    public void startTracking(PlayerEvent.StartTracking event)
    {
        if (event.getEntityPlayer() instanceof EntityPlayerMP player)
        {
            runnables.add(() ->
            {
                if (event.getTarget() instanceof EntityPlayerMP target)
                {
                    Morph morph = Morph.getMorph(target);

                    if (morph != null)
                    {
                        ServerNetwork.sendMorph(player, target.getEntityId(), morph.getForm());
                    }
                }
                else if (event.getTarget() instanceof IEntityFormProvider provider)
                {
                    ServerNetwork.sendEntityForm(player, event.getTarget().getEntityId(), provider.getForm());
                }

                if (event.getTarget() instanceof GunProjectileEntity projectile)
                {
                    ServerNetwork.sendGunProperties(player, projectile);
                }
            });
        }
    }

    private static class BBSCreativeTab extends CreativeTabs
    {
        private BBSCreativeTab()
        {
            super("bbs.main");
        }

        @Override
        public ItemStack createIcon()
        {
            return createModelBlockStack(Link.assets("textures/icon.png"));
        }

        @Override
        public void displayAllRelevantItems(NonNullList<ItemStack> items)
        {
            items.add(createModelBlockStack(Link.assets("textures/model_block.png")));

            for (Item item : new Item[] {CHROMA_RED_BLOCK_ITEM, CHROMA_GREEN_BLOCK_ITEM, CHROMA_BLUE_BLOCK_ITEM, CHROMA_CYAN_BLOCK_ITEM, CHROMA_MAGENTA_BLOCK_ITEM, CHROMA_YELLOW_BLOCK_ITEM, CHROMA_BLACK_BLOCK_ITEM, CHROMA_WHITE_BLOCK_ITEM, GUN_ITEM})
            {
                items.add(new ItemStack(item));
            }
        }
    }
}
