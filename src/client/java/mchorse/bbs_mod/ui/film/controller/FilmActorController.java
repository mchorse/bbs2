package mchorse.bbs_mod.ui.film.controller;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.controller.RunnerCameraController;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.entity.PuppetActorEntity;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayProperties;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.replays.UIRecordOverlayPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyAction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.util.InputUtil;
import net.minecraft.world.World;
import org.joml.Vector2f;
import org.joml.Vector2i;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Actor puppeteering and in-editor replay recording. Taking control of a scene actor spawns
 * a client-side {@link PuppetActorEntity} that the controller ticks with vanilla physics and
 * mirrors back onto the actor (so it walks/jumps/collides without moving the player or needing
 * the mod on the server); the mouse drives its look or, in stick/trigger modes, its extra
 * control variables. Recording writes those live values into the replay's property tracks —
 * either continuously while controlling (a per-tick edit), a single frame on "I", or a formal
 * timed recording pass.
 *
 * <p>Control and recording are one unit because they share {@code controlled}/{@code mouseMode}
 * and {@code toggleControl} drives both. The owning {@link UIFilmController} keeps the mouse
 * pointer toggle and the shared {@code lastMouse} (also used by flight look), the render/update/
 * input entry points that delegate here, and thin getters that {@code FilmEditorController} reads.</p>
 */
public class FilmActorController
{
    private final UIFilmController controller;

    private IEntity controlled;
    private PuppetActorEntity puppet;
    private int mouseMode;
    private final Vector2f mouseStick = new Vector2f();

    /* Recording state */
    private int recordingTick;
    private boolean recording;
    private int recordingCountdown;
    private List<String> recordingGroups;
    private BaseType recordingOld;

    public FilmActorController(UIFilmController controller)
    {
        this.controller = controller;
    }

    private int getTick()
    {
        return this.controller.panel.getCursor();
    }

    private Replay getReplay()
    {
        return this.controller.panel.replayEditor.getReplay();
    }

    /* Mouse control mode */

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
        this.controller.getContext().unfocus();

        if (this.controlled != null)
        {
            this.disposePuppet();
            this.controlled = null;
        }
        else if (this.controller.panel.replayEditor.replaysList.replays.isSelected())
        {
            IEntity entity = this.controller.getCurrentEntity();

            if (entity != null)
            {
                this.controlled = entity;
                this.createPuppet(entity);
            }
        }

        this.setMouseMode(this.mouseMode);
        this.controller.toggleMousePointer(this.controlled != null);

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
    public void stepPuppet()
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

    public boolean canControl()
    {
        UIContext context = this.controller.getContext();

        return this.controlled != null && context != null && !UIOverlay.has(context);
    }

    /* Recording */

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

            Replay replay = this.controller.panel.replayEditor.getReplay();
            int index = this.controller.panel.getData().replays.getList().indexOf(replay);

            if (index >= 0)
            {
                BBSModClient.getFilms().startRecording(this.controller.panel.getData(), index, this.controller.panel.getCursor());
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

        this.controller.toggleMousePointer(this.controlled != null);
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

        this.controller.panel.setCursor(this.recordingTick);

        if (this.controller.panel.getRunner().isRunning())
        {
            this.controller.panel.togglePlayback();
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
            this.controller.panel.getEditorState().markTracksChanged();

            this.recordingOld = null;
        }

        this.setMouseMode(0);
    }

    public void pickRecording()
    {
        if (this.controller.panel.replayEditor.getReplay() == null)
        {
            return;
        }

        if (this.recording)
        {
            this.stopRecording();

            return;
        }

        this.controller.toggleMousePointer(false);

        UIRecordOverlayPanel panel = new UIRecordOverlayPanel(
            UIKeys.FILM_CONTROLLER_RECORD_TITLE,
            UIKeys.FILM_CONTROLLER_RECORD_DESCRIPTION,
            this::startRecording
        );
        UIIcon icon = new UIIcon(Icons.UPLOAD, (b) -> panel.submit(Arrays.asList("outside")));

        icon.tooltip(UIKeys.FILM_GROUPS_OUTSIDE);
        panel.bar.add(icon);
        panel.keys().register(Keys.RECORDING_GROUP_OUTSIDE, icon::clickItself);

        UIOverlay.addOverlay(this.controller.getContext(), panel);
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
            this.controller.toggleMousePointer(false);

            UIRecordOverlayPanel panel = new UIRecordOverlayPanel(
                UIKeys.FILM_CONTROLLER_INSERT_FRAME_TITLE,
                UIKeys.FILM_CONTROLLER_INSERT_FRAME_DESCRIPTION,
                (groups) -> this.recordFrame(replay, groups)
            );

            panel.onClose((event) -> this.controller.toggleMousePointer(this.controlled != null));

            UIOverlay.addOverlay(this.controller.getContext(), panel);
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
            keyframes.record(this.getTick(), this.controller.getCurrentEntity(), groups);
        });

        if (replay.props.getTracks().size() != tracked)
        {
            this.controller.panel.getEditorState().markTracksChanged();
        }
    }

    /* Update (driven by the controller's update loop) */

    public void handleRecording(RunnerCameraController runner)
    {
        if (this.recording)
        {
            if (this.recordingCountdown > 0)
            {
                this.recordingCountdown -= 1;

                if (this.recordingCountdown <= 0)
                {
                    this.controller.panel.togglePlayback();
                }
            }

            if (this.recordingCountdown <= 0)
            {
                boolean stopped = !runner.isRunning();

                if (BBSSettings.editorLoop.get())
                {
                    Vector2i loop = this.controller.panel.getLoopingRange();
                    int min = loop.x;
                    int max = loop.y;
                    int ticks = this.controller.panel.getCursor();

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

    public void updateControls()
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

        replay.props.record(this.getTick(), this.controlled, this.currentRecordingGroups(), !this.controller.panel.isAutoKey());

        /* Auto-key just created new tracks (dope sheet only lists existing ones) */
        if (replay.props.getTracks().size() != tracked)
        {
            this.controller.panel.getEditorState().markTracksChanged();
        }
    }

    /* Input (delegated from the controller's entry points) */

    /**
     * The actor-control fragment of the viewport key press (ESC to release, digits to
     * switch mouse mode, movement keys swallowed). Returns true when it consumed the key.
     */
    public boolean handleKeyPressed(UIContext context)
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

        return false;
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

    /**
     * Drive the controlled actor's look (mouse-look mode) or stick/trigger variables from the
     * frame's mouse delta. {@code lastMouse} is owned by the controller (shared with flight look).
     */
    public void updateControlLook(int x, int y, Vector2i lastMouse)
    {
        if (this.isMouseLookMode() && this.puppet != null)
        {
            float cursorDeltaX = (x - lastMouse.x) / 2F;
            float cursorDeltaY = (y - lastMouse.y) / 2F;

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

            float xx = (y - lastMouse.y) / sensitivity;
            float yy = (x - lastMouse.x) / sensitivity;

            this.mouseStick.add(xx, yy);
            this.mouseStick.x = MathUtils.clamp(this.mouseStick.x, -1F, 1F);
            this.mouseStick.y = MathUtils.clamp(this.mouseStick.y, -1F, 1F);
        }
    }

    /* Render (the actor + recording HUD; the controller draws the rest of the overlay) */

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
    }
}
