package mchorse.bbs_mod.ui.film;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.math.Axis;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.AudioRenderer;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.controller.RunnerCameraController;
import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.events.register.RegisterFilmPreviewOverlaysEvent;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.Films;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.ui.UISettingsOverlayPanel;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.controller.UIFilmController;
import mchorse.bbs_mod.ui.film.controller.UIMotionPathContextMenu;
import mchorse.bbs_mod.ui.film.controller.UIOnionSkinContextMenu;
import mchorse.bbs_mod.ui.film.utils.UICameraUtils;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.context.UISearchListContextMenu;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageFolderOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.utility.UIFFMpegOverlayPanel;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyCodes;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.FFMpegUtils;
import mchorse.bbs_mod.utils.ScreenshotRecorder;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.iris.IrisUtils;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.client.Minecraft;
import org.joml.Vector2i;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class UIFilmPreview extends UIElement
{
    private List<AudioClip> clips = new ArrayList<>();
    private UIFilmPanel panel;
    private UIPlacementGizmo placementGizmo;
    private UIScrollView iconBar;

    public UIElement icons;

    public UIIcon onionSkin;
    public UIIcon motionPath;
    public UIIcon plause;
    public UIIcon teleport;
    public UIIcon flight;
    public UIIcon control;
    public UIIcon perspective;
    public UIIcon recordReplay;
    public UIIcon autoKey;
    public UIIcon multiEdit;
    public UIIcon recordVideo;
    public UIIcon shaders;

    public UIFilmPreview(UIFilmPanel filmPanel)
    {
        this.panel = filmPanel;
        this.placementGizmo = new UIPlacementGizmo(filmPanel);

        this.icons = UI.row(0, 0);
        this.icons.row().resize();
        this.iconBar = new UIScrollView(ScrollDirection.HORIZONTAL);
        this.iconBar.relative(this).x(0.5F).y(1F).anchor(0.5F, 1F).column(0).scroll();
        this.iconBar.scroll.cancelScrolling().noScrollbar();
        this.iconBar.add(this.icons);

        /* Preview buttons */
        this.onionSkin = new UIIcon(Icons.ONION_SKIN, (b) -> this.openOnionSkin());
        this.onionSkin.tooltip(UIKeys.FILM_CONTROLLER_ONION_SKIN_TITLE);
        this.onionSkin.highlight(() -> this.panel.getController().getOnionSkin().enabled.get() ? Direction.BOTTOM : null);
        this.motionPath = new UIIcon(Icons.CURVES, (b) -> this.openMotionPath());
        this.motionPath.tooltip(UIKeys.FILM_CONTROLLER_MOTION_PATH_TITLE);
        this.motionPath.highlight(() -> this.panel.getController().getMotionPath().enabled.get() ? Direction.BOTTOM : null);
        this.plause = new UIIcon(() -> this.panel.isRunning() ? Icons.PAUSE : Icons.PLAY, (b) -> this.panel.togglePlayback());
        this.plause.tooltip(UIKeys.CAMERA_EDITOR_KEYS_EDITOR_PLAUSE);
        this.plause.context((menu) ->
        {
            menu.action(Icons.PLAY, UIKeys.CAMERA_EDITOR_KEYS_EDITOR_PLAY_FILM, () ->
            {
                if (!this.panel.checkShowNoCamera())
                {
                    this.panel.dashboard.closeThisMenu();

                    Films.playFilm(this.panel.getData().getId(), true);
                }
            });

            menu.action(Icons.PAUSE, UIKeys.CAMERA_EDITOR_KEYS_EDITOR_FREEZE_PAUSED, !this.panel.getController().isPaused(), () ->
            {
                this.panel.getController().setPaused(!this.panel.getController().isPaused());
            });

            Films films = BBSModClient.getFilms();
            Film film = this.panel.getData();

            if (film != null)
            {
                menu.action(Icons.SNOWFLAKE, UIKeys.CAMERA_EDITOR_KEYS_EDITOR_FREEZE_IN_WORLD, films.isFrozen(film.getId()), () -> films.toggleFrozen(film, this.panel.getCursor()));
            }
        });
        this.teleport = new UIIcon(Icons.MOVE_TO, (b) -> this.panel.teleportToCamera());
        this.teleport.tooltip(UIKeys.FILM_TELEPORT_TITLE);
        this.teleport.context((menu) ->
        {
            menu.action(Icons.MOVE_TO, UIKeys.FILM_TELEPORT_CONTEXT_PLAYER, this.panel.playerToCamera, () -> this.panel.setPlayerToCamera(!this.panel.playerToCamera));
            menu.action(Icons.COPY, UIKeys.CAMERA_PANELS_CONTEXT_COPY_POSITION, () ->
            {
                Position current = new Position(this.panel.getCamera());

                Map<String, Double> map = new LinkedHashMap<>();

                UICameraUtils.copyPoint(map, current.point);
                UICameraUtils.copyAngle(map, current.angle);

                Window.setClipboard(UICameraUtils.mapToString(map));
            });

            Map<String, Double> map = UICameraUtils.stringToMap(Window.getClipboard());

            if (!map.isEmpty())
            {
                menu.action(Icons.PASTE, UIKeys.CAMERA_PANELS_CONTEXT_PASTE_POSITION, () ->
                {
                    Position position = new Position();
                    Point point = UICameraUtils.createPoint(map);
                    Angle angle = UICameraUtils.createAngle(map);

                    if (point != null && angle != null)
                    {
                        position.point.set(point);
                        position.angle.set(angle);
                    }

                    this.panel.cameraEditor.editClip(position);
                });
            }
        });
        this.flight = new UIIcon(Icons.PLANE, (b) -> this.panel.toggleFlight());
        this.flight.tooltip(UIKeys.CAMERA_EDITOR_KEYS_MODES_FLIGHT);
        this.flight.highlight(() -> this.panel.isFlying() ? Direction.BOTTOM : null);
        this.control = new UIIcon(Icons.POSE, (b) -> this.panel.getController().toggleControl());
        this.control.tooltip(UIKeys.FILM_CONTROLLER_KEYS_TOGGLE_CONTROL);
        this.control.highlight(() -> this.panel.getController().isControlling() ? Direction.BOTTOM : null);
        this.perspective = new UIIcon(this.panel.getController()::getOrbitModeIcon, (b) -> this.panel.getController().toggleOrbitMode());
        this.perspective.tooltip(UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE);
        this.perspective.context((menu) ->
        {
            UIFilmController controller = this.panel.getController();

            if (controller.getPovMode() == UIFilmController.CAMERA_MODE_ORBIT)
            {
                menu.action(Icons.MOVE_TO, UIKeys.FILM_REPLAY_ORBIT_TELEPORT_TO_RECORDING, controller::teleportOrbitPivotToReplay);
                menu.action(Icons.LINK, UIKeys.FILM_CONTROLLER_KEYS_ATTACH_ORBIT, controller.orbit.isAttached(), controller::toggleOrbitAttachment);
            }
        });
        this.recordReplay = new UIIcon(Icons.SPHERE, (b) -> this.panel.getController().pickRecording());
        this.recordReplay.tooltip(UIKeys.FILM_REPLAY_RECORD);
        this.recordReplay.highlight(() -> this.panel.getController().isRecording() ? Direction.BOTTOM : null);
        this.autoKey = new UIIcon(Icons.DIAMOND, (b) -> this.panel.toggleAutoKey());
        this.autoKey.tooltip(UIKeys.FILM_CONTROLLER_AUTO_KEY);
        this.autoKey.highlight(() -> this.panel.isAutoKey() ? Direction.BOTTOM : null);
        this.multiEdit = new UIIcon(Icons.LIST, (b) -> this.panel.toggleMultiEdit());
        this.multiEdit.tooltip(UIKeys.FILM_CONTROLLER_MULTI_EDIT);
        this.multiEdit.highlight(() -> this.panel.isMultiEdit() ? Direction.BOTTOM : null);
        this.recordVideo = new UIIcon(Icons.VIDEO_CAMERA, (b) ->
        {
            if (this.panel.checkShowNoCamera())
            {
                return;
            }

            if (!FFMpegUtils.checkFFMPEG())
            {
                UIFFMpegOverlayPanel.open(this.getContext());

                return;
            }

            int duration = this.panel.getData().camera.calculateDuration();
            UIFilmPanel.applyExportSizeToBBS();
            BBSRendering.scheduleAfterNextExportFrame(() ->
            {
                this.panel.recorder.startRecording(duration, BBSRendering.getTexture(), BBSRendering.getVideoWidth(), BBSRendering.getVideoHeight());
            });
        });
        this.recordVideo.tooltip(UIKeys.CAMERA_TOOLTIPS_RECORD);
        this.recordVideo.highlight(() -> this.panel.recorder.isRecording() ? Direction.BOTTOM : null);
        this.recordVideo.context((menu) ->
        {
            menu.action(Icons.CAMERA, UIKeys.FILM_SCREENSHOT, () ->
            {
                if (BBSRendering.isHoldingExportFrame())
                {
                    return;
                }

                ScreenshotRecorder recorder = BBSModClient.getScreenshotRecorder();
                File output = Window.isAltPressed() ? null : recorder.getScreenshotFile();

                BBSRendering.setExporting(true);
                UIFilmPanel.applyExportSizeToBBS();

                /* Held like a video's frame, so accumulating shaders settle before it's taken */
                BBSRendering.scheduleAfterHeldExportFrame(BBSSettings.videoHeldFrames.get(), () ->
                {
                    Texture texture = BBSRendering.getTexture();
                    recorder.takeScreenshot(output, texture);
                    BBSRendering.setExporting(false);
                    this.panel.restorePreviewSize();

                    UIBaseMenu currentMenu = UIScreen.getCurrentMenu();

                    if (currentMenu != null)
                    {
                        UIMessageFolderOverlayPanel overlayPanel = new UIMessageFolderOverlayPanel(
                            UIKeys.FILM_SCREENSHOT_TITLE,
                            UIKeys.FILM_SCREENSHOT_DESCRIPTION,
                            recorder.getScreenshots()
                        );
                        UIOverlay.addOverlay(currentMenu.context, overlayPanel);
                    }
                });
            });

            menu.action(Icons.FILM, UIKeys.CAMERA_TOOLTIPS_OPEN_VIDEOS, () -> this.panel.recorder.openMovies());
            menu.action(Icons.GEAR, UIKeys.CAMERA_TOOLTIPS_OPEN_VIDEO_SETTINGS, () ->
            {
                UISettingsOverlayPanel panel = new UISettingsOverlayPanel();

                panel.showCategory("bbs", "video");
                UIOverlay.addOverlay(this.getContext(), panel);
            });

            menu.action(Icons.VIDEO_CAMERA, UIKeys.FILM_RENDER_QUEUE, this::exportQueueFromTabs);
            menu.action(Icons.SOUND, UIKeys.FILM_RENDER_AUDIO, this::renderAudio);
            menu.action(Icons.REFRESH, UIKeys.FILM_RESET_REPLAYS, this.panel.recorder.resetReplays, () ->
            {
                this.panel.recorder.resetReplays = !this.panel.recorder.resetReplays;
            });
        });

        /* Help entries (see UIHelp) */
        this.onionSkin.helpKey("film.preview.onion_skin");
        this.control.helpKey("film.preview.control");
        this.perspective.helpKey("film.preview.camera_modes");
        this.recordReplay.helpKey("film.preview.record_replay");
        this.recordVideo.helpKey("film.preview.record_video");

        this.icons.add(this.onionSkin, this.motionPath, this.autoKey, this.multiEdit, this.plause, this.teleport, this.flight, this.control, this.perspective, this.recordReplay, this.recordVideo);

        if (BBSRendering.isIrisPresent())
        {
            this.shaders = new UIIcon(Icons.LIGHT, (b) -> IrisUtils.toggleShaderPack());
            this.shaders.tooltip(UIKeys.FILM_SHADERS);
            this.shaders.highlight(() -> BBSRendering.isIrisShadersEnabled() ? Direction.BOTTOM : null);
            this.shaders.context((menu) ->
            {
                menu.action(Icons.LIGHT, UIKeys.FILM_SHADERS_CHANGE, this::pickShaderPack);
                menu.action(Icons.FOLDER, UIKeys.FILM_SHADERS_FOLDER, () -> UIUtils.openFolder(BBSMod.getGamePath("shaderpacks")));
            });
            this.icons.add(this.shaders);
        }

        this.add(this.iconBar);

        BBSMod.events.post(new RegisterFilmPreviewOverlaysEvent(this));
    }

    private void pickShaderPack()
    {
        try
        {
            List<String> packs = IrisUtils.getShaderPacks();

            if (packs.isEmpty())
            {
                UIOverlay.addOverlay(this.getContext(), new UIMessageOverlayPanel(UIKeys.FILM_SHADERS_PICK, UIKeys.FILM_SHADERS_EMPTY));

                return;
            }

            UISearchListContextMenu<String> picker = UISearchListContextMenu.strings(UIKeys.FILM_SHADERS_PICK, false, packs, IrisUtils::selectShaderPack);

            picker.set(IrisUtils.getShaderPackName());
            this.getContext().replaceContextMenu(picker);
        }
        catch (IOException e)
        {
            UIOverlay.addOverlay(this.getContext(), new UIMessageOverlayPanel(UIKeys.GENERAL_ERROR, UIKeys.FILM_SHADERS_ERROR.format(e.getMessage())));
        }
    }

    public void openMotionPath()
    {
        this.getContext().replaceContextMenu(new UIMotionPathContextMenu(this.panel, this.panel.getController().getMotionPath()));
    }

    public void openOnionSkin()
    {
        this.getContext().replaceContextMenu(new UIOnionSkinContextMenu(this.panel, this.panel.getController().getOnionSkin()));
    }

    private void exportQueueFromTabs()
    {
        if (this.panel.checkShowNoCamera())
        {
            return;
        }

        if (!FFMpegUtils.checkFFMPEG())
        {
            UIFFMpegOverlayPanel.open(this.getContext());

            return;
        }

        this.panel.startQueueExportFromOpenTabs();
    }

    private void renderAudio()
    {
        Clips camera = this.panel.getData().camera;
        List<AudioClip> audioClips = camera.getClips(AudioClip.class);

        String name = StringUtils.createTimestampFilename() + ".wav";
        File videos = BBSRendering.getVideoFolder();
        UIContext context = this.getContext();
        Vector2i range = BBSSettings.editorLoop.get() ? this.panel.getLoopingRange() : new Vector2i();

        if (AudioRenderer.renderAudio(new File(videos, name), audioClips, camera.calculateDuration(), 48000, TimeUtils.toSeconds(range.x), TimeUtils.toSeconds(range.y)))
        {
            UIOverlay.addOverlay(context, new UIMessageFolderOverlayPanel(UIKeys.GENERAL_SUCCESS, UIKeys.FILM_RENDER_AUDIO_SUCCESS, videos));
        }
        else
        {
            UIOverlay.addOverlay(context, new UIMessageOverlayPanel(UIKeys.GENERAL_ERROR, UIKeys.FILM_RENDER_AUDIO_ERROR));
        }
    }

    public Area getViewport()
    {
        int width = BBSRendering.getVideoWidth();
        int height = BBSRendering.getVideoHeight();
        int w = this.area.w;
        int h = this.area.h;

        Camera camera = new Camera();

        camera.copy(this.panel.getWorldCamera());
        camera.updatePerspectiveProjection(width, height, RenderSystem.getDevice().getDeviceInfo().isZZeroToOne());

        Vector2i size = Vectors.resize(width / (float) height, w, h);
        Area area = new Area();

        area.setSize(size.x, size.y);
        area.setPos(this.area.mx() - area.w / 2, this.area.my() - area.h / 2);

        return area;
    }

    @Override
    protected void afterResizeApplied()
    {
        super.afterResizeApplied();

        this.iconBar.wh(Math.max(0, Math.min(this.area.w, this.icons.getFlex().getW())), this.icons.getFlex().getH());
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        Area area = this.getViewport();

        if (area.isInside(context))
        {
            if (this.placementGizmo.mouseClicked(context, area))
            {
                return true;
            }

            return this.panel.replayEditor.clickViewport(context, area);
        }

        return super.subMouseClicked(context);
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        return this.placementGizmo.mouseReleased(context) || super.subMouseReleased(context);
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        Area area = this.getViewport();

        if (area.isInside(context) && !this.panel.isFlying() && this.panel.getController().getPovMode() == UIFilmController.CAMERA_MODE_ORBIT)
        {
            return this.panel.getController().zoomOrbit(context.mouseWheel);
        }

        return super.subMouseScrolled(context);
    }

    @Override
    public void render(UIContext context)
    {
        Texture texture = BBSRendering.getTexture();
        Area area = this.getViewport();
        Camera camera = this.panel.getCamera();

        camera.copy(this.panel.getWorldCamera());
        camera.view.set(this.panel.lastView);
        camera.projection.set(this.panel.lastProjection);
        context.batcher.flush();

        if (texture != null)
        {
            context.batcher.texturedBox(texture, Colors.WHITE, area.x, area.y, area.w, area.h, 0, texture.height, texture.width, 0, texture.width, texture.height);
        }

        this.renderCursor(context);

        boolean needGuides = BBSSettings.editorRuleOfThirds.get()
            || BBSSettings.editorCenterLines.get()
            || BBSSettings.editorCrosshair.get();
        if (needGuides)
        {
            if (BBSSettings.editorRuleOfThirds.get())
            {
                int guidesColor = BBSSettings.editorGuidesColor.get();

                context.batcher.box(area.x + area.w / 3 - 1, area.y, area.x + area.w / 3, area.y + area.h, guidesColor);
                context.batcher.box(area.x + area.w - area.w / 3, area.y, area.x + area.w - area.w / 3 + 1, area.y + area.h, guidesColor);

                context.batcher.box(area.x, area.y + area.h / 3 - 1, area.x + area.w, area.y + area.h / 3, guidesColor);
                context.batcher.box(area.x, area.y + area.h - area.h / 3, area.x + area.w, area.y + area.h - area.h / 3 + 1, guidesColor);
            }

            if (BBSSettings.editorCenterLines.get())
            {
                int guidesColor = BBSSettings.editorGuidesColor.get();
                int x = area.mx();
                int y = area.my();

                context.batcher.box(area.x, y, area.ex(), y + 1, guidesColor);
                context.batcher.box(x, area.y, x + 1, area.ey(), guidesColor);
            }

            if (BBSSettings.editorCrosshair.get())
            {
                int x = area.mx() + 1;
                int y = area.my() + 1;

                context.batcher.box(x - 4, y - 1, x + 3, y, Colors.setA(Colors.WHITE, 0.5F));
                context.batcher.box(x - 1, y - 4, x, y + 3, Colors.setA(Colors.WHITE, 0.5F));
            }
        }

        this.panel.getController().renderHUD(context, area);

        if (this.panel.isReplayMode() && BBSSettings.audioWaveformVisibleInPreview.get())
        {
            RunnerCameraController runner = this.panel.getRunner();
            int w = (int) (area.w * BBSSettings.audioWaveformWidth.get());
            int x = area.x(0.5F, w);
            float tick = this.panel.getCursor() + (runner.isRunning() ? context.getTransition() : 0);

            this.clips.clear();

            for (Clip clip : this.panel.getData().camera.get())
            {
                if (clip instanceof AudioClip)
                {
                    this.clips.add((AudioClip) clip);
                }
            }

            int h = BBSSettings.audioWaveformHeight.get();

            if (BBSSettings.audioWaveformPreviewCombined.get())
            {
                AudioRenderer.renderPreviewCombined(context.batcher, this.clips, tick, x, area.y + 10, w, h, context.menu.width, context.menu.height);
            }
            else
            {
                AudioRenderer.renderAll(context.batcher, this.clips, tick, x, area.y + 10, w, h, context.menu.width, context.menu.height);
            }
        }

        this.placementGizmo.render(context, area);

        context.batcher.clip(this.area, context);

        Area a = this.iconBar.area;

        /* Render icon bar */
        int barShade = Colors.A50;
        context.batcher.gradientVBox(a.x, a.y, a.ex(), a.ey(), 0, barShade);

        int resW = BBSRendering.getVideoWidth();
        int resH = BBSRendering.getVideoHeight();
        String resLabel = resW + " × " + resH;
        int resLabelW = context.batcher.getFont().getWidth(resLabel);
        int resLabelH = context.batcher.getFont().getHeight();
        int resX = area.ex() - 4;
        int resY = area.ey() - resLabelH - 5;
        boolean resolutionAboveIcons = resX - resLabelW - 3 < a.ex()
            && resX + 2 > a.x
            && resY - 3 < a.ey()
            && resY + resLabelH + 3 > a.y;

        if (resolutionAboveIcons)
        {
            resX = a.ex() - 4;
            resY = a.y - resLabelH - 5;
        }

        context.batcher.textCard(resLabel, resX - resLabelW, resY, Colors.WHITE, Colors.A50);

        int hintY = resolutionAboveIcons ? resY - 3 : a.y;

        if (this.panel.getController().isControlling())
        {
            this.renderModeHint(context, UIKeys.FILM_CONTROLLER_CONTROL_MODE_TOOLTIP, Keys.FILM_CONTROLLER_TOGGLE_CONTROL.getMainKey(), hintY);
        }
        else if (this.panel.isFlying())
        {
            this.renderModeHint(context, UIKeys.FILM_CONTROLLER_FLIGHT_MODE_TOOLTIP, Keys.FLIGHT.getMainKey(), hintY);
        }

        super.render(context);
        context.batcher.unclip(context);
    }

    private void renderModeHint(UIContext context, IKey tooltip, int key, int y)
    {
        Area a = this.iconBar.area;
        String s = tooltip.format(KeyCodes.getName(key)).get();
        int w = context.batcher.getFont().getWidth(s);
        int height = context.batcher.getFont().getHeight();

        context.batcher.textCard(s, a.mx(w), y - height - 5);
    }

    private void renderCursor(UIContext context)
    {
        net.minecraft.client.Camera mcCamera = Minecraft.getInstance().gameRenderer.mainCamera();
        Matrix4f rotation = new Matrix4f().rotate(Axis.XN.rotationDegrees(mcCamera.xRot())).rotate(Axis.YP.rotationDegrees(mcCamera.yRot())).scale(-10F);
        Vector3f[] axes = {rotation.transformDirection(new Vector3f(1F, 0F, 0F)), rotation.transformDirection(new Vector3f(0F, 1F, 0F)), rotation.transformDirection(new Vector3f(0F, 0F, 1F))};
        int[] colors = {0xFFFF0000, 0xFF00FF00, 0xFF7F7FFF};
        float x = this.area.x + 16;
        float y = this.area.ey() - 12;
        Matrix4f matrix = context.batcher.getMatrix();
        BufferBuilder builder = context.batcher.beginColorBatch(PrimitiveTopology.QUADS);

        for (int pass = 0; pass < 2; pass++)
        {
            for (int i = 0; i < axes.length; i++)
            {
                Vector3f axis = axes[i];
                float length = (float) Math.sqrt(axis.x * axis.x + axis.y * axis.y);

                if (length < 0.001F)
                {
                    continue;
                }

                float width = pass == 0 ? 2F : 1F;
                float dx = -axis.y / length * width;
                float dy = axis.x / length * width;
                int color = pass == 0 ? Colors.A100 : colors[i];

                builder.addVertex(matrix, x + dx, y + dy, 0F).setColor(color);
                builder.addVertex(matrix, x + axis.x + dx, y + axis.y + dy, 0F).setColor(color);
                builder.addVertex(matrix, x + axis.x - dx, y + axis.y - dy, 0F).setColor(color);
                builder.addVertex(matrix, x - dx, y - dy, 0F).setColor(color);
            }
        }

        context.batcher.flushColorBatch(builder);
    }
}
