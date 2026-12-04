package mchorse.bbs_mod.client;

import mchorse.bbs_mod.client.WorldCamera;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.DepthState;
import mchorse.bbs_mod.graphics.LegacyRenderState;
import mchorse.bbs_mod.graphics.RenderStates;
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
import mchorse.bbs_mod.utils.optifine.OptifineUtils;
import mchorse.bbs_mod.utils.optifine.ShaderCurves;
import mchorse.bbs_mod.utils.optifine.ShaderMenu;
import mchorse.bbs_mod.client.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.shader.Framebuffer;
import mchorse.bbs_mod.graphics.DrawContext;
import mchorse.bbs_mod.graphics.vertex.VertexConsumer;
import mchorse.bbs_mod.graphics.window.GameWindow;
import mchorse.bbs_mod.graphics.MatrixStack;
import mchorse.bbs_mod.utils.VanillaAccess;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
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
     * Model blocks that ticked during the last completed client tick. It is
     * double buffered with {@link #tickedModelBlocks}, because 1.12.2 handles
     * GUI input in the middle of the client tick, before tile entities update
     */
    public static final Set<ModelBlockEntity> capturedModelBlocks = new HashSet<>();
    private static final Set<ModelBlockEntity> tickedModelBlocks = new HashSet<>();

    /** The world moved on to a new video frame: the first of its held renders */
    public static boolean canRender;

    /** The last of a video frame's held renders, the one the recording takes */
    public static boolean canRecord;

    public static boolean renderingWorld;
    public static int lastAction;

    private static boolean customSize;
    private static boolean exporting;
    private static boolean optifine;

    private static int windowWidth;
    private static int windowHeight;
    private static boolean replacedDisplaySize;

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
        tickedModelBlocks.clear();
    }

    public static void endTick(Minecraft mc)
    {
        if (mc.world == null || !mc.isGamePaused())
        {
            capturedModelBlocks.clear();
            capturedModelBlocks.addAll(tickedModelBlocks);
        }
    }

    public static void setup()
    {
        optifine = OptifineUtils.isPresent();

        ModelBlockEntityUpdateCallback.EVENT.register((entity) ->
        {
            if (entity.getWorld().isRemote)
            {
                tickedModelBlocks.add(entity);
            }
        });


    }

    /* Framebuffers */

    public static Framebuffer getFramebuffer()
    {
        return framebuffer;
    }

    public static void setupFramebuffer()
    {
        GameWindow window = GameWindow.get();

        framebuffer = new Framebuffer(window.getFramebufferWidth(), window.getFramebufferHeight(), true);
    }

    public static void resizeExtraFramebuffers()
    {
        Minecraft mc = Minecraft.getMinecraft();

        resizeFramebuffer(VanillaAccess.getOutlineFramebuffer(mc.renderGlobal));
    }

    public static void resizeFramebuffer(Framebuffer framebuffer)
    {
        if (framebuffer == null)
        {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        int w = GameWindow.get().getFramebufferWidth();
        int h = GameWindow.get().getFramebufferHeight();

        if (framebuffer.framebufferTextureWidth == w && framebuffer.framebufferTextureHeight == h)
        {
            return;
        }

        framebuffer.createBindFramebuffer(w, h);
    }

    public static void toggleFramebuffer(boolean toggleFramebuffer)
    {
        if (toggleFramebuffer == BBSRendering.toggleFramebuffer)
        {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        GameWindow window = GameWindow.get();

        BBSRendering.toggleFramebuffer = toggleFramebuffer;

        if (toggleFramebuffer)
        {
            int w = GameWindow.get().getFramebufferWidth();
            int h = GameWindow.get().getFramebufferHeight();

            resizeExtraFramebuffers();

            if (framebuffer.framebufferTextureWidth != w || framebuffer.framebufferTextureHeight != h)
            {
                framebuffer.createBindFramebuffer(w, h);
            }

            clientFramebuffer = mc.getFramebuffer();

            reassignFramebuffer(framebuffer);

            framebuffer.bindFramebuffer(true);
        }
        else
        {
            int drawW = window.getFramebufferWidth();
            int drawH = window.getFramebufferHeight();
            reassignFramebuffer(clientFramebuffer);

            mc.getFramebuffer().bindFramebuffer(true);

            if (width != 0)
            {
                UIBaseMenu currentMenu = UIScreen.getCurrentMenu();
                boolean filmPanelShowing = currentMenu instanceof UIDashboard dashboard
                    && dashboard.getPanels().panel instanceof UIFilmPanel;

                if (!filmPanelShowing)
                {
                    framebuffer.framebufferRender(drawW, drawH);
                }
            }
        }
    }

    private static void reassignFramebuffer(Framebuffer framebuffer)
    {
        VanillaAccess.setFramebuffer(Minecraft.getMinecraft(), framebuffer);
    }

    /* Rendering */

    private static void updateChunkCulling(Minecraft mc)
    {
        boolean suspend = BBSSettings.disableSmartCulling.get() && UIScreen.getCurrentMenu() instanceof UIDashboard;

        if (suspend && !chunkCullingSuspended)
        {
            lastChunkCulling = mc.renderChunksMany;
            mc.renderChunksMany = false;
            chunkCullingSuspended = true;
        }
        else if (!suspend && chunkCullingSuspended)
        {
            mc.renderChunksMany = lastChunkCulling;
            chunkCullingSuspended = false;
        }
    }

    public static void onWorldRenderBegin()
    {
        Minecraft mc = Minecraft.getMinecraft();

        updateChunkCulling(mc);

        BBSModClient.getVideos().startFrame();
        BBSModClient.getFilms().startRenderFrame(mc.getRenderPartialTicks());

        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (menu != null)
        {
            menu.startRenderFrame(mc.getRenderPartialTicks());
        }

        DebugOverlay.startFrame();

        renderingWorld = true;
        postProcessingPending = true;

        if (customSize)
        {
            toggleFramebuffer(true);
            windowWidth = mc.displayWidth;
            windowHeight = mc.displayHeight;
            mc.displayWidth = getRenderWidth();
            mc.displayHeight = getRenderHeight();
            replacedDisplaySize = true;
        }

        pendingCaptureFramebuffer = mc.getFramebuffer();
    }

    /**
     * The projection matrix carries the camera roll, so the vertical scale is the length of the Y row, not m11
     */
    public static void captureProjection(Matrix4f projection)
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

        if (replacedDisplaySize)
        {
            Minecraft mc = Minecraft.getMinecraft();

            mc.displayWidth = windowWidth;
            mc.displayHeight = windowHeight;
            replacedDisplaySize = false;
        }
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

    private static Batcher2D getOverlayBatcher(Minecraft mc)
    {
        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (customSize && menu instanceof UIDashboard dashboard && dashboard.getPanels().panel instanceof UIFilmPanel)
        {
            return menu.context.batcher;
        }

        if (BBSModClient.getCameraController().getCurrent() instanceof PlayCameraController)
        {
            return new Batcher2D(new DrawContext(mc));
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

        Minecraft mc = Minecraft.getMinecraft();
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

        int scale = source.framebufferTextureWidth / targetWidth;
        boolean supersampled = getRenderScale() > 1
            && source.framebufferTextureWidth == targetWidth * scale
            && source.framebufferTextureHeight == targetHeight * scale;
        ShaderProgram downsample = supersampled ? BBSShaders.getFilmDownsampleProgram() : null;

        if (downsample != null)
        {
            POST_PROCESSING.downsample(source.framebufferTexture, exportFramebuffer, scale, downsample);
        }
        else
        {
            mchorse.bbs_mod.graphics.Framebuffer.blit(source.framebufferObject, exportFramebuffer.id, source.framebufferTextureWidth, source.framebufferTextureHeight, targetWidth, targetHeight);
        }

        VideoRecorder recorder = BBSModClient.getVideoRecorder();

        if (recorder != null && recorder.isRecording() && canRecord)
        {
            recorder.recordFrame();
        }

        toggleFramebuffer(false);

        if (pendingExportResolutionAction != null && --pendingExportFrames <= 0)
        {
            Runnable action = pendingExportResolutionAction;

            pendingExportResolutionAction = null;
            holdingExportFrame = false;
            Minecraft.getMinecraft().addScheduledTask(action);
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

    public static void renderWorldForms(float transition)
    {
        Minecraft client = Minecraft.getMinecraft();
        Entity view = client.getRenderViewEntity();

        if (view == null)
        {
            return;
        }

        MatrixStack stack = new MatrixStack();
        Vec3d camera = WorldCamera.get().getPos();
        double x = view.lastTickPosX + (view.posX - view.lastTickPosX) * transition;
        double y = view.lastTickPosY + (view.posY - view.lastTickPosY) * transition;
        double z = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * transition;
        Object program = isWorldShadersEnabled() ? OptifineUtils.get("activeProgram") : null;

        /* The normal matrix stays without the camera rotation, because shader light
         * directions are in world space, same as for entity and block entity renderers */
        stack.peek().getPositionMatrix().set(RenderSystem.getModelViewMatrix()).translate((float) (camera.x - x), (float) (camera.y - y), (float) (camera.z - z));
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();

        try (LegacyRenderState state = new LegacyRenderState())
        {
            /* RenderGlobal.renderEntities() leaves the damaged blocks blend (DST_COLOR, SRC_COLOR) enabled */
            RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();

            if (program != null)
            {
                OptifineUtils.useProgram(OptifineUtils.get("ProgramEntities"));
            }

            BBSModClient.renderAfterEntities(new WorldRenderContext(stack, transition));
        }
        finally
        {
            if (program != null)
            {
                OptifineUtils.useProgram(program);
            }

            GlStateManager.popMatrix();
        }
    }

    public static void renderHud(DrawContext drawContext, float tickDelta)
    {
        try (DepthState depth = new DepthState())
        {
            RenderStates.depthAlways();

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
                    String label = UIKeys.FILM_VIDEO_RECORDING.format(count, BBSModClient.getKeyRecordVideo().getDisplayName()).get();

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

    public static void renderCoolStuff(WorldRenderContext worldRenderContext)
    {
        if (Minecraft.getMinecraft().currentScreen instanceof UIScreen screen)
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

    public static boolean isRenderingWorld()
    {
        return renderingWorld;
    }

    public static void renderOffscreen(Runnable render)
    {
        if (optifine)
        {
            OptifineUtils.renderOffscreen(render);
        }
        else
        {
            render.run();
        }
    }

    public static boolean isWorldShadersEnabled()
    {
        return optifine && renderingWorld && OptifineUtils.shouldOverrideShaders();
    }

    public static boolean isShaderPackEnabled()
    {
        if (!optifine)
        {
            return false;
        }

        return OptifineUtils.isShaderPackEnabled();
    }

    public static boolean isShadowPass()
    {
        if (!optifine)
        {
            return false;
        }

        return OptifineUtils.isShadowPass();
    }

    public static void trackTexture(Texture texture)
    {
        if (!optifine)
        {
            return;
        }

        OptifineUtils.trackTexture(texture);
    }

    public static float[] calculateTangents(float[] t, float[] v, float[] n, float[] u)
    {
        if (!optifine)
        {
            return t;
        }

        return OptifineUtils.calculateTangents(t, v, n, u);
    }

    public static float[] calculateTangents(float[] v, float[] n, float[] u)
    {
        if (!optifine)
        {
            return v;
        }

        return OptifineUtils.calculateTangents(v, n, u);
    }

    public static List<String> getShadersSliderOptions()
    {
        if (!optifine)
        {
            return Collections.emptyList();
        }

        return OptifineUtils.getSliderProperties();
    }

    public static Map<String, String> getShadersLanguageMap(String language)
    {
        if (!optifine)
        {
            return Collections.emptyMap();
        }

        return OptifineUtils.getShadersLanguageMap(language);
    }

    public static Map<String, String> getShadersRawLanguageMap(String language)
    {
        if (!optifine)
        {
            return Collections.emptyMap();
        }

        return OptifineUtils.getShadersRawLanguageMap(language);
    }

    public static ShaderMenu buildShaderMenu()
    {
        if (!optifine)
        {
            return null;
        }

        return OptifineUtils.buildShaderMenu();
    }

    /* Curves */

    private static Double getCurveValue(String key)
    {
        if (!Minecraft.getMinecraft().isCallingFromMinecraftThread())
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
        if (!Minecraft.getMinecraft().isCallingFromMinecraftThread())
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
        RecolorVertexConsumer.newColor = color;

        return (b) -> new RecolorVertexConsumer(b, color);
    }
}
