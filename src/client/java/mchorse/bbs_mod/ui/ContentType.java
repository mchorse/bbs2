package mchorse.bbs_mod.ui;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.FilmManager;
import mchorse.bbs_mod.cubic.editor.ModelEditorData;
import mchorse.bbs_mod.cubic.editor.ModelRepository;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.particles.ParticleScheme;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDataDashboardPanel;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel;
import mchorse.bbs_mod.ui.particles.UIParticleSchemePanel;
import mchorse.bbs_mod.utils.RecentIds;
import mchorse.bbs_mod.utils.repos.FilmFolderRepository;
import mchorse.bbs_mod.utils.repos.FilmRepository;
import mchorse.bbs_mod.utils.repos.FolderManagerRepository;
import mchorse.bbs_mod.utils.repos.IRepository;
import net.minecraft.client.MinecraftClient;

import java.io.File;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

public class ContentType
{
    private static final RecentIds RECENT_PARTICLES = new RecentIds(() -> new File(BBSMod.getSettingsFolder(), "recent_particles.json"));
    private static final IRepository<ParticleScheme> PARTICLE_REPOSITORY = new FolderManagerRepository<>(BBSModClient.getParticles(), RECENT_PARTICLES);
    private static final RecentIds RECENT_MODELS = new RecentIds(() -> new File(BBSMod.getSettingsFolder(), "recent_models.json"));
    private static final IRepository<ModelEditorData> MODELS_REPOSITORY = new ModelRepository(RECENT_MODELS);
    private static final RecentIds LOCAL_RECENT_FILMS = new RecentIds(() -> new File(BBSMod.getAssetsFolder().getParentFile(), "data/recent_films.json"));
    private static final IRepository<Film> FILMS_REPOSITORY = new FilmFolderRepository(BBSMod.getFilms(), BBSMod.getRecentFilms());
    private static final IRepository<Film> FILMS_LOCAL_REPOSITORY = new FilmFolderRepository(new FilmManager(() -> new File(BBSMod.getAssetsFolder().getParentFile(), "data/films")), LOCAL_RECENT_FILMS);
    private static final IRepository<Film> FILMS_REMOTE_REPOSITORY = new FilmRepository();

    public static final ContentType PARTICLES = new ContentType("particles", () -> PARTICLE_REPOSITORY, (dashboard) -> dashboard.getPanel(UIParticleSchemePanel.class));
    public static final ContentType FILMS = new ContentType("films", ContentType::getFilmsRepository, (dashboard) -> dashboard.getPanel(UIFilmPanel.class));
    public static final ContentType MODELS = new ContentType("models", () -> MODELS_REPOSITORY, (dashboard) -> dashboard.getPanel(UIModelEditorPanel.class));

    private static IRepository<? extends ValueGroup> getFilmsRepository()
    {
        if (MinecraftClient.getInstance().isIntegratedServerRunning())
        {
            return FILMS_REPOSITORY;
        }

        return ClientNetwork.isIsBBSModOnServer() ? FILMS_REMOTE_REPOSITORY : FILMS_LOCAL_REPOSITORY;
    }

    /**
     * Recently opened films, resolved the same way as {@link #getFilmsRepository()}:
     * in singleplayer the world's list is read in-process, on a BBS server it's
     * the server synced list, and in serverless mode it's a client-local list.
     */
    public static List<String> getRecentFilms()
    {
        if (MinecraftClient.getInstance().isIntegratedServerRunning())
        {
            return BBSMod.getRecentFilms().getRecent();
        }

        return ClientNetwork.isIsBBSModOnServer() ? ClientNetwork.getRecentFilms() : LOCAL_RECENT_FILMS.getRecent();
    }

    /**
     * Recently opened particle schemes. Unlike films, particle schemes are
     * always client-local, so the list is kept in the local settings folder.
     */
    public static List<String> getRecentParticles()
    {
        return RECENT_PARTICLES.getRecent();
    }

    /**
     * Recently opened models. Like particle schemes, models are client-local
     * assets, so the list is kept in the local settings folder.
     */
    public static List<String> getRecentModels()
    {
        return RECENT_MODELS.getRecent();
    }

    private final String id;
    private Supplier<IRepository<? extends ValueGroup>> manager;
    private Function<UIDashboard, UIDataDashboardPanel> dashboardPanel;

    public ContentType(String id, Supplier<IRepository<? extends ValueGroup>> manager, Function<UIDashboard, UIDataDashboardPanel> dashboardPanel)
    {
        this.id = id;
        this.manager = manager;
        this.dashboardPanel = dashboardPanel;
    }

    public String getId()
    {
        return this.id;
    }

    public IRepository<? extends ValueGroup> getRepository()
    {
        return this.manager.get();
    }

    public UIDataDashboardPanel get(UIDashboard dashboard)
    {
        return this.dashboardPanel.apply(dashboard);
    }
}