package mchorse.bbs_mod.ui.film.controller;

import com.mojang.blaze3d.systems.RenderSystem;
import io.netty.util.collection.IntObjectHashMap;
import io.netty.util.collection.IntObjectMap;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.actions.ActionState;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.cubic.render.DebugOverlay;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.Recorder;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.ui.ValueMotionPath;
import mchorse.bbs_mod.settings.values.ui.ValueOnionSkin;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.RayTracing;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.joml.Matrices;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.World;
import org.joml.Vector2i;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public class UIFilmController extends UIElement
{
    public static final int CAMERA_MODE_CAMERA = 0;
    public static final int CAMERA_MODE_ORBIT = 1;
    public static final int CAMERA_MODE_FIRST_PERSON = 2;
    public static final int CAMERA_MODE_THIRD_PERSON_BACK = 3;
    public static final int CAMERA_MODE_THIRD_PERSON_FRONT = 4;
    public static final int CAMERA_MODES = 5;

    public final UIFilmPanel panel;

    public FilmEditorController editorController;
    private Map<String, Integer> actors;

    /* Actor control + in-editor recording (puppeteering, mouse-stick input, replay recording) */
    private final FilmActorController actorController = new FilmActorController(this);
    /** Last raw mouse position; shared between actor-control look and cursor-locked flight look. */
    private final Vector2i lastMouse = new Vector2i();

    /* Viewport picking + gizmo (stencil-based form/bone/replay picking, transform handles) */
    private final FilmViewportPicker picker = new FilmViewportPicker(this);

    public final OrbitFilmCameraController orbit = new OrbitFilmCameraController(this);
    public final MotionPathPin motionPathPin = new MotionPathPin();
    public final MotionPathBones motionPathBones = new MotionPathBones();
    private int pov;
    private boolean paused;

    /* Cursor-locked flight (camera & orbit modes): the cursor is hidden and raw mouse
     * movement pans the camera continuously, replacing the hold-drag look. */
    private boolean cursorLockedFlight;
    private boolean flightLookPrimed;

    public UIFilmController(UIFilmPanel panel)
    {
        this.panel = panel;

        IKey category = UIKeys.FILM_CONTROLLER_KEYS_CATEGORY;

        Supplier<Boolean> hasActor = () -> this.getCurrentEntity() != null;
        Supplier<Boolean> hasTwoOrMoreReplays = () -> this.panel.getData() != null && this.panel.getData().replays.getList().size() >= 2;

        this.keys().register(Keys.FILM_CONTROLLER_START_RECORDING, this.actorController::pickRecording).active(hasActor).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_INSERT_FRAME, () ->
        {
            this.actorController.insertFrame();
            UIUtils.playClick();
        }).active(() -> hasActor.get() && !this.isMouseOverProperties()).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_TOGGLE_CONTROL, this.actorController::toggleControl).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_TOGGLE_ORBIT_MODE, this::toggleOrbitMode).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_TELEPORT_ORBIT, this::teleportOrbitPivotToReplay).strict().active(() -> this.getPovMode() == CAMERA_MODE_ORBIT).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_ATTACH_ORBIT, () ->
        {
            this.toggleOrbitAttachment();
            UIUtils.playClick();
        }).strict().active(() -> this.getPovMode() == CAMERA_MODE_ORBIT && !Gizmo.INSTANCE.isEditing()).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_MOVE_REPLAY_TO_CURSOR, () ->
        {
            Area area = this.panel.preview.getViewport();
            UIContext context = this.getContext();
            World world = MinecraftClient.getInstance().world;
            Camera camera = this.panel.getWorldCamera();

            HitResult result = RayTracing.rayTrace(
                world,
                RayTracing.fromVector3d(camera.position),
                RayTracing.fromVector3f(camera.getMouseDirection(context.mouseX, context.mouseY, area.x, area.y, area.w, area.h)),
                512F
            );

            if (result.getType() == HitResult.Type.BLOCK)
            {
                this.panel.replayEditor.moveReplay(result.getPos().x, result.getPos().y, result.getPos().z);
            }
        }).active(hasActor).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_RESTART_ACTIONS, () ->
        {
            this.panel.notifyServer(ActionState.RESTART);
            this.createEntities();
        }).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_TOGGLE_ONION_SKIN, () ->
        {
            this.getOnionSkin().enabled.toggle();

            UIUtils.playClick();
        }).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_TOGGLE_MOTION_PATH, () ->
        {
            this.getMotionPath().enabled.toggle();

            UIUtils.playClick();
        }).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_TOGGLE_MOTION_PATH_PIN, () ->
        {
            this.toggleMotionPathPin();

            UIUtils.playClick();
        }).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_TOGGLE_AUTO_KEY, () ->
        {
            this.panel.toggleAutoKey();
            UIUtils.playClick();
        }).strict().category(category);
        this.keys().register(Keys.FILM_CONTROLLER_TOGGLE_MULTI_EDIT, () ->
        {
            this.panel.toggleMultiEdit();
            UIUtils.playClick();
        }).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_PREV_REPLAY, () -> this.switchReplay(-1)).active(hasTwoOrMoreReplays).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_NEXT_REPLAY, () -> this.switchReplay(1)).active(hasTwoOrMoreReplays).category(category);

        /* Strict, so Shift + number layer switching over the dope sheet isn't shadowed. The number
         * row is spoken for while puppeteering (digits switch the controller's mouse modes) and
         * during a live gizmo operation (digits feed its typed numeric input), hence the gate. */
        Supplier<Boolean> numberRowFree = () -> !this.actorController.canControl() && !Gizmo.INSTANCE.isEditing();

        this.keys().register(Keys.FILM_CONTROLLER_CAMERA_MODE_CAMERA, () -> this.setPov(CAMERA_MODE_CAMERA)).strict().active(numberRowFree).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_CAMERA_MODE_ORBIT, () -> this.setPov(CAMERA_MODE_ORBIT)).strict().active(numberRowFree).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_CAMERA_MODE_FIRST_PERSON, () -> this.setPov(CAMERA_MODE_FIRST_PERSON)).strict().active(numberRowFree).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_CAMERA_MODE_THIRD_PERSON_BACK, () -> this.setPov(CAMERA_MODE_THIRD_PERSON_BACK)).strict().active(numberRowFree).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_CAMERA_MODE_THIRD_PERSON_FRONT, () -> this.setPov(CAMERA_MODE_THIRD_PERSON_FRONT)).strict().active(numberRowFree).category(category);

        Supplier<Boolean> orbitViews = () -> this.getPovMode() == CAMERA_MODE_ORBIT && numberRowFree.get();

        this.keys().register(Keys.FILM_CONTROLLER_ORBIT_VIEW_FRONT, () -> this.orbit.viewFromReplay(0F, 0F)).strict().active(orbitViews).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_ORBIT_VIEW_LEFT, () -> this.orbit.viewFromReplay(MathUtils.PI * 0.5F, 0F)).strict().active(orbitViews).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_ORBIT_VIEW_BACK, () -> this.orbit.viewFromReplay(MathUtils.PI, 0F)).strict().active(orbitViews).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_ORBIT_VIEW_RIGHT, () -> this.orbit.viewFromReplay(-MathUtils.PI * 0.5F, 0F)).strict().active(orbitViews).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_ORBIT_VIEW_TOP, () -> this.orbit.viewFromReplay(0F, -MathUtils.PI * 0.5F)).strict().active(orbitViews).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_ORBIT_VIEW_BOTTOM, () -> this.orbit.viewFromReplay(0F, MathUtils.PI * 0.5F)).strict().active(orbitViews).category(category);

        this.noCulling();
    }

    private void switchReplay(int direction)
    {
        List<Replay> list = this.panel.getData().replays.getList();

        int index = list.indexOf(this.getReplay());
        int newIndex = MathUtils.cycler(index + direction, list);
        Replay replay = list.get(newIndex);

        this.panel.replayEditor.setReplay(replay);
        UIUtils.playClick();
    }

    public boolean isPaused()
    {
        return this.paused;
    }

    public void setPaused(boolean paused)
    {
        this.paused = paused;
    }

    /** Package-visible: the actor controller (control/recording) toggles the pointer too. */
    void toggleMousePointer(boolean disable)
    {
        net.minecraft.client.util.Window window = MinecraftClient.getInstance().getWindow();

        if (disable)
        {
            GLFW.glfwSetInputMode(window.getHandle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_DISABLED);
        }
        else
        {
            GLFW.glfwSetInputMode(window.getHandle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
        }
    }

    public ValueOnionSkin getOnionSkin()
    {
        return BBSSettings.editorOnionSkin;
    }

    public ValueMotionPath getMotionPath()
    {
        return BBSSettings.editorMotionPath;
    }

    public boolean isMotionPathPinned()
    {
        return this.motionPathPin.isPinned(this.panel.getData());
    }

    /** Pin the selected replay's path (of the gizmo's bone, if any), or drop the pin. */
    public void toggleMotionPathPin()
    {
        if (this.isMotionPathPinned())
        {
            this.motionPathPin.unpin();
        }
        else
        {
            this.motionPathPin.pin(this.getReplay(), this.getMotionPathBone());
        }
    }

    private String getMotionPathBone()
    {
        Pair<String, TransformSpace> bone = this.getBone();

        return bone == null ? null : bone.a;
    }

    /** The replay whose motion path is shown: the pinned one, otherwise the selected one. */
    public Replay getMotionPathReplay()
    {
        return this.isMotionPathPinned() ? this.motionPathPin.getReplay() : this.getReplay();
    }

    private void renderMotionPath(UIContext context)
    {
        boolean pinned = this.isMotionPathPinned();
        Replay replay = this.getMotionPathReplay();
        String bonePath = pinned ? this.motionPathPin.getBonePath() : this.getMotionPathBone();
        float tick = replay == null ? 0F : replay.getTick(this.getTick());

        this.motionPathBones.prune(this.panel.getData());

        MotionPath.render(context, this.panel.lastProjection, this.panel.lastView, this.panel.lastCameraPosition, this.panel.preview.getViewport(), this.getMotionPath(), this, replay, bonePath, this.motionPathBones.get(replay), tick);
    }

    private int getTick()
    {
        return this.panel.getCursor();
    }

    private Replay getReplay()
    {
        return this.panel.replayEditor.getReplay();
    }

    /** Package-visible for {@link FilmViewportPicker}'s stencil pass. */
    int getCurrentReplayIndex()
    {
        if (this.panel.getData() == null)
        {
            return -1;
        }

        Replay replay = this.getReplay();

        return replay == null ? -1 : this.panel.getData().replays.getList().indexOf(replay);
    }

    public StencilFormFramebuffer getStencil()
    {
        return this.picker.getStencil();
    }

    public IEntity getCurrentEntity()
    {
        int idx = this.getCurrentReplayIndex();

        return idx < 0 ? null : this.getEntities().get(idx);
    }

    public int getPovMode()
    {
        return this.pov;
    }

    public void setPov(int pov)
    {
        this.pov = MathUtils.cycler(pov, 0, CAMERA_MODES - 1);
        this.orbit.enabled = this.pov > CAMERA_MODE_CAMERA;

        /* Switching to/from camera or orbit mode while flying flips the cursor lock */
        this.updateFlightCursorLock();
    }

    /**
     * Whether cursor-locked flight is active: flying in camera or orbit mode, with no
     * actor being controlled and no overlay open. The cursor is hidden and raw mouse
     * movement pans the camera continuously, replacing the hold-drag look those two
     * modes used to have. Actor control and overlays take the pointer back, so a context
     * menu or dialog opened mid-flight stays usable.
     */
    public boolean isCursorLockedFlight()
    {
        int mode = this.getPovMode();

        if (this.actorController.isControlling() || !this.panel.isFlying() || (mode != CAMERA_MODE_CAMERA && mode != CAMERA_MODE_ORBIT))
        {
            return false;
        }

        UIContext context = this.getContext();

        return context != null && !UIOverlay.has(context);
    }

    /**
     * Reconcile the mouse pointer with the current flight state. Entering camera/orbit
     * flight hides the cursor for continuous mouse-look; leaving flight, switching POV,
     * taking actor control, or opening an overlay restores it. This runs every frame, so
     * it tracks all of those; it defers to actor control, which owns the pointer itself
     * while something is being controlled.
     */
    public void updateFlightCursorLock()
    {
        boolean locked = this.isCursorLockedFlight();

        if (locked == this.cursorLockedFlight)
        {
            return;
        }

        this.cursorLockedFlight = locked;

        if (!this.actorController.isControlling())
        {
            this.toggleMousePointer(locked);
        }

        if (locked)
        {
            /* Drop any stale hold-drag so UIOrbitCamera.render's drag() stays a no-op while
             * the locked look drives the camera from polled deltas instead */
            this.panel.dashboard.orbit.release();

            /* Same for an orbit drag that was in progress when flight began: the rig steps
             * aside during flight, so it must not keep rotating from stale deltas */
            this.orbit.stop();
        }

        /* Skip the next frame's mouse delta so (un)locking doesn't jerk the view */
        this.flightLookPrimed = false;
    }

    public void createEntities()
    {
        this.actorController.stopRecording();

        if (this.actorController.isControlling())
        {
            this.actorController.toggleControl();
        }

        this.editorController = new FilmEditorController(this.panel.getData(), this);
        this.editorController.createEntities();

        IntObjectMap<IEntity> entities = this.panel.getRunner().getContext().entities;

        entities.clear();
        entities.putAll(this.editorController.getEntities());
    }

    public IntObjectMap<IEntity> getEntities()
    {
        return this.editorController == null ? new IntObjectHashMap<>() : this.editorController.getEntities();
    }

    public Map<String, Integer> getActors()
    {
        return this.actors;
    }

    public void updateActors(Map<String, Integer> actors)
    {
        this.actors = actors;
    }

    /* Actor control + recording live in FilmActorController; these getters stay as
     * delegators because FilmEditorController and UIFilmPreview read them. */

    public IEntity getControlled()
    {
        return this.actorController.getControlled();
    }

    public boolean isControlling()
    {
        return this.actorController.isControlling();
    }

    public void toggleControl()
    {
        this.actorController.toggleControl();
    }

    public boolean isPlaying()
    {
        boolean playing = !UIOverlay.has(this.getContext()) && this.panel.isRunning();

        if (this.isPaused())
        {
            playing = true;
        }

        return playing;
    }

    public boolean isRecording()
    {
        return this.actorController.isRecording();
    }

    public int getRecordingCountdown()
    {
        return this.actorController.getRecordingCountdown();
    }

    public List<String> getRecordingGroups()
    {
        return this.actorController.getRecordingGroups();
    }

    /* Input handling */

    public void handleLockedFlightClick(UIContext context)
    {
        if (context.mouseButton == 0)
        {
            this.panel.applyFlightAndExit();
        }
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        /* Locked flight owns the mouse: swallow every click so nothing in the UI reacts */
        if (this.actorController.canControl())
        {
            return true;
        }

        if (this.isCursorLockedFlight())
        {
            this.handleLockedFlightClick(context);

            return true;
        }

        /* The gizmo handles + trackball sphere and the alt replay-pick live in the picker */
        if (this.picker.mouseClicked(context))
        {
            return true;
        }

        return super.subMouseClicked(context);
    }

    public void stopGizmoInteraction()
    {
        this.picker.stopGizmo();
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        if (this.actorController.canControl() || this.isCursorLockedFlight())
        {
            return true;
        }

        boolean consumed = this.picker.mouseReleased(context);

        this.panel.replayEditor.releaseViewport(context, this.orbit.wasDragged());
        this.orbit.stop();

        if (this.panel.isFlying() && context.mouseButton == 2)
        {
            this.panel.dashboard.orbit.release();
        }

        return consumed || super.subMouseReleased(context);
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        /* In locked flight the wheel keeps tuning flight speed and never scrolls the UI underneath */
        if (this.isCursorLockedFlight())
        {
            this.panel.dashboard.orbit.scroll((int) context.mouseWheel);

            return true;
        }

        return super.subMouseScrolled(context);
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        /* Actor control owns ESC / mouse-mode digits / movement keys while controlling */
        if (this.actorController.handleKeyPressed(context))
        {
            return true;
        }

        return super.subKeyPressed(context);
    }

    /** Kept as a delegator because {@link mchorse.bbs_mod.ui.film.UIFilmPreview}'s record button calls it. */
    public void pickRecording()
    {
        this.actorController.pickRecording();
    }

    public Icon getOrbitModeIcon()
    {
        return this.getOrbitModeIcon(this.getPovMode());
    }

    public Icon getOrbitModeIcon(int povMode)
    {
        if (povMode == UIFilmController.CAMERA_MODE_ORBIT) return Icons.ORBIT;
        else if (povMode == UIFilmController.CAMERA_MODE_FIRST_PERSON) return Icons.VISIBLE;
        else if (povMode == UIFilmController.CAMERA_MODE_THIRD_PERSON_BACK) return Icons.ARROW_UP;
        else if (povMode == UIFilmController.CAMERA_MODE_THIRD_PERSON_FRONT) return Icons.ARROW_DOWN;

        return Icons.CAMERA;
    }

    public void teleportOrbitPivotToReplay()
    {
        this.orbit.teleportPivotToReplay();
    }

    /**
     * Hand the view back to the orbit rig once flight ends: the pivot is re-placed in front
     * of the camera at the current orbit distance, so the rig picks up exactly the view the
     * flight left behind instead of snapping back to where it was parked.
     */
    public void endOrbitFlight()
    {
        if (this.getPovMode() == CAMERA_MODE_ORBIT)
        {
            /* The world camera is the one flight was last rendered through */
            this.orbit.endFlight(this.panel.getWorldCamera());
        }
    }

    public void toggleOrbitAttachment()
    {
        this.orbit.toggleAttachment();
    }

    public boolean zoomOrbit(double mouseWheel)
    {
        return this.orbit.zoom(mouseWheel);
    }

    public void toggleOrbitMode()
    {
        if (this.actorController.isControlling())
        {
            this.setPov(this.pov + (Window.isShiftPressed() ? -1 : 1));

            return;
        }

        this.getContext().replaceContextMenu((menu) ->
        {
            menu.autoKeys();

            menu.action(this.getOrbitModeIcon(CAMERA_MODE_CAMERA), UIKeys.FILM_REPLAY_ORBIT_CAMERA, this.pov == CAMERA_MODE_CAMERA, () -> this.setPov(CAMERA_MODE_CAMERA));
            menu.action(this.getOrbitModeIcon(CAMERA_MODE_ORBIT), UIKeys.FILM_REPLAY_ORBIT_ORBIT, this.pov == CAMERA_MODE_ORBIT, () -> this.setPov(CAMERA_MODE_ORBIT));
            menu.action(this.getOrbitModeIcon(CAMERA_MODE_FIRST_PERSON), UIKeys.FILM_REPLAY_ORBIT_FIRST_PERSON, this.pov == CAMERA_MODE_FIRST_PERSON, () -> this.setPov(CAMERA_MODE_FIRST_PERSON));
            menu.action(this.getOrbitModeIcon(CAMERA_MODE_THIRD_PERSON_BACK), UIKeys.FILM_REPLAY_ORBIT_THIRD_PERSON_BACK, this.pov == CAMERA_MODE_THIRD_PERSON_BACK, () -> this.setPov(CAMERA_MODE_THIRD_PERSON_BACK));
            menu.action(this.getOrbitModeIcon(CAMERA_MODE_THIRD_PERSON_FRONT), UIKeys.FILM_REPLAY_ORBIT_THIRD_PERSON_FRONT, this.pov == CAMERA_MODE_THIRD_PERSON_FRONT, () -> this.setPov(CAMERA_MODE_THIRD_PERSON_FRONT));
        });
    }

    public void handleCamera(Camera camera, float transition)
    {
        if (this.orbit.enabled)
        {
            int mode = this.getPovMode();

            if (mode == CAMERA_MODE_ORBIT)
            {
                /* In flight the camera flies from its own centre (the runner already applied
                 * the flight position), so the orbit rig steps aside until flight ends */
                if (!this.orbit.isFlying())
                {
                    this.orbit.setup(camera, transition);
                }
            }
            else
            {
                this.handleFirstThirdPerson(camera, transition, mode);
            }

            /* While flying, the FOV is driven live by the flight camera, so don't overwrite it */
            if (!this.panel.isFlying())
            {
                camera.fov = BBSSettings.getFov();
            }
        }
    }

    private void handleFirstThirdPerson(Camera camera, float transition, int mode)
    {
        IEntity controller = this.getCurrentEntity();

        if (controller == null)
        {
            return;
        }

        Vector3d position = new Vector3d();
        Vector3f rotation = new Vector3f();
        float distance = 5F;

        position.set(controller.getPrevX(), controller.getPrevY(), controller.getPrevZ());
        position.lerp(new Vector3d(controller.getX(), controller.getY(), controller.getZ()), transition);
        position.y += controller.getEyeHeight();

        rotation.set(controller.getPrevPitch(), controller.getPrevHeadYaw(), 0);
        rotation.lerp(new Vector3f(controller.getPitch(), controller.getHeadYaw(), 0), transition);

        rotation.x = MathUtils.toRad(rotation.x);
        rotation.y = MathUtils.toRad(rotation.y);

        if (mode == CAMERA_MODE_FIRST_PERSON)
        {
            camera.position.set(position);
            camera.rotation.set(rotation.x, rotation.y + MathUtils.PI, 0F);

            return;
        }

        boolean back = mode == CAMERA_MODE_THIRD_PERSON_BACK;
        Vector3f rotate = Matrices.rotation(rotation.x * (back ? 1 : -1), (back ? 0F : MathUtils.PI) - rotation.y);
        World world = MinecraftClient.getInstance().world;

        HitResult result = RayTracing.rayTraceEntity(
            world,
            RayTracing.fromVector3d(position),
            RayTracing.fromVector3f(rotate),
            distance
        );

        if (result.getType() == HitResult.Type.BLOCK)
        {
            distance = (float) position.distance(result.getPos().x, result.getPos().y, result.getPos().z) - 0.1F;
        }

        rotate.mul(distance);
        position.add(rotate);

        camera.position.set(position);
        camera.rotation.set(rotation.x * (back ? -1 : 1), rotation.y + (back ? 0 : MathUtils.PI), 0);
    }

    /**
     * Whether the mouse is over the properties panel, where a bound field owns the
     * insert key for attaching its keyframe track. Insert-frame steps aside there so
     * the field's "I" (add track) can fire: the two live in sibling branches and the
     * controller is walked first, so without this it would swallow the key.
     */
    private boolean isMouseOverProperties()
    {
        UIContext context = this.getContext();

        return context != null && this.panel.parameters.isVisible() && this.panel.parameters.area.isInside(context);
    }

    /* Update */

    public void update()
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        if (this.actorController.isControlling() && Gizmo.INSTANCE.isEditing())
        {
            this.actorController.toggleControl();
        }

        this.actorController.handleRecording(this.panel.getRunner());

        if (this.actorController.canControl())
        {
            this.actorController.stepPuppet();
        }

        if (this.editorController != null)
        {
            this.editorController.update();
        }

        if (this.actorController.canControl())
        {
            this.actorController.updateControls();
        }
    }

    /* Render */

    public void renderHUD(UIContext context, Area area)
    {
        FontRenderer font = context.batcher.getFont();

        if (this.getMotionPath().enabled.get() && !this.isRecording())
        {
            this.renderMotionPath(context);
        }

        /* Actor stick/trigger guides + recording overlay */
        this.actorController.renderHUD(context, area);

        int x = area.ex() - 4;
        int y = area.y + 5;

        if (this.panel.isFlying())
        {
            String label = UIKeys.FILM_CONTROLLER_SPEED.format(this.panel.dashboard.orbit.speed.getValue()).get();
            int w = font.getWidth(label);

            context.batcher.textCard(label, x - w, y, Colors.WHITE, Colors.A50);

            y += font.getHeight() + 7;
        }

        Replay replay = this.panel.replayEditor.getReplay();

        if (replay != null)
        {
            String label = replay.getName();
            int w = font.getWidth(label);

            context.batcher.textCard(label, x - w, y, Colors.WHITE, Colors.A50);

            Form form = replay.form.get();

            if (form != null)
            {
                x -= w + 35;
                y -= 5;

                context.batcher.clip(x, y - 10, 40, 40, context);

                y -= 10;

                FormUtilsClient.renderUI(form, context, x, y, x + 40, y + 40);

                context.batcher.unclip(context);
            }
        }

        /* The visual gizmo draws here, before the picking preview, so the bone /
         * sphere hover highlights composite on top of it. It moved out of the
         * world pass into the UI pipeline so its translucent parts blend
         * correctly (see Gizmo#renderInterface). The F5 debug overlay draws in
         * the same space, under the gizmo. */
        DebugOverlay.renderInterface(context, this.panel.preview.getViewport());
        this.picker.renderGizmo(context);
        this.picker.renderPickingPreview(context, area);

        this.orbit.handleOrbiting(context);
    }

    public void startRenderFrame(float tickDelta)
    {
        if (this.editorController != null)
        {
            this.editorController.startRenderFrame(tickDelta);
        }
    }

    public void renderFrame(WorldRenderContext context)
    {
        this.picker.setWorldRenderContext(context);

        /* Keep the cursor lock in step with flight, control and overlay state */
        this.updateFlightCursorLock();

        RenderSystem.enableDepthTest();

        if (this.editorController != null)
        {
            this.editorController.render(context);

            int povMode = this.panel.getController().getPovMode();

            if (povMode != UIFilmController.CAMERA_MODE_CAMERA && BBSSettings.recordingCameraPreview.get())
            {
                Recorder.renderCameraPreview(this.panel.getRunner().getPosition(), context.camera(), context.matrixStack());
            }
        }

        this.renderOrbitCenterMarker(context);

        Mouse mouse = MinecraftClient.getInstance().mouse;
        int x = (int) mouse.getX();
        int y = (int) mouse.getY();

        if (this.actorController.canControl())
        {
            /* Puppet look or stick/trigger input; lastMouse is controller-owned (also feeds flight look) */
            this.actorController.updateControlLook(x, y, this.lastMouse);
        }
        else if (this.isCursorLockedFlight())
        {
            if (this.flightLookPrimed)
            {
                double scale = MinecraftClient.getInstance().getWindow().getScaleFactor();
                float dx = (float) ((x - this.lastMouse.x) / scale);
                float dy = (float) ((y - this.lastMouse.y) / scale);

                int button = -1;

                if (this.getPovMode() == CAMERA_MODE_CAMERA)
                {
                    if (Window.isMouseButtonPressed(GLFW.GLFW_MOUSE_BUTTON_RIGHT)) button = 1;
                    else if (Window.isMouseButtonPressed(GLFW.GLFW_MOUSE_BUTTON_MIDDLE)) button = 2;
                }
                else
                {
                    if (Window.isMouseButtonPressed(GLFW.GLFW_MOUSE_BUTTON_MIDDLE)) button = 2;
                }

                this.panel.dashboard.orbit.lockedLook(dx, dy, button);
            }

            this.flightLookPrimed = true;
        }

        this.lastMouse.set(x, y);

        RenderSystem.disableDepthTest();
    }

    private void renderOrbitCenterMarker(WorldRenderContext context)
    {
        /* The pivot is left behind during flight and gets recomputed when it ends, so its
         * marker would only point at a stale spot */
        if (this.getPovMode() != CAMERA_MODE_ORBIT || this.orbit.isFlying() || !BBSSettings.editorOrbitCenterMarker.get())
        {
            return;
        }

        Vector3d center = this.orbit.getOrbitCenter(this.getCurrentTransition());

        if (center == null)
        {
            return;
        }

        net.minecraft.client.render.Camera camera = context.camera();
        double x = center.x - camera.getPos().x;
        double y = center.y - camera.getPos().y;
        double z = center.z - camera.getPos().z;
        float distanceScale = BBSSettings.getAxesDistanceScale((float) Math.sqrt(x * x + y * y + z * z));
        MatrixStack stack = context.matrixStack();

        stack.push();
        stack.translate(x, y, z);
        stack.scale(distanceScale, distanceScale, distanceScale);
        Draw.coolerAxes(stack, 0.12F, 0.007F);
        stack.pop();

        RenderSystem.enableDepthTest();
    }

    private float getCurrentTransition()
    {
        UIContext context = this.getContext();

        return context == null ? 0F : context.getTransition();
    }

    /**
     * Which gizmo the current selection drives (a form bone, the form anchor, or the whole
     * replay entity) is decided by {@link FilmViewportPicker}. These delegators are kept
     * because {@link FilmEditorController} reads them while composing each entity's render
     * context, and {@code isEntityGizmo}/anchor feed the picker's own stencil pass.
     */
    public boolean isEntityGizmo()
    {
        return this.picker.isEntityGizmo();
    }

    public Pair<String, TransformSpace> getBone()
    {
        return this.picker.getBone();
    }

    public boolean isAnchorGizmo()
    {
        return this.picker.isAnchorGizmo();
    }

    public TransformSpace getAnchorSpace()
    {
        return this.picker.getAnchorSpace();
    }

}
