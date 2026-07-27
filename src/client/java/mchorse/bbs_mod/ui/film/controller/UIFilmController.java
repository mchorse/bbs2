package mchorse.bbs_mod.ui.film.controller;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector2i;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;

import io.netty.util.collection.IntObjectHashMap;
import io.netty.util.collection.IntObjectMap;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.actions.ActionState;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.camera.controller.RunnerCameraController;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.entity.PuppetActorEntity;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.FilmControllerContext;
import mchorse.bbs_mod.film.Recorder;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayProperties;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.FrameMatrixCache;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.ui.ValueOnionSkin;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.replays.UIFilmFormEditor;
import mchorse.bbs_mod.ui.film.replays.UIRecordOverlayPanel;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditorUtils;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoInteraction;
import mchorse.bbs_mod.ui.utils.GizmoViewport;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyAction;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.RayTracing;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.World;

public class UIFilmController extends UIElement implements GizmoViewport
{
    public static final int CAMERA_MODE_CAMERA = 0;
    public static final int CAMERA_MODE_ORBIT = 1;
    public static final int CAMERA_MODE_FIRST_PERSON = 2;
    public static final int CAMERA_MODE_THIRD_PERSON_BACK = 3;
    public static final int CAMERA_MODE_THIRD_PERSON_FRONT = 4;
    public static final int CAMERA_MODES = 5;
    private static final int REPLAY_STENCIL_OFFSET = Gizmo.STENCIL_MAX + 1;

    public final UIFilmPanel panel;

    public FilmEditorController editorController;
    private Map<String, Integer> actors;

    /* Character control */
    private IEntity controlled;
    private PuppetActorEntity puppet;
    private final Vector2i lastMouse = new Vector2i();
    private int mouseMode;
    private final Vector2f mouseStick = new Vector2f();

    /* Recording state */
    private int recordingTick;
    private boolean recording;
    private int recordingCountdown;
    private List<String> recordingGroups;
    private BaseType recordingOld;

    /* Replay and group picking */
    private int hoveredReplayIndex = -1;
    private StencilFormFramebuffer stencil = new StencilFormFramebuffer();
    private StencilMap stencilMap = new StencilMap();
    private final GizmoInteraction gizmo = new GizmoInteraction(this);

    public final OrbitFilmCameraController orbit = new OrbitFilmCameraController(this);
    private int pov;
    private boolean paused;

    /* Cursor-locked flight (camera & orbit modes): the cursor is hidden and raw mouse
     * movement pans the camera continuously, replacing the hold-drag look. */
    private boolean cursorLockedFlight;
    private boolean flightLookPrimed;

    private WorldRenderContext worldRenderContext;

    public UIFilmController(UIFilmPanel panel)
    {
        this.panel = panel;
        this.setPov(BBSSettings.editorCameraMode.get());

        IKey category = UIKeys.FILM_CONTROLLER_KEYS_CATEGORY;

        Supplier<Boolean> hasActor = () -> this.getCurrentEntity() != null;
        Supplier<Boolean> hasTwoOrMoreReplays = () -> this.panel.getData() != null && this.panel.getData().replays.getList().size() >= 2;

        this.keys().register(Keys.FILM_CONTROLLER_START_RECORDING, this::pickRecording).active(hasActor).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_INSERT_FRAME, () ->
        {
            this.insertFrame();
            UIUtils.playClick();
        }).active(() -> hasActor.get() && !this.isMouseOverProperties()).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_TOGGLE_CONTROL, this::toggleControl).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_TOGGLE_ORBIT_MODE, this::toggleOrbitMode).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_TELEPORT_ORBIT, this::teleportOrbitPivotToReplay).strict().active(() -> this.getPovMode() == CAMERA_MODE_ORBIT).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_ATTACH_ORBIT, () ->
        {
            this.toggleOrbitAttachment();
            UIUtils.playClick();
        }).strict().active(() -> this.getPovMode() == CAMERA_MODE_ORBIT).category(category);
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
        this.keys().register(Keys.FILM_CONTROLLER_PREV_REPLAY, () -> this.switchReplay(-1)).active(hasTwoOrMoreReplays).category(category);
        this.keys().register(Keys.FILM_CONTROLLER_NEXT_REPLAY, () -> this.switchReplay(1)).active(hasTwoOrMoreReplays).category(category);

        /* Strict, so Shift + number layer switching over the dope sheet isn't shadowed. The number
         * row is spoken for while puppeteering (digits switch the controller's mouse modes) and
         * during a live gizmo operation (digits feed its typed numeric input), hence the gate. */
        Supplier<Boolean> numberRowFree = () -> !this.canControl() && !Gizmo.INSTANCE.isEditing();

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

    private void toggleMousePointer(boolean disable)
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

    private int getTick()
    {
        return this.panel.getCursor();
    }

    private Replay getReplay()
    {
        return this.panel.replayEditor.getReplay();
    }

    private int getCurrentReplayIndex()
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
        return this.stencil;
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

        BBSSettings.editorCameraMode.set(this.pov);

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

        if (this.controlled != null || !this.panel.isFlying() || (mode != CAMERA_MODE_CAMERA && mode != CAMERA_MODE_ORBIT))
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

        if (this.controlled == null)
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

    private int getMouseMode()
    {
        return this.mouseMode % 6;
    }

    private void setMouseMode(int mode)
    {
        this.mouseMode = mode;

        if (this.controlled != null)
        {
            /* Restore value of the mouse stick */
            int index = this.getMouseMode() - 1;

            if (index >= 0)
            {
                float[] variables = this.controlled.getExtraVariables();

                this.mouseStick.set(variables[index * 2 + 1], variables[index * 2]);
            }
        }
    }

    private boolean isMouseLookMode()
    {
        return this.getMouseMode() == 0;
    }

    public void createEntities()
    {
        this.stopRecording();

        if (this.controlled != null)
        {
            this.toggleControl();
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

    /* Character control state */

    public IEntity getControlled()
    {
        return this.controlled;
    }

    public boolean isControlling()
    {
        return this.controlled != null;
    }

    public void toggleControl()
    {
        this.getContext().unfocus();

        if (this.controlled != null)
        {
            this.disposePuppet();
            this.controlled = null;
        }
        else if (this.panel.replayEditor.replaysList.replays.isSelected())
        {
            IEntity entity = this.getCurrentEntity();

            if (entity != null)
            {
                this.controlled = entity;
                this.createPuppet(entity);
            }
        }

        this.setMouseMode(this.mouseMode);
        this.toggleMousePointer(this.controlled != null);

        if (this.controlled == null && this.recording)
        {
            this.stopRecording();
        }
    }

    /**
     * Spawn a client side {@link PuppetActorEntity} at the actor's current
     * transform. It is never added to the world nor sent to the server: the
     * controller ticks it manually every client tick (see {@link #stepPuppet()})
     * and mirrors its movement back onto the actor's stub entity. This is what
     * lets the actor walk, jump and collide with the world using vanilla physics
     * without moving the real player or needing the mod on the server.
     */
    private void createPuppet(IEntity actor)
    {
        World world = MinecraftClient.getInstance().world;

        this.puppet = new PuppetActorEntity(world);
        this.puppet.refreshPositionAndAngles(actor.getX(), actor.getY(), actor.getZ(), actor.getYaw(), actor.getPitch());
        this.puppet.setHeadYaw(actor.getHeadYaw());
        this.puppet.setBodyYaw(actor.getBodyYaw());
        this.puppet.setVelocity(actor.getVelocity());
        this.puppet.setOnGround(actor.isOnGround());

        /* Prime the previous rotation so the first frame doesn't interpolate from zero */
        this.puppet.prevYaw = this.puppet.getYaw();
        this.puppet.prevPitch = this.puppet.getPitch();
        this.puppet.prevHeadYaw = this.puppet.headYaw;
        this.puppet.prevBodyYaw = this.puppet.bodyYaw;
    }

    private void disposePuppet()
    {
        if (this.puppet != null)
        {
            this.puppet.discard();
            this.puppet = null;
        }
    }

    /**
     * Advance the physics puppet one tick from the current keyboard state and
     * mirror the result onto the controlled actor's stub entity. Runs before the
     * recording pass so the fresh transform is what gets keyframed.
     */
    private void stepPuppet()
    {
        if (this.puppet == null || this.controlled == null)
        {
            return;
        }

        boolean w = Window.isKeyPressed(GLFW.GLFW_KEY_W);
        boolean s = Window.isKeyPressed(GLFW.GLFW_KEY_S);
        boolean a = Window.isKeyPressed(GLFW.GLFW_KEY_A);
        boolean d = Window.isKeyPressed(GLFW.GLFW_KEY_D);
        boolean jump = Window.isKeyPressed(GLFW.GLFW_KEY_SPACE);
        boolean sneak = Window.isKeyPressed(GLFW.GLFW_KEY_LEFT_SHIFT);
        boolean sprintKey = Window.isKeyPressed(GLFW.GLFW_KEY_LEFT_CONTROL);

        /* Sideways is positive to the left, matching vanilla's KeyboardInput */
        float forward = w == s ? 0F : (w ? 1F : -1F);
        float sideways = a == d ? 0F : (a ? 1F : -1F);
        boolean sprinting = sprintKey && forward > 0F && !sneak;

        if (sneak)
        {
            forward *= 0.3F;
            sideways *= 0.3F;
        }

        this.puppet.setMovementInput(forward, sideways, jump, sneak, sprinting);

        /* Snapshot the previous transform before ticking, exactly as
         * ClientWorld.tickEntity() does. Calling tick() directly bypasses that,
         * which would freeze prevX/Y/Z at spawn and make the actor jitter instead
         * of translating (rotation is unaffected because it is mirrored live). */
        this.puppet.resetPosition();
        this.puppet.tick();

        IEntity ghost = this.puppet.getEntity();
        double dx = ghost.getX() - ghost.getPrevX();
        double dz = ghost.getZ() - ghost.getPrevZ();

        /* Head follows the look. Body yaw is turned toward the movement heading and
         * clamped to within ~50 degrees of the look by vanilla LivingEntity.tick()
         * (turnHead) — the same logic the real player used — so it must NOT be
         * overwritten here, otherwise the head can never rotate relative to the body. */
        this.puppet.setHeadYaw(this.puppet.getYaw());

        /* The film controller skips its own update for the controlled entity, so
         * mirror the puppet's kinematics and advance the actor's animation here */
        this.controlled.copyMovement(ghost);

        float speed = Math.min((float) Math.sqrt(dx * dx + dz * dz) * 4F, 1F);

        this.controlled.getLimbAnimator().updateLimbs(speed, 0.4F);
        this.controlled.setAge(this.controlled.getAge() + 1);

        Form form = this.controlled.getForm();

        if (form != null)
        {
            form.update(this.controlled);
        }
    }

    private boolean canControl()
    {
        UIContext context = this.getContext();

        return this.controlled != null && context != null && !UIOverlay.has(context);
    }

    /* Recording */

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
        return this.recording;
    }

    public int getRecordingCountdown()
    {
        return this.recordingCountdown;
    }

    public List<String> getRecordingGroups()
    {
        return this.recordingGroups;
    }

    public void startRecording(List<String> groups)
    {
        if (groups != null && groups.contains("outside"))
        {
            MinecraftClient.getInstance().setScreen(null);

            Replay replay = this.panel.replayEditor.getReplay();
            int index = this.panel.getData().replays.getList().indexOf(replay);

            if (index >= 0)
            {
                BBSModClient.getFilms().startRecording(this.panel.getData(), index, this.panel.getCursor());
            }

            return;
        }

        this.recordingTick = this.getTick();
        this.recording = true;
        this.recordingCountdown = Math.max(0, TimeUtils.toTick(BBSSettings.recordingCountdown.get()));
        this.recordingGroups = groups;

        this.recordingOld = this.getReplay().props.toData();

        if (groups != null)
        {
            if (groups.contains(ReplayProperties.GROUP_LEFT_STICK))
            {
                this.setMouseMode(1);
            }
            else if (groups.contains(ReplayProperties.GROUP_RIGHT_STICK))
            {
                this.setMouseMode(2);
            }
            else if (groups.contains(ReplayProperties.GROUP_TRIGGERS))
            {
                this.setMouseMode(3);
            }
            else if (groups.contains(ReplayProperties.GROUP_EXTRA1))
            {
                this.setMouseMode(4);
            }
            else if (groups.contains(ReplayProperties.GROUP_EXTRA2))
            {
                this.setMouseMode(5);
            }
            else
            {
                this.setMouseMode(0);
            }
        }

        if (this.controlled == null)
        {
            this.toggleControl();
        }

        this.toggleMousePointer(this.controlled != null);
    }

    public void stopRecording()
    {
        if (!this.recording)
        {
            return;
        }

        this.recording = false;
        this.recordingGroups = null;

        if (this.controlled != null)
        {
            this.toggleControl();
        }

        this.panel.setCursor(this.recordingTick);

        if (this.panel.getRunner().isRunning())
        {
            this.panel.togglePlayback();
        }

        if (this.recordingCountdown > 0)
        {
            return;
        }

        Replay replay = this.getReplay();

        if (replay != null && this.recordingOld != null)
        {
            for (KeyframeChannel<?> channel : replay.props.getTracks())
            {
                channel.simplify();
            }

            BaseType newData = replay.props.toData();

            replay.props.fromData(this.recordingOld);
            replay.props.preNotify();
            replay.props.fromData(newData);
            replay.props.postNotify();

            /* Recording creates tracks, so their rows must (re)appear */
            this.panel.getEditorState().markTracksChanged();

            this.recordingOld = null;
        }

        this.setMouseMode(0);
    }

    /* Input handling */

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        /* Locked flight owns the mouse: swallow every click so nothing in the UI reacts */
        if (this.canControl() || this.isCursorLockedFlight())
        {
            return true;
        }

        boolean gizmoShown = this.canShowGizmo();

        /* Gizmo handles beat everything (rendered on top). The trackball
         * sphere is deferred to the very end so its flat screen disc doesn't
         * override actor markers and the viewport's other picks. Both are gated
         * on the gizmo actually being shown — otherwise the sphere grabs clicks
         * even with no bone selected (nothing rendered). */
        if (gizmoShown && this.gizmo.mouseClickedHandle(context))
        {
            return true;
        }

        /* Alt pick the replay */
        if (context.mouseButton == 0 && this.hoveredReplayIndex >= 0)
        {
            this.pickReplay(this.hoveredReplayIndex);

            return true;
        }

        if (gizmoShown && this.gizmo.mouseClickedSphere(context))
        {
            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public StencilFormFramebuffer getGizmoStencil()
    {
        return this.stencil;
    }

    @Override
    public Matrix4f getGizmoProjection()
    {
        return this.panel.lastProjection;
    }

    @Override
    public Area getGizmoArea()
    {
        return this.panel.preview.getViewport();
    }

    @Override
    public boolean startGizmo(UIContext context, int stencilIndex)
    {
        float gizmoTransition = this.isPlaying() ? context.getTransition() : 0F;

        return UIReplaysEditorUtils.startFilmGizmo(this.panel, context, stencilIndex, gizmoTransition);
    }

    @Override
    public void pickGizmoForm(UIContext context, Form form, String bone)
    {
        this.panel.replayEditor.pickForm(form, bone);
    }

    private void pickReplay(int index)
    {
        this.panel.replayEditor.setReplay(this.panel.getData().replays.getList().get(index));

        if (!this.panel.isReplayMode())
        {
            this.panel.showPanel(this.panel.replayEditor);
        }
    }

    public void stopGizmoInteraction()
    {
        this.gizmo.stop();
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        if (this.canControl() || this.isCursorLockedFlight())
        {
            return true;
        }

        boolean consumed = this.gizmo.mouseReleased(context);

        this.stopGizmoInteraction();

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
        if (this.canControl())
        {
            if (this.isControlling() && context.isPressed(GLFW.GLFW_KEY_ESCAPE))
            {
                this.toggleControl();
                UIUtils.playClick();

                return true;
            }
            else if (context.getKeyAction() == KeyAction.PRESSED && context.getKeyCode() >= GLFW.GLFW_KEY_1 && context.getKeyCode() <= GLFW.GLFW_KEY_6)
            {
                /* Switch mouse input mode */
                this.setMouseMode(context.getKeyCode() - GLFW.GLFW_KEY_1);

                return true;
            }

            InputUtil.Key utilKey = InputUtil.fromKeyCode(context.getKeyCode(), context.getScanCode());

            if (this.canControlWithKeyboard(utilKey))
            {
                return true;
            }
        }

        return super.subKeyPressed(context);
    }

    private boolean canControlWithKeyboard(InputUtil.Key utilKey)
    {
        GameOptions options = MinecraftClient.getInstance().options;

        return options.forwardKey.getDefaultKey() == utilKey
            || options.backKey.getDefaultKey() == utilKey
            || options.leftKey.getDefaultKey() == utilKey
            || options.rightKey.getDefaultKey() == utilKey
            || options.sneakKey.getDefaultKey() == utilKey
            || options.sprintKey.getDefaultKey() == utilKey
            || options.jumpKey.getDefaultKey() == utilKey;
    }

    public void pickRecording()
    {
        if (this.panel.replayEditor.getReplay() == null)
        {
            return;
        }

        if (this.recording)
        {
            this.stopRecording();

            return;
        }

        this.toggleMousePointer(false);

        UIRecordOverlayPanel panel = new UIRecordOverlayPanel(
            UIKeys.FILM_CONTROLLER_RECORD_TITLE,
            UIKeys.FILM_CONTROLLER_RECORD_DESCRIPTION,
            this::startRecording
        );
        UIIcon icon = new UIIcon(Icons.UPLOAD, (b) -> panel.submit(Arrays.asList("outside")));

        icon.tooltip(UIKeys.FILM_GROUPS_OUTSIDE);
        panel.bar.add(icon);
        panel.keys().register(Keys.RECORDING_GROUP_OUTSIDE, icon::clickItself);

        UIOverlay.addOverlay(this.getContext(), panel);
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
        if (this.controlled != null)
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

    public void insertFrame()
    {
        Replay replay = this.getReplay();

        if (replay == null)
        {
            return;
        }

        if (Window.isCtrlPressed())
        {
            this.toggleMousePointer(false);

            UIRecordOverlayPanel panel = new UIRecordOverlayPanel(
                UIKeys.FILM_CONTROLLER_INSERT_FRAME_TITLE,
                UIKeys.FILM_CONTROLLER_INSERT_FRAME_DESCRIPTION,
                (groups) -> this.recordFrame(replay, groups)
            );

            panel.onClose((event) -> this.toggleMousePointer(this.controlled != null));

            UIOverlay.addOverlay(this.getContext(), panel);
        }
        else
        {
            this.recordFrame(replay, this.currentRecordingGroups());
        }
    }

    /** The property groups to record for the current control mode: position + rotation, or the active stick/trigger channel. */
    private List<String> currentRecordingGroups()
    {
        if (this.mouseMode == 1) return Collections.singletonList(ReplayProperties.GROUP_LEFT_STICK);
        else if (this.mouseMode == 2) return Collections.singletonList(ReplayProperties.GROUP_RIGHT_STICK);
        else if (this.mouseMode == 3) return Collections.singletonList(ReplayProperties.GROUP_TRIGGERS);
        else if (this.mouseMode == 4) return Collections.singletonList(ReplayProperties.GROUP_EXTRA1);
        else if (this.mouseMode == 5) return Collections.singletonList(ReplayProperties.GROUP_EXTRA2);

        return Arrays.asList(ReplayProperties.GROUP_POSITION, ReplayProperties.GROUP_ROTATION);
    }

    /**
     * Record a frame of the entity's state into the replay's property tracks.
     * Recording creates tracks as needed, and the dope sheet only lists
     * existing tracks — so rebuild it when new ones appeared. Keyframes on
     * already-listed tracks show up without a rebuild, which keeps the
     * every-tick instant-keyframes path cheap.
     */
    private void recordFrame(Replay replay, List<String> groups)
    {
        int tracked = replay.props.getTracks().size();

        BaseValue.edit(replay.props, (keyframes) ->
        {
            keyframes.record(this.getTick(), this.getCurrentEntity(), groups);
        });

        if (replay.props.getTracks().size() != tracked)
        {
            this.panel.getEditorState().markTracksChanged();
        }
    }

    /* Update */

    public void update()
    {
        Film film = this.panel.getData();

        if (film == null)
        {
            return;
        }

        RunnerCameraController runner = this.panel.getRunner();

        this.handleRecording(runner);

        if (this.canControl())
        {
            this.stepPuppet();
        }

        if (this.editorController != null)
        {
            this.editorController.update();
        }

        if (this.canControl())
        {
            this.updateControls();
        }
    }

    private void handleRecording(RunnerCameraController runner)
    {
        if (this.recording)
        {
            if (this.recordingCountdown > 0)
            {
                this.recordingCountdown -= 1;

                if (this.recordingCountdown <= 0)
                {
                    this.panel.togglePlayback();
                }
            }

            if (this.recordingCountdown <= 0)
            {
                boolean stopped = !runner.isRunning();

                if (BBSSettings.editorLoop.get())
                {
                    Vector2i loop = this.panel.getLoopingRange();
                    int min = loop.x;
                    int max = loop.y;
                    int ticks = this.panel.getCursor();

                    if (min >= 0 && max >= 0 && min < max && (ticks >= max - 1 || ticks < min) || stopped)
                    {
                        this.stopRecording();
                    }
                }
                else if (stopped)
                {
                    this.stopRecording();
                }
            }
        }
    }

    private void updateControls()
    {
        IEntity controller = this.controlled;

        /* Roll the previous extra variables so stick channels interpolate from
         * last tick's value while controlling (the stub's own update is skipped) */
        float[] extraVariables = controller.getExtraVariables();
        float[] prevExtraVariables = controller.getPrevExtraVariables();

        System.arraycopy(extraVariables, 0, prevExtraVariables, 0, extraVariables.length);

        if (!this.isMouseLookMode())
        {
            int index = this.getMouseMode() - 1;

            extraVariables[index * 2] = this.mouseStick.y;
            extraVariables[index * 2 + 1] = this.mouseStick.x;
        }

        this.recordControlFrame();
    }

    /**
     * Overwrite the controlled actor's properties from its live movement each tick, so controlling
     * an actor edits the replay without pressing "I". With auto-key off it sets the plain static
     * values; with auto-key on it writes keyframes at the playhead (creating tracks, overriding the
     * keyframe at the cursor / recording along the timeline as it plays). Skipped during a formal
     * recording, which drives the tracks itself. Continuous per-tick edits merge into a single undo
     * step through the film's undo handler, exactly like dragging a field.
     */
    private void recordControlFrame()
    {
        if (this.controlled == null || this.recording)
        {
            return;
        }

        Replay replay = this.getReplay();

        if (replay == null)
        {
            return;
        }

        int tracked = replay.props.getTracks().size();

        replay.props.record(this.getTick(), this.controlled, this.currentRecordingGroups(), !this.panel.isAutoKey());

        /* Auto-key just created new tracks (dope sheet only lists existing ones) */
        if (replay.props.getTracks().size() != tracked)
        {
            this.panel.getEditorState().markTracksChanged();
        }
    }

    /* Render */

    public void renderHUD(UIContext context, Area area)
    {
        FontRenderer font = context.batcher.getFont();
        int mode = this.getMouseMode();

        if (this.controlled != null)
        {
            /* Render helpful guides for sticks and triggers controls */
            if (mode > 0)
            {
                String label = UIKeys.FILM_GROUPS_LEFT_STICK.get();

                if (mode == 2)
                {
                    label = UIKeys.FILM_GROUPS_RIGHT_STICK.get();
                }
                else if (mode == 3)
                {
                    label = UIKeys.FILM_GROUPS_TRIGGERS.get();
                }
                else if (mode == 4)
                {
                    label = UIKeys.FILM_GROUPS_EXTRA_1.get();
                }
                else if (mode == 5)
                {
                    label = UIKeys.FILM_GROUPS_EXTRA_2.get();
                }

                context.batcher.textCard(label, area.x + 5, area.ey() - 5 - font.getHeight(), Colors.WHITE, BBSColors.primaryColor(Colors.A100));

                int ww = (int) (Math.min(area.w, area.h) * 0.75F);
                int hh = ww;
                int x = area.x + (area.w - ww) / 2;
                int y = area.y + (area.h - hh) / 2;
                int color = Colors.setA(Colors.WHITE, 0.5F);

                context.batcher.outline(x, y, x + ww, y + hh, color);

                int bx = area.x + area.w / 2 + (int) ((this.mouseStick.y) * ww / 2);
                int by = area.y + area.h / 2 + (int) ((this.mouseStick.x) * hh / 2);

                context.batcher.box(bx - 4, by - 4, bx + 4, by + 4, color);
            }
        }

        /* Render recording overlay */
        if (this.recording)
        {
            int x = area.x + 5 + 16;
            int y = area.y + 5;

            context.batcher.icon(Icons.SPHERE, Colors.RED | Colors.A100, x, y, 1F, 0F);

            if (this.recordingCountdown <= 0)
            {
                context.batcher.textCard(UIKeys.FILM_CONTROLLER_TICKS.format(this.getTick()).get(), x + 3, y + 4, Colors.WHITE, Colors.A50);
            }
            else
            {
                context.batcher.textCard(String.valueOf(this.recordingCountdown / 20F), x + 3, y + 4, Colors.WHITE, Colors.A50);
            }
        }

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
         * correctly (see Gizmo#renderInterface). */
        if (this.canShowGizmo())
        {
            this.gizmo.renderGizmo(context);
        }

        this.renderPickingPreview(context, area);

        this.orbit.handleOrbiting(context);
    }

    private void renderPickingPreview(UIContext context, Area area)
    {
        if (this.panel.isFlying() || this.worldRenderContext == null)
        {
            return;
        }

        boolean altPressed = Window.isAltPressed();

        RenderSystem.depthFunc(GL11.GL_LESS);

        /* Cache the global stuff */
        MatrixStackUtils.cacheMatrices();

        RenderSystem.setProjectionMatrix(this.panel.lastProjection, VertexSorter.BY_Z);
        RenderSystem.setInverseViewRotationMatrix(new Matrix3f(this.panel.lastView).invert());

        /* Render the stencil */
        MatrixStack worldStack = this.worldRenderContext.matrixStack();

        worldStack.push();
        worldStack.loadIdentity();
        MatrixStackUtils.multiply(worldStack, this.panel.lastView);
        this.renderStencil(this.worldRenderContext, this.getContext(), altPressed);
        worldStack.pop();

        /* Return back to orthographic projection */
        MatrixStackUtils.restoreMatrices();

        RenderSystem.depthFunc(GL11.GL_ALWAYS);

        this.hoveredReplayIndex = -1;

        if (this.canShowGizmo())
        {
            this.gizmo.update(context);
            this.gizmo.renderSphereHighlight(context);
        }

        if (!this.stencil.hasPicked())
        {
            return;
        }

        int index = this.stencil.getIndex();
        Texture texture = this.stencil.getFramebuffer().getMainTexture();
        Pair<Form, String> pair = this.stencil.getPicked();
        int w = texture.width;
        int h = texture.height;

        ShaderProgram previewProgram = BBSShaders.getPickerPreviewProgram();
        Supplier<ShaderProgram> getPickerPreviewProgram = BBSShaders::getPickerPreviewProgram;
        GlUniform target = previewProgram.getUniform("Target");

        if (target != null)
        {
            target.set(index);
        }

        GlUniform highlight = previewProgram.getUniform("HighlightColor");

        if (highlight != null)
        {
            int color = BBSSettings.stencilHighlightColor.get();
            highlight.set(Colors.getR(color), Colors.getG(color), Colors.getB(color), Colors.getA(color));
        }

        RenderSystem.enableBlend();
        context.batcher.texturedBox(getPickerPreviewProgram, texture.id, Colors.WHITE, area.x, area.y, area.w, area.h, 0, h, w, 0, w, h);

        if (altPressed)
        {
            int selectedReplayIndex = this.getCurrentReplayIndex();
            int stencilIndex = index - REPLAY_STENCIL_OFFSET;

            if (stencilIndex >= 0 && stencilIndex < this.panel.getData().replays.getList().size() && stencilIndex != selectedReplayIndex)
            {
                this.hoveredReplayIndex = stencilIndex;

                String label = this.panel.getData().replays.getList().get(stencilIndex).getName();

                context.batcher.hoverLabel(context, area, label);
            }
            else if (pair != null && pair.a != null)
            {
                String label = pair.a.getFormIdOrName();

                if (!pair.b.isEmpty())
                {
                    label += " - " + pair.b;
                }

                context.batcher.hoverLabel(context, area, label);
            }
        }
        else if (pair != null && pair.a != null)
        {
            String label = pair.a.getFormIdOrName();

            if (!pair.b.isEmpty())
            {
                label += " - " + pair.b;
            }

            context.batcher.hoverLabel(context, area, label);
        }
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
        this.worldRenderContext = context;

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

        if (this.canControl())
        {
            if (this.isMouseLookMode() && this.puppet != null)
            {
                float cursorDeltaX = (x - this.lastMouse.x) / 2F;
                float cursorDeltaY = (y - this.lastMouse.y) / 2F;

                /* Drive the puppet's look and live-mirror it onto the actor so the
                 * rotation stays smooth between ticks */
                this.puppet.changeLookDirection(cursorDeltaX, cursorDeltaY);
                this.puppet.setHeadYaw(this.puppet.getYaw());

                this.controlled.setYaw(this.puppet.getYaw());
                this.controlled.setHeadYaw(this.puppet.getYaw());
                this.controlled.setPitch(this.puppet.getPitch());
            }
            else
            {
                /* Control sticks and triggers variables */
                float sensitivity = 100F;

                float xx = (y - this.lastMouse.y) / sensitivity;
                float yy = (x - this.lastMouse.x) / sensitivity;

                this.mouseStick.add(xx, yy);
                this.mouseStick.x = MathUtils.clamp(this.mouseStick.x, -1F, 1F);
                this.mouseStick.y = MathUtils.clamp(this.mouseStick.y, -1F, 1F);
            }
        }
        else if (this.isCursorLockedFlight())
        {
            /* Continuous flight look: every mouse movement drives the camera with no held
             * button needed. In camera mode RMB still rolls and MMB still changes FOV —
             * polled straight from GLFW since the cursor is disabled and no UI drag can
             * start. The raw pixel delta is converted to GUI space so it keeps the old drag
             * feel and the editor camera angle-speed setting stays meaningful. */
            if (this.flightLookPrimed)
            {
                double scale = MinecraftClient.getInstance().getWindow().getScaleFactor();
                float dx = (float) ((x - this.lastMouse.x) / scale);
                float dy = (float) ((y - this.lastMouse.y) / scale);

                /* Roll and FOV belong to the camera work: orbit flight is pure navigation,
                 * and the orbit rig has nowhere to put either, so both buttons stay inert */
                int button = this.getPovMode() != CAMERA_MODE_CAMERA ? -1
                    : (Window.isMouseButtonPressed(GLFW.GLFW_MOUSE_BUTTON_RIGHT) ? 1
                    : (Window.isMouseButtonPressed(GLFW.GLFW_MOUSE_BUTTON_MIDDLE) ? 2 : -1));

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
     * Whether the film viewport gizmo edits the replay's own placement (position + yaw)
     * rather than a form bone/anchor: the Entity properties tab is up, we're in replay
     * mode, and a scene entity exists. It takes priority over the form gizmo.
     */
    public boolean isEntityGizmo()
    {
        return this.panel.parameters.isEntityTabActive()
            && this.panel.isReplayMode()
            && this.getCurrentEntity() != null;
    }

    public Pair<String, TransformSpace> getBone()
    {
        /* The entity gizmo owns no model bone — it drags the whole replay */
        if (this.isEntityGizmo())
        {
            return null;
        }

        UIFilmFormEditor formEditor = this.panel.getActiveFormEditor();

        return formEditor != null ? formEditor.getBone() : null;
    }

    /** Whether the selected keyframe is the form's anchor track, so its transform gets a gizmo. */
    public boolean isAnchorGizmo()
    {
        /* The entity gizmo is a distinct mode; it's not the anchor */
        if (this.isEntityGizmo())
        {
            return false;
        }

        /* In replay mode the inline form editor drives the gizmo: its anchor tab (when
         * active) uses the anchor path, every other tab a bone/form transform */
        UIFilmFormEditor formEditor = this.panel.getActiveFormEditor();

        return formEditor != null && formEditor.isAnchorPanelActive();
    }

    public TransformSpace getAnchorSpace()
    {
        UIFilmFormEditor formEditor = this.panel.getActiveFormEditor();

        return formEditor != null ? formEditor.getAnchorSpace() : TransformSpace.PARENT;
    }

    /**
     * Whether the preview gizmo is actually drawn right now — the same gate the
     * renderer uses ({@link BaseFilmController#render}): axes enabled, not
     * recording, and a bone selected. The gizmo interaction must honour it, or
     * its trackball sphere keeps grabbing clicks (and blocking actor markers)
     * after a keyframe is deselected and nothing is rendered.
     */
    private boolean canShowGizmo()
    {
        return UIBaseMenu.shouldRenderAxes() && !this.isRecording() && (this.getBone() != null || this.isAnchorGizmo() || this.isEntityGizmo());
    }

    private void renderStencil(WorldRenderContext renderContext, UIContext context, boolean altPressed)
    {
        Area viewport = this.panel.preview.getViewport();

        if (!viewport.isInside(context) || this.controlled != null)
        {
            this.stencil.clearPicking();

            return;
        }

        IEntity entity = this.getCurrentEntity();

        if ((entity == null || (this.pov == CAMERA_MODE_FIRST_PERSON && entity == this.getCurrentEntity())) && !altPressed)
        {
            return;
        }

        this.ensureStencilFramebuffer();

        /* Match the visual gizmo's on-screen size compensation (see
         * Gizmo#setViewportScale) so the pick handles line up with what is drawn. */
        Gizmo.INSTANCE.setViewportScale(context.menu.height / (float) viewport.h);

        boolean isPlaying = this.isPlaying();
        Texture mainTexture = this.stencil.getFramebuffer().getMainTexture();

        this.stencilMap.setup();
        this.stencil.apply();

        /* Same per-pass matrix cache as the visual render (the pose is frozen here too) */
        FrameMatrixCache.begin();

        try
        {
            if (altPressed)
            {
                List<Replay> replays = this.panel.getData().replays.getList();
                int selectedReplayIndex = this.getCurrentReplayIndex();
                Pair<String, TransformSpace> bone = this.getBone();

                for (Map.Entry<Integer, IEntity> entry : this.getEntities().entrySet())
                {
                    Replay replay = CollectionUtils.getSafe(replays, entry.getKey());

                    if (replay == null)
                    {
                        continue;
                    }

                    FilmControllerContext filmContext = FilmControllerContext.instance
                        .setup(this.getEntities(), entry.getValue(), replay, renderContext)
                        .transition(isPlaying ? renderContext.tickDelta() : 0)
                        .stencil(this.stencilMap)
                        .relative(replay.relative.get());

                    if (entry.getKey() == selectedReplayIndex)
                    {
                        this.stencilMap.objectIndex = replays.size() + REPLAY_STENCIL_OFFSET;
                        this.stencilMap.setIncrement(true);

                        filmContext
                            .bone(bone == null ? null : bone.a, bone == null ? TransformSpace.PARENT : bone.b)
                            .anchorGizmo(this.isAnchorGizmo(), this.getAnchorSpace())
                            .entityGizmo(this.isEntityGizmo());
                    }
                    else
                    {
                        this.stencilMap.objectIndex = entry.getKey() + REPLAY_STENCIL_OFFSET;
                        this.stencilMap.setIncrement(false);
                    }

                    BaseFilmController.renderEntity(filmContext);
                }
            }
            else
            {
                Replay replay = this.panel.replayEditor.getReplay();
                Pair<String, TransformSpace> bone = this.getBone();

                this.stencilMap.setIncrement(true);

                BaseFilmController.renderEntity(FilmControllerContext.instance
                    .setup(this.getEntities(), entity, replay, renderContext)
                    .transition(isPlaying ? renderContext.tickDelta() : 0)
                    .stencil(this.stencilMap)
                    .relative(replay.relative.get())
                    .bone(bone == null ? null : bone.a, bone == null ? TransformSpace.PARENT : bone.b)
                    .anchorGizmo(this.isAnchorGizmo(), this.getAnchorSpace())
                    .entityGizmo(this.isEntityGizmo()));
            }
        }
        finally
        {
            FrameMatrixCache.end();
        }

        int x = (int) ((context.mouseX - viewport.x) / (float) viewport.w * mainTexture.width);
        int y = (int) ((1F - (context.mouseY - viewport.y) / (float) viewport.h) * mainTexture.height);

        this.stencil.pick(x, y);
        this.stencil.unbind(this.stencilMap);

        MinecraftClient.getInstance().getFramebuffer().beginWrite(true);
    }

    private void ensureStencilFramebuffer()
    {
        this.stencil.setup(Link.bbs("stencil_film"));

        Texture mainTexture = this.stencil.getFramebuffer().getMainTexture();
        int w = BBSRendering.getVideoWidth();
        int h = BBSRendering.getVideoHeight();

        if (mainTexture.width != w || mainTexture.height != h)
        {
            this.stencil.resizeGUI(w, h);
        }
    }
}
