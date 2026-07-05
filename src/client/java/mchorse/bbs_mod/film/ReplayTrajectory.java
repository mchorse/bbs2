package mchorse.bbs_mod.film;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3d;

import java.util.Arrays;
import java.util.List;

/**
 * Blockbuster-style debug overlay: the full world-space path every playing replay
 * follows, one flat HSV-hued line per replay. Shown only while the vanilla F3 debug
 * screen is up and no BBS screen ({@link UIScreen}) is open — the film editor has its
 * own richer {@code MotionPath} for the selected replay.
 *
 * <p>The point sampled per tick is the actor's <em>center</em>: its position raised by
 * half its hitbox height. Paths are drawn as plain 1px {@code GL_LINES}, the same 3D pass
 * {@link Films#render} draws into.</p>
 */
public class ReplayTrajectory
{
    private static final float FALLBACK_HALF_HEIGHT = 0.9F;

    private static final Vector3d POINT_A = new Vector3d();
    private static final Vector3d POINT_B = new Vector3d();

    public static void render(WorldRenderContext context)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        /* Debug-only, and never over a BBS screen (the editor shows its own motion path there) */
        if (mc.world == null || !mc.getDebugHud().shouldShowDebugHud() || mc.currentScreen instanceof UIScreen)
        {
            return;
        }

        List<BaseFilmController> controllers = BBSModClient.getFilms().getControllers();

        if (controllers.isEmpty())
        {
            return;
        }

        Camera camera = context.camera();
        MatrixStack stack = context.matrixStack();
        double cx = camera.getPos().x;
        double cy = camera.getPos().y;
        double cz = camera.getPos().z;
        Matrix4f matrix = stack.peek().getPositionMatrix();

        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.disableDepthTest();

        builder.begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);

        int index = 0;

        for (BaseFilmController controller : controllers)
        {
            List<Replay> replays = controller.film.replays.getList();

            for (int i = 0; i < replays.size(); i++)
            {
                Replay replay = replays.get(i);
                
                /* Hue from the hash of "<index> <name>", so each replay gets a stable, spread-out color */
                float hue = Math.floorMod((index + " " + replay.getName()).hashCode(), 360) / 360F;

                index += 1;

                /* Camera-relative replays store no world path — skip (as MotionPath does) */
                if (replay.relative.get())
                {
                    continue;
                }

                drawReplay(builder, matrix, controller, replay, i, cx, cy, cz, hue);
            }
        }

        BufferRenderer.drawWithGlobalProgram(builder.end());

        RenderSystem.enableDepthTest();
    }

    private static void drawReplay(BufferBuilder builder, Matrix4f matrix, BaseFilmController controller, Replay replay, int replayIndex, double cx, double cy, double cz, float hue)
    {
        /* A static (untracked) position doesn't move, so there's no line to draw */
        int[] range = range(replay.props.x.getTrack(), replay.props.y.getTrack(), replay.props.z.getTrack());

        if (range == null)
        {
            return;
        }

        int first = range[0];
        int last = range[1];

        Point relative = Film.getRelativeCoordinates(replay);
        double halfHeight = halfHitbox(controller, replayIndex);

        int color = Colors.HSVtoRGB(hue, 1F, 1F).getRGBColor();
        float r = Colors.getR(color);
        float g = Colors.getG(color);
        float b = Colors.getB(color);

        sample(replay, first, relative, halfHeight, POINT_A).sub(cx, cy, cz);

        for (int tick = first + 1; tick <= last; tick++)
        {
            sample(replay, tick, relative, halfHeight, POINT_B).sub(cx, cy, cz);

            /* One GL line segment per tick (DEBUG_LINES = a pair of vertices) */
            builder.vertex(matrix, (float) POINT_A.x, (float) POINT_A.y, (float) POINT_A.z).color(r, g, b, 1F).next();
            builder.vertex(matrix, (float) POINT_B.x, (float) POINT_B.y, (float) POINT_B.z).color(r, g, b, 1F).next();

            POINT_A.set(POINT_B);
        }
    }

    /** The replay's center position (feet + half hitbox height) at {@code tick}, in world space. */
    private static Vector3d sample(Replay replay, int tick, Point relative, double halfHeight, Vector3d out)
    {
        return out.set(
            replay.props.x.evaluateAt(tick) + relative.x,
            replay.props.y.evaluateAt(tick) + relative.y + halfHeight,
            replay.props.z.evaluateAt(tick) + relative.z
        );
    }

    /** Half the actor's hitbox height (its live scene entity when present, else a humanoid fallback). */
    private static double halfHitbox(BaseFilmController controller, int replayIndex)
    {
        IEntity entity = controller.getEntities().get(replayIndex);

        return entity == null ? FALLBACK_HALF_HEIGHT : entity.getPickingHitbox().h / 2D;
    }

    /** The tick span covered by the position channels, or null when none is animated. */
    private static int[] range(KeyframeChannel<Double> x, KeyframeChannel<Double> y, KeyframeChannel<Double> z)
    {
        float first = Float.MAX_VALUE;
        float last = -Float.MAX_VALUE;

        for (KeyframeChannel<Double> channel : Arrays.asList(x, y, z))
        {
            if (channel == null || channel.isEmpty())
            {
                continue;
            }

            first = Math.min(first, channel.get(0).getTick());
            last = Math.max(last, channel.get(channel.getKeyframes().size() - 1).getTick());
        }

        if (last < first)
        {
            return null;
        }

        return new int[] {(int) Math.floor(first), (int) Math.ceil(last)};
    }
}
