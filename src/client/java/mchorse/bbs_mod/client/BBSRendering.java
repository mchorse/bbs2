package mchorse.bbs_mod.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.BBSRenderTargets;
import mchorse.bbs_mod.graphics.BBSTransparency;
import mchorse.bbs_mod.graphics.gui.BBSGuiSurface;
import mchorse.bbs_mod.mixin.client.GameRendererAccessor;
import mchorse.bbs_mod.mixin.client.WorldRendererAccessor;
import net.minecraft.client.renderer.state.WindowRenderState;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.misc.CurveClip;
import mchorse.bbs_mod.camera.controller.CameraWorkCameraController;
import mchorse.bbs_mod.camera.controller.PlayCameraController;
import mchorse.bbs_mod.cubic.render.DebugOverlay;
import mchorse.bbs_mod.events.ModelBlockEntityUpdateCallback;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.FilmPostProcessingRenderer;
import mchorse.bbs_mod.film.FirstPersonFilmController;
import mchorse.bbs_mod.film.ReplayTrajectory;
import mchorse.bbs_mod.film.WorldFilmController;
import mchorse.bbs_mod.forms.renderers.utils.RecolorVertexConsumer;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIClipDataRenderer;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.VideoRecorder;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.iris.IrisUtils;
import mchorse.bbs_mod.utils.iris.ShaderCurves;
import mchorse.bbs_mod.utils.iris.ShaderMenu;
import mchorse.bbs_mod.utils.sodium.SodiumUtils;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import mchorse.bbs_mod.client.BBSWorldRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.irisshaders.iris.uniforms.custom.cached.CachedUniform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix4fc;
import java.io.File;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public class BBSRendering
{
    private static final FilmPostProcessingRenderer POST_PROCESSING = new FilmPostProcessingRenderer();
    private static final BBSRenderTargets EXPORT_TARGETS = new BBSRenderTargets();

    /**
     * Cached rendered model blocks
     */
    public static final Set<ModelBlockEntity> capturedModelBlocks = new HashSet<>();

    /** The world moved on to a new video frame: the first of its held renders */
    public static boolean canRender;

    /** The last of a video frame's held renders, the one the recording takes */
    public static boolean canRecord;

    public static boolean renderingWorld;
    public static int lastAction;

    private static boolean customSize;
    private static boolean exporting;
    private static boolean iris;
    private static boolean sodium;
    private static boolean optifine;

    private static int width;
    private static int height;

    private static boolean chunkCullingSuspended;
    private static boolean lastChunkCulling;

    private static Texture texture;
    private static Runnable pendingExportResolutionAction;
    private static int pendingExportFrames;
    private static volatile boolean holdingExportFrame;
    private static List<UIClipDataRenderer.Layer> layers = List.of();
    private static boolean frameCustom;
    private static boolean targetsActive;
    private static int frameWidth;
    private static int frameHeight;
    private static int windowWidth;
    private static int windowHeight;
    private static long frameIndex;
    private static float tanHalfFov = 0.7002075F;

    public static int getMotionBlur()
    {
        return getMotionBlur(BBSSettings.videoFrameRate.get(), getMotionBlurFactor());
    }

    public static int getMotionBlur(double fps, int target)
    {
        int i = 0;

        while (fps < target)
        {
            fps *= 2;

            i++;
        }

        return i;
    }

    public static int getMotionBlurFactor()
    {
        return getMotionBlurFactor(BBSSettings.videoMotionBlur.get());
    }

    public static int getMotionBlurFactor(int integer)
    {
        return integer == 0 ? 0 : (int) Math.pow(2, 6 + integer);
    }

    public static int getVideoWidth()
    {
        return width == 0 ? BBSSettings.videoWidth.get() : width;
    }

    public static int getVideoHeight()
    {
        return height == 0 ? BBSSettings.videoHeight.get() : height;
    }

    public static void setExporting(boolean exporting)
    {
        BBSRendering.exporting = exporting;
    }

    public static int getRenderScale()
    {
        if (!exporting || !customSize)
        {
            return 1;
        }

        int largest = Math.max(getVideoWidth(), getVideoHeight());
        int limit = Math.max(1, RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSize() / Math.max(1, largest));

        return MathUtils.clamp(BBSSettings.videoRenderScale.get(), 1, limit);
    }

    public static int getRenderWidth()
    {
        return getVideoWidth() * getRenderScale();
    }

    public static int getRenderHeight()
    {
        return getVideoHeight() * getRenderScale();
    }

    public static int getVideoFrameRate()
    {
        int frameRate = BBSSettings.videoFrameRate.get();

        return frameRate * (1 << getMotionBlur(frameRate, getMotionBlurFactor()));
    }

    public static File getVideoFolder()
    {
        File movies = new File(BBSMod.getSettingsFolder().getParentFile(), "movies");
        File exportPath = new File(BBSSettings.videoExportPath.get());

        if (!exportPath.getPath().isEmpty() && exportPath.isDirectory())
        {
            movies = exportPath;
        }

        movies.mkdirs();

        return movies.getAbsoluteFile();
    }

    public static boolean canReplaceFramebuffer()
    {
        return frameCustom && BBSHudRendering.isExtracting();
    }

    public static int getFrameWidth()
    {
        return frameWidth;
    }

    public static int getFrameHeight()
    {
        return frameHeight;
    }

    public static long getFrameIndex()
    {
        return frameIndex;
    }

    public static void setCustomSize(boolean customSize)
    {
        setCustomSize(customSize, 0, 0);
    }

    public static void setCustomSize(boolean customSize, int w, int h)
    {
        if (!customSize)
        {
            pendingExportResolutionAction = null;
            pendingExportFrames = 0;
            holdingExportFrame = false;
        }

        int newWidth = !customSize ? 0 : w;
        int newHeight = !customSize ? 0 : h;

        if (BBSRendering.customSize == customSize && width == newWidth && height == newHeight)
        {
            return;
        }

        BBSRendering.customSize = customSize;

        width = newWidth;
        height = newHeight;

    }

    public static Texture getTexture()
    {
        if (texture == null)
        {
            texture = new Texture();
            texture.setFormat(TextureFormat.RGBA_U8);
            texture.setFilter(TextureFilter.NEAREST);
        }

        return texture;
    }

    public static void startTick()
    {
        capturedModelBlocks.clear();
    }

    public static void setup()
    {
        ClientLifecycleEvents.CLIENT_STOPPING.register((client) -> closePostProcessing());

        iris = FabricLoader.getInstance().isModLoaded("iris");
        sodium = FabricLoader.getInstance().isModLoaded("sodium");
        optifine = FabricLoader.getInstance().isModLoaded("optifabric");

        ModelBlockEntityUpdateCallback.EVENT.register((entity) ->
        {
            if (entity.getLevel().isClientSide())
            {
                capturedModelBlocks.add(entity);
            }
        });

        if (!iris)
        {
            return;
        }

        IrisUtils.setup();
    }

    public static int getWorldWidth(int original)
    {
        return customSize ? getVideoWidth() : original;
    }

    public static int getWorldHeight(int original)
    {
        return customSize ? getVideoHeight() : original;
    }

    public static void beginExtraction()
    {
        Window window = Minecraft.getInstance().getWindow();

        frameCustom = customSize;
        frameWidth = frameCustom ? getRenderWidth() : window.getWidth();
        frameHeight = frameCustom ? getRenderHeight() : window.getHeight();
        layers = List.of();
        BBSHudRendering.reset();

        if (Minecraft.getInstance().level != null)
        {
            getTexture().setSize(getVideoWidth(), getVideoHeight());
        }
    }

    public static void onWorldExtractEnd()
    {
        CameraClipContext context = getViewedClipContext();

        if (context == null || context.clips == null)
        {
            return;
        }

        boolean overlays = frameCustom || BBSModClient.getCameraController().getCurrent() instanceof PlayCameraController;

        layers = UIClipDataRenderer.extract(context, frameWidth, frameHeight, Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTexture().getFormat(), overlays);
    }

    public static void beginRender()
    {
        Minecraft mc = Minecraft.getInstance();

        frameIndex++;

        if (!frameCustom || !mc.gameRenderer.gameRenderState().shouldRenderLevel)
        {
            return;
        }

        WindowRenderState window = mc.gameRenderer.gameRenderState().windowRenderState;
        RenderTarget main = mc.gameRenderer.mainRenderTarget();

        windowWidth = window.width;
        windowHeight = window.height;

        if (main.width != windowWidth || main.height != windowHeight)
        {
            mc.gameRenderer.resize(windowWidth, windowHeight);
        }

        targetsActive = true;
        EXPORT_TARGETS.begin(main, frameWidth, frameHeight);
        EXPORT_TARGETS.begin(((GameRendererAccessor) mc.gameRenderer).bbs$getHudTarget(), frameWidth, frameHeight);
        EXPORT_TARGETS.begin(((WorldRendererAccessor) mc.levelRenderer).bbs$getOutlineTarget(), frameWidth, frameHeight);
        window.width = frameWidth;
        window.height = frameHeight;
    }

    public static void endRender()
    {
        EXPORT_TARGETS.restore();

        if (targetsActive)
        {
            WindowRenderState window = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState;

            window.width = windowWidth;
            window.height = windowHeight;
            targetsActive = false;
        }

        renderingWorld = false;
    }

    /* Rendering */

    private static void updateChunkCulling(Minecraft mc)
    {
        boolean suspend = BBSSettings.disableSmartCulling.get() && UIScreen.getCurrentMenu() instanceof UIDashboard;

        if (suspend && !chunkCullingSuspended)
        {
            lastChunkCulling = mc.smartCull;
            mc.smartCull = false;
            chunkCullingSuspended = true;
        }
        else if (!suspend && chunkCullingSuspended)
        {
            mc.smartCull = lastChunkCulling;
            chunkCullingSuspended = false;
        }
    }

    public static void onWorldExtractBegin()
    {
        Minecraft mc = Minecraft.getInstance();

        updateChunkCulling(mc);

        BBSModClient.getVideos().startFrame();
        BBSModClient.getFilms().startRenderFrame(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));

        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (menu != null)
        {
            menu.startRenderFrame(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        }

    }

    public static void onWorldRenderBegin()
    {
        DebugOverlay.startFrame();

        renderingWorld = true;
    }

    /**
     * The projection matrix carries the camera roll, so the vertical scale is the length of the Y row, not m11
     */
    public static void captureProjection(Matrix4fc projection)
    {
        float scale = (float) Math.sqrt(projection.m01() * projection.m01() + projection.m11() * projection.m11());

        if (Float.isFinite(scale) && scale > 0F)
        {
            tanHalfFov = 1F / scale;
        }
    }

    public static void onWorldRenderEnd()
    {
        renderingWorld = false;
    }

    public static void closePostProcessing()
    {
        POST_PROCESSING.close();
        BBSHudRendering.close();
        BBSGuiSurface.close();
        EXPORT_TARGETS.close();

        if (texture != null)
        {
            texture.delete();
            texture = null;
        }
    }

    private static CameraClipContext getViewedClipContext()
    {
        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (menu instanceof UIDashboard dashboard && dashboard.getPanels().panel instanceof UIFilmPanel panel)
        {
            return panel.getRunner().getContext();
        }

        if (BBSModClient.getCameraController().getCurrent() instanceof CameraWorkCameraController controller)
        {
            return controller.getContext();
        }

        List<BaseFilmController> controllers = BBSModClient.getFilms().getControllers();

        for (int i = controllers.size() - 1; i >= 0; i--)
        {
            BaseFilmController controller = controllers.get(i);

            if (controller instanceof FirstPersonFilmController firstPerson && controller.film.hasFirstPerson())
            {
                return firstPerson.getContext();
            }
        }

        return null;
    }

    public static void completeWorld()
    {
        Minecraft mc = Minecraft.getInstance();
        RenderTarget target = mc.gameRenderer.mainRenderTarget();

        for (UIClipDataRenderer.Layer layer : layers)
        {
            if (layer.passes().isEmpty())
            {
                BBSRenderContext.render(layer.commands(), RenderSystem.getDevice().createCommandEncoder(), target.getColorTextureView(), target.getDepthTextureView());
            }
            else
            {
                POST_PROCESSING.render(layer.passes(), target, BBSShaders.getFilmColorProgram(), BBSShaders.getFilmBloomProgram(), tanHalfFov);
            }
        }
        BBSHudRendering.render();

        Texture capture = getTexture();
        int scale = getRenderScale();

        if (scale > 1 && target.width == capture.width * scale && target.height == capture.height * scale)
        {
            POST_PROCESSING.downsample(target.getColorTextureView(), capture.getTextureView(), scale, BBSShaders.getFilmDownsampleProgram());
        }
        else
        {
            /* Sky passes use alpha for brightness, not transparency of the completed world. */
            Framebuffer.blitOpaque(target.getColorTextureView(), capture.getTextureView(), FilterMode.LINEAR);
        }

        if (BBSModClient.getVideoRecorder().isRecording() && canRecord)
        {
            BBSModClient.getVideoRecorder().recordFrame();
        }

        GpuTextureView world = target.getColorTextureView();
        boolean custom = targetsActive;

        endRender();

        if (custom)
        {
            Framebuffer.blit(world, target.getColorTextureView(), FilterMode.LINEAR);
        }

        if (pendingExportResolutionAction != null && --pendingExportFrames <= 0)
        {
            Runnable action = pendingExportResolutionAction;

            pendingExportResolutionAction = null;
            holdingExportFrame = false;
            mc.execute(action);
        }
    }

    public static void scheduleAfterNextExportFrame(Runnable action)
    {
        pendingExportResolutionAction = action;
        pendingExportFrames = 1;
        holdingExportFrame = false;
    }

    /**
     * Render one frozen moment the given number of times at the export size before running
     * the action, so accumulating shaders (path tracing, TAA) can settle on a screenshot the
     * way they do on a video's held frames. The world, the integrated server and the shader
     * clock stand still while it's held.
     */
    public static void scheduleAfterHeldExportFrame(int renders, Runnable action)
    {
        pendingExportResolutionAction = action;
        pendingExportFrames = renders;
        holdingExportFrame = true;
    }

    public static boolean isHoldingExportFrame()
    {
        return holdingExportFrame;
    }

    /**
     * The part of a video frame's time that passes at its given held render. Each frame is
     * rendered "held frames" times; with no shutter they all show one moment, so the first moves
     * time a whole frame on and the rest none. The shutter (degrees, as on a film camera) spreads
     * them over that part of the frame instead - each repeat moves shutter/held of it, the first
     * the rest - and a shader that accumulates the repeats averages them into motion blur.
     */
    public static float getHeldFrameShare(int heldFrame)
    {
        int heldFrames = BBSSettings.videoHeldFrames.get();
        float step = heldFrames > 1 ? BBSSettings.videoShutter.get() / 360F / heldFrames : 0F;

        return heldFrame == 0 ? 1F - step * (heldFrames - 1) : step;
    }

    public static void renderHud(GuiGraphicsExtractor drawContext, float tickDelta)
    {
        try (Batcher2D batcher2D = new Batcher2D(drawContext))
        {
            VideoRecorder videoRecorder = BBSModClient.getVideoRecorder();

            BBSModClient.getFilms().renderHud(batcher2D, tickDelta);

            if (BBSSettings.recordingOverlays.get() && UIScreen.getCurrentMenu() == null)
            {
                if (BBSModClient.isVideoExportDelayPending())
                {
                    int countdown = Math.max(0, (int) Math.ceil(BBSModClient.getVideoExportDelayRemainingMs() / 50D));

                    renderRecordingTimerOverlay(batcher2D, String.valueOf(countdown / 20F));
                }
                else if (videoRecorder.isRecording())
                {
                    int count = videoRecorder.getCounter();
                    String label = UIKeys.FILM_VIDEO_RECORDING.format(
                        count,
                        BBSModClient.getKeyRecordVideo().getTranslatedKeyMessage().getString()
                    ).get();

                    renderRecordingTimerOverlay(batcher2D, label);
                }
            }
        }
    }

    public static void renderRecordingTimerOverlay(Batcher2D batcher2D, String label)
    {
        renderRecordingTimerOverlay(batcher2D, label, 5, 5);
    }

    public static void renderRecordingTimerOverlay(Batcher2D batcher2D, String label, int x, int y)
    {
        int iconX = x + 16;

        batcher2D.icon(Icons.SPHERE, Colors.RED | Colors.A100, iconX, y, 1F, 0F);
        batcher2D.textCard(label, iconX + 3, y + 4, Colors.WHITE, Colors.A50);
    }

    public static void renderCoolStuff(BBSWorldRenderContext worldRenderContext)
    {
        if (Minecraft.getInstance().gui.screen() instanceof UIScreen screen)
        {
            screen.renderInWorld(worldRenderContext);
        }

        BBSModClient.getFilms().render(worldRenderContext);

        if (!isIrisShadowPass())
        {
            ReplayTrajectory.render(worldRenderContext);
        }
    }

    public static boolean isOptifinePresent()
    {
        return optifine;
    }

    public static boolean isIrisPresent()
    {
        return iris;
    }

    public static boolean isRenderingWorld()
    {
        return renderingWorld || BBSWorldRendering.isExtracting();
    }

    public static void renderOffscreen(Runnable render)
    {
        BBSTransparency.offscreen(() ->
        {
            if (iris)
            {
                IrisUtils.renderOffscreen(render);
            }
            else
            {
                render.run();
            }
        });
    }

    public static boolean isIrisWorldShadersEnabled()
    {
        return iris && IrisUtils.shouldOverrideShaders();
    }

    public static boolean isIrisShadersEnabled()
    {
        if (!iris)
        {
            return false;
        }

        return IrisUtils.isShaderPackEnabled();
    }

    public static boolean isIrisShadowPass()
    {
        if (!iris)
        {
            return false;
        }

        return IrisUtils.isShadowPass();
    }

    public static void trackTexture(Texture texture)
    {
        if (!iris)
        {
            return;
        }

        IrisUtils.trackTexture(texture);
    }

    public static float[] calculateTangents(float[] t, float[] v, float[] n, float[] u)
    {
        if (!iris)
        {
            return t;
        }

        return IrisUtils.calculateTangents(t, v, n, u);
    }

    public static float[] calculateTangents(float[] v, float[] n, float[] u)
    {
        if (!iris)
        {
            return v;
        }

        return IrisUtils.calculateTangents(v, n, u);
    }

    public static void addUniforms(List<CachedUniform> list, Map<String, ShaderCurves.ShaderVariable> variableMap)
    {
        if (!iris)
        {
            return;
        }

        IrisUtils.addUniforms(list, variableMap);
    }

    public static List<String> getShadersSliderOptions()
    {
        if (!iris)
        {
            return Collections.emptyList();
        }

        return IrisUtils.getSliderProperties();
    }

    public static Map<String, String> getShadersLanguageMap(String language)
    {
        if (!iris)
        {
            return Collections.emptyMap();
        }

        return IrisUtils.getShadersLanguageMap(language);
    }

    public static Map<String, String> getShadersRawLanguageMap(String language)
    {
        if (!iris)
        {
            return Collections.emptyMap();
        }

        return IrisUtils.getShadersRawLanguageMap(language);
    }

    public static ShaderMenu buildShaderMenu()
    {
        if (!iris)
        {
            return null;
        }

        return IrisUtils.buildShaderMenu();
    }

    /* Curves */

    private static Double getCurveValue(String key)
    {
        if (!Minecraft.getInstance().isSameThread())
        {
            return null;
        }

        if (BBSModClient.getCameraController().getCurrent() instanceof CameraWorkCameraController controller)
        {
            Map<String, Double> values = CurveClip.getValues(controller.getContext());
            Double v = values != null ? values.get(key) : null;

            if (v != null)
            {
                return v;
            }
        }

        for (BaseFilmController controller : BBSModClient.getFilms().getControllers())
        {
            if (controller instanceof WorldFilmController worldFilm)
            {
                Map<String, Double> values = CurveClip.getValues(worldFilm.getContext());
                Double v = values != null ? values.get(key) : null;

                if (v != null)
                {
                    return v;
                }
            }
        }

        return null;
    }

    private static Integer getCurveColorValue(String key)
    {
        if (!Minecraft.getInstance().isSameThread())
        {
            return null;
        }

        if (BBSModClient.getCameraController().getCurrent() instanceof CameraWorkCameraController controller)
        {
            Map<String, Integer> values = CurveClip.getColorValues(controller.getContext());
            Integer v = values != null ? values.get(key) : null;

            if (v != null)
            {
                return v;
            }
        }

        for (BaseFilmController controller : BBSModClient.getFilms().getControllers())
        {
            if (controller instanceof WorldFilmController worldFilm)
            {
                Map<String, Integer> values = CurveClip.getColorValues(worldFilm.getContext());
                Integer v = values != null ? values.get(key) : null;

                if (v != null)
                {
                    return v;
                }
            }
        }

        return null;
    }

    public static Long getTimeOfDay()
    {
        Double v = getCurveValue(ShaderCurves.SUN_ROTATION);

        return v == null ? null : (long) (v * 1000L);
    }

    public static float getSunHorizontalRotation()
    {
        Double rotation = getCurveValue(ShaderCurves.SUN_HORIZONTAL_ROTATION);

        return rotation == null ? 0F : rotation.floatValue();
    }

    public static Double getBrightness()
    {
        return getCurveValue(ShaderCurves.BRIGHTNESS);
    }

    public static Double getWeather()
    {
        Double v = getCurveValue(ShaderCurves.WEATHER);

        if (v == null)
        {
            return null;
        }

        /* By default Minecraft uses 0..2, higher values
         * causes huge lag spikes, if not total game freeze */
        return MathUtils.clamp(v, -2, 2);
    }

    public static Integer getChromaSkyColorArgb()
    {
        return getCurveColorValue(CurveClip.CHROMA_SKY_COLOR);
    }

    public static Function<VertexConsumer, VertexConsumer> getColorConsumer(Color color)
    {
        if (sodium)
        {
            return (b) -> SodiumUtils.createVertexBuffer(b, color);
        }

        return (b) -> new RecolorVertexConsumer(b, color);
    }
}
