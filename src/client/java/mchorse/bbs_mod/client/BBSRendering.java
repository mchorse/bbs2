package mchorse.bbs_mod.client;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import mchorse.bbs_mod.graphics.InverseView;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.misc.CurveClip;
import mchorse.bbs_mod.camera.clips.misc.Filter;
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
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.impl.client.rendering.WorldRenderContextImpl;
import net.fabricmc.loader.api.FabricLoader;
import net.irisshaders.iris.uniforms.custom.cached.CachedUniform;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.WindowFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;

import java.io.File;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

public class BBSRendering
{
    private static final FilmPostProcessingRenderer POST_PROCESSING = new FilmPostProcessingRenderer();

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

    public static final Matrix4f camera = new Matrix4f();

    private static boolean customSize;
    private static boolean exporting;
    private static boolean iris;
    private static boolean sodium;
    private static boolean optifine;

    private static int width;
    private static int height;

    private static boolean chunkCullingSuspended;
    private static boolean lastChunkCulling;

    private static boolean toggleFramebuffer;
    private static Framebuffer framebuffer;
    private static Framebuffer clientFramebuffer;
    private static Framebuffer pendingCaptureFramebuffer;
    private static Texture texture;
    private static mchorse.bbs_mod.graphics.Framebuffer /* NECESSARY */ exportFramebuffer;

    private static Runnable pendingExportResolutionAction;
    private static int pendingExportFrames;
    private static volatile boolean holdingExportFrame;
    private static boolean postProcessingPending;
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

        int largest = (int) (Math.max(getVideoWidth(), getVideoHeight()) * BBSModClient.getOriginalFramebufferScale());
        int limit = Math.max(1, RenderSystem.maxSupportedTextureSize() / Math.max(1, largest));

        return MathUtils.clamp(BBSSettings.videoRenderScale.get(), 1, limit);
    }

    public static int getRenderWidth()
    {
        return (int) (getVideoWidth() * BBSModClient.getOriginalFramebufferScale()) * getRenderScale();
    }

    public static int getRenderHeight()
    {
        return (int) (getVideoHeight() * BBSModClient.getOriginalFramebufferScale()) * getRenderScale();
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
        return customSize && renderingWorld;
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

        if (!customSize)
        {
            resizeExtraFramebuffers();
        }
    }

    public static Texture getTexture()
    {
        if (texture == null)
        {
            texture = new Texture();
            texture.setFormat(TextureFormat.RGB_U8);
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
        WorldRenderEvents.START.register(BBSRendering::captureProjection);
        WorldRenderEvents.LAST.register(BaseFilmController::renderLate);

        iris = FabricLoader.getInstance().isModLoaded("iris");
        sodium = FabricLoader.getInstance().isModLoaded("sodium");
        optifine = FabricLoader.getInstance().isModLoaded("optifabric");

        ModelBlockEntityUpdateCallback.EVENT.register((entity) ->
        {
            if (entity.getWorld().isClient())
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

    /* Framebuffers */

    public static Framebuffer getFramebuffer()
    {
        return framebuffer;
    }

    public static void setupFramebuffer()
    {
        Window window = MinecraftClient.getInstance().getWindow();

        framebuffer = new WindowFramebuffer(window.getFramebufferWidth(), window.getFramebufferHeight());
    }

    public static void resizeExtraFramebuffers()
    {
        Set<Framebuffer> buffers = new HashSet<>();
        MinecraftClient mc = MinecraftClient.getInstance();

        buffers.add(mc.worldRenderer.getEntityOutlinesFramebuffer());
        buffers.add(mc.worldRenderer.getTranslucentFramebuffer());
        buffers.add(mc.worldRenderer.getEntityFramebuffer());
        buffers.add(mc.worldRenderer.getParticlesFramebuffer());
        buffers.add(mc.worldRenderer.getWeatherFramebuffer());
        buffers.add(mc.worldRenderer.getCloudsFramebuffer());

        for (Framebuffer buffer : buffers)
        {
            resizeFramebuffer(buffer);
        }
    }

    public static void resizeFramebuffer(Framebuffer framebuffer)
    {
        if (framebuffer == null)
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        int w = mc.getWindow().getFramebufferWidth();
        int h = mc.getWindow().getFramebufferHeight();

        if (framebuffer.textureWidth == w && framebuffer.textureHeight == h)
        {
            return;
        }

        framebuffer.resize(w, h, MinecraftClient.IS_SYSTEM_MAC);
    }

    public static void toggleFramebuffer(boolean toggleFramebuffer)
    {
        if (toggleFramebuffer == BBSRendering.toggleFramebuffer)
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        Window window = mc.getWindow();

        BBSRendering.toggleFramebuffer = toggleFramebuffer;

        if (toggleFramebuffer)
        {
            int w = mc.getWindow().getFramebufferWidth();
            int h = mc.getWindow().getFramebufferHeight();

            resizeExtraFramebuffers();

            if (framebuffer.textureWidth != w || framebuffer.textureHeight != h)
            {
                framebuffer.resize(w, h, MinecraftClient.IS_SYSTEM_MAC);
            }

            clientFramebuffer = mc.getFramebuffer();

            reassignFramebuffer(framebuffer);

            framebuffer.beginWrite(true);
        }
        else
        {
            int drawW = window.getFramebufferWidth();
            int drawH = window.getFramebufferHeight();
            reassignFramebuffer(clientFramebuffer);

            mc.getFramebuffer().beginWrite(true);

            if (width != 0)
            {
                UIBaseMenu currentMenu = UIScreen.getCurrentMenu();
                boolean filmPanelShowing = currentMenu instanceof UIDashboard dashboard
                    && dashboard.getPanels().panel instanceof UIFilmPanel;

                if (!filmPanelShowing)
                {
                    /* Framebuffer.draw() replaces the projection matrix, which clips the screens drawn after it */
                    Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
                    VertexSorter sorting = RenderSystem.getVertexSorting();

                    framebuffer.draw(drawW, drawH);
                    RenderSystem.setProjectionMatrix(projection, sorting);
                }
            }
        }
    }

    private static void reassignFramebuffer(Framebuffer framebuffer)
    {
        MinecraftClient.getInstance().framebuffer = framebuffer;
    }

    /* Rendering */

    private static void updateChunkCulling(MinecraftClient mc)
    {
        boolean suspend = BBSSettings.disableSmartCulling.get() && UIScreen.getCurrentMenu() instanceof UIDashboard;

        if (suspend && !chunkCullingSuspended)
        {
            lastChunkCulling = mc.chunkCullingEnabled;
            mc.chunkCullingEnabled = false;
            chunkCullingSuspended = true;
        }
        else if (!suspend && chunkCullingSuspended)
        {
            mc.chunkCullingEnabled = lastChunkCulling;
            chunkCullingSuspended = false;
        }
    }

    public static void onWorldRenderBegin()
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        updateChunkCulling(mc);

        BBSModClient.getVideos().startFrame();
        BBSModClient.getFilms().startRenderFrame(mc.getRenderTickCounter().getTickDelta(false));

        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (menu != null)
        {
            menu.startRenderFrame(mc.getRenderTickCounter().getTickDelta(false));
        }

        DebugOverlay.startFrame();

        renderingWorld = true;
        postProcessingPending = true;

        if (customSize)
        {
            toggleFramebuffer(true);
        }

        pendingCaptureFramebuffer = mc.getFramebuffer();
    }

    /**
     * The projection matrix carries the camera roll, so the vertical scale is the length of the Y row, not m11
     */
    private static void captureProjection(WorldRenderContext context)
    {
        Matrix4f projection = context.projectionMatrix();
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

    private static Batcher2D getOverlayBatcher(MinecraftClient mc)
    {
        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (customSize && menu instanceof UIDashboard dashboard && dashboard.getPanels().panel instanceof UIFilmPanel)
        {
            return menu.context.batcher;
        }

        if (BBSModClient.getCameraController().getCurrent() instanceof PlayCameraController)
        {
            return new Batcher2D(new DrawContext(mc, mc.getBufferBuilders().getEntityVertexConsumers()));
        }

        return null;
    }

    public static void onRenderPostProcessing()
    {
        if (!postProcessingPending)
        {
            return;
        }

        postProcessingPending = false;

        MinecraftClient mc = MinecraftClient.getInstance();
        CameraClipContext context = getViewedClipContext();

        if (context == null || context.clips == null)
        {
            return;
        }

        Consumer<List<Filter.Pass>> postProcessing = (passes) -> POST_PROCESSING.render(passes, mc.getFramebuffer(), BBSShaders.getFilmColorProgram(), BBSShaders.getFilmBloomProgram(), tanHalfFov);
        Batcher2D batcher = getOverlayBatcher(mc);

        if (batcher == null)
        {
            UIClipDataRenderer.renderFilters(context, postProcessing);
        }
        else
        {
            UIClipDataRenderer.renderData(batcher.getContext().getMatrices(), batcher, context, postProcessing);
        }
    }

    public static void onRenderBeforeScreen()
    {
        Framebuffer source = pendingCaptureFramebuffer;

        if (source == null)
        {
            return;
        }

        pendingCaptureFramebuffer = null;

        Texture texture = getTexture();
        int targetWidth = getVideoWidth();
        int targetHeight = getVideoHeight();

        if (texture.width != targetWidth || texture.height != targetHeight)
        {
            texture.bind();
            texture.setSize(targetWidth, targetHeight);
            texture.unbind();
        }

        if (exportFramebuffer == null)
        {
            exportFramebuffer = new mchorse.bbs_mod.graphics.Framebuffer();
            exportFramebuffer.attach(texture);
            exportFramebuffer.unbind();
        }

        int scale = source.textureWidth / targetWidth;
        boolean supersampled = getRenderScale() > 1
            && source.textureWidth == targetWidth * scale
            && source.textureHeight == targetHeight * scale;
        ShaderProgram downsample = supersampled ? BBSShaders.getFilmDownsampleProgram() : null;

        if (downsample != null)
        {
            POST_PROCESSING.downsample(source.getColorAttachment(), exportFramebuffer, scale, downsample);
        }
        else
        {
            mchorse.bbs_mod.graphics.Framebuffer.blit(source.fbo, exportFramebuffer.id, source.textureWidth, source.textureHeight, targetWidth, targetHeight);
        }

        if (BBSModClient.getVideoRecorder().isRecording() && canRecord)
        {
            BBSModClient.getVideoRecorder().recordFrame();
        }

        toggleFramebuffer(false);

        if (pendingExportResolutionAction != null && --pendingExportFrames <= 0)
        {
            Runnable action = pendingExportResolutionAction;

            pendingExportResolutionAction = null;
            holdingExportFrame = false;
            MinecraftClient.getInstance().execute(action);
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

    public static void onRenderChunkLayer(Matrix4f positionMatrix)
    {
        WorldRenderContextImpl worldRenderContext = new WorldRenderContextImpl();
        MinecraftClient mc = MinecraftClient.getInstance();

        worldRenderContext.prepare(
            mc.worldRenderer, mc.getRenderTickCounter(), false,
            mc.gameRenderer.getCamera(), mc.gameRenderer, mc.gameRenderer.getLightmapTextureManager(),
            RenderSystem.getProjectionMatrix(), positionMatrix, mc.getBufferBuilders().getEntityVertexConsumers(), mc.getProfiler(), false, mc.world
        );

        if (isIrisShadersEnabled())
        {
            renderCoolStuff(worldRenderContext);
        }
    }

    public static void renderHud(DrawContext drawContext, float tickDelta)
    {
        Batcher2D batcher2D = new Batcher2D(drawContext);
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
                    BBSModClient.getKeyRecordVideo().getBoundKeyLocalizedText().getString()
                ).get();

                renderRecordingTimerOverlay(batcher2D, label);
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

    public static void renderCoolStuff(WorldRenderContext worldRenderContext)
    {
        /* 1.21's Fabric no longer threads a matrix stack through the world render
         * context (it carries a position matrix instead), so rebuild one from the
         * view matrix for forms and gizmos that still render against a stack. */
        if (worldRenderContext.matrixStack() == null && worldRenderContext instanceof WorldRenderContextImpl impl)
        {
            MatrixStack matrices = new MatrixStack();

            matrices.multiplyPositionMatrix(worldRenderContext.positionMatrix());
            impl.setMatrixStack(matrices);
        }

        /* Feed the world camera orientation into the holder that replaced
         * RenderSystem's inverse view rotation matrix (removed in 1.21.1), so
         * billboards and particles keep facing the camera in world space. */
        InverseView.set(new Matrix3f().rotation(worldRenderContext.camera().getRotation()));

        if (MinecraftClient.getInstance().currentScreen instanceof UIScreen screen)
        {
            screen.renderInWorld(worldRenderContext);
        }

        BBSModClient.getFilms().render(worldRenderContext);

        ReplayTrajectory.render(worldRenderContext);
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
        return renderingWorld;
    }

    public static void renderOffscreen(Runnable render)
    {
        if (iris)
        {
            IrisUtils.renderOffscreen(render);
        }
        else
        {
            render.run();
        }
    }

    public static boolean isIrisWorldShadersEnabled()
    {
        return iris && renderingWorld && IrisUtils.shouldOverrideShaders();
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

    public static int getIrisSpecularTexture(int albedo)
    {
        if (!iris)
        {
            return 0;
        }

        return IrisUtils.getSpecularTexture(albedo);
    }

    public static void setFramebufferSpecular(Texture albedo, int specular)
    {
        if (!iris)
        {
            return;
        }

        IrisUtils.setFramebufferSpecular(albedo, specular);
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
        if (!MinecraftClient.getInstance().isOnThread())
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
        if (!MinecraftClient.getInstance().isOnThread())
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
