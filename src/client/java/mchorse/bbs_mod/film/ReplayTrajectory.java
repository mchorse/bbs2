package mchorse.bbs_mod.film;

import mchorse.bbs_mod.client.BBSShaders;

import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.client.WorldRenderContext;
import net.minecraft.client.Minecraft;
import mchorse.bbs_mod.graphics.vertex.BufferBuilder;
import mchorse.bbs_mod.client.WorldCamera;
import net.minecraft.client.renderer.EntityRenderer;
import mchorse.bbs_mod.graphics.vertex.Tessellator;
import mchorse.bbs_mod.graphics.vertex.VertexFormat;
import mchorse.bbs_mod.graphics.vertex.VertexFormats;
import mchorse.bbs_mod.graphics.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3d;

import java.util.Arrays;
import java.util.List;

public class ReplayTrajectory
{
    private static final float FALLBACK_HALF_HEIGHT = 0.9F;

    private static final Vector3d POINT_A = new Vector3d();
    private static final Vector3d POINT_B = new Vector3d();

    public static void render(WorldRenderContext context)
    {
        Minecraft mc = Minecraft.getMinecraft();

        if (mc.world == null || !mc.gameSettings.showDebugInfo || mc.currentScreen instanceof UIScreen)
        {
            return;
        }

        List<BaseFilmController> controllers = BBSModClient.getFilms().getControllers();

        if (controllers.isEmpty())
        {
            return;
        }

        WorldCamera camera = context.camera();
        MatrixStack stack = context.matrixStack();
        double cx = camera.getPos().x;
        double cy = camera.getPos().y;
        double cz = camera.getPos().z;
        Matrix4f matrix = stack.peek().getPositionMatrix();

        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.setShader(BBSShaders::getPositionColorProgram);
        RenderSystem.disableDepthTest();

        builder.begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);

        int index = 0;

        for (BaseFilmController controller : controllers)
        {
            List<Replay> replays = controller.film.replays.getList();

            for (int i = 0; i < replays.size(); i++)
            {
                Replay replay = replays.get(i);

                float hue = Math.floorMod((index + " " + replay.getName()).hashCode(), 360) / 360F;

                index += 1;

                if (replay.relative.get())
                {
                    continue;
                }

                drawReplay(builder, matrix, controller, replay, i, cx, cy, cz, hue);
            }
        }

        Draw.drawBuffer(builder);
        RenderSystem.enableDepthTest();
    }

    private static void drawReplay(BufferBuilder builder, Matrix4f matrix, BaseFilmController controller, Replay replay, int replayIndex, double cx, double cy, double cz, float hue)
    {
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

            builder.vertex(matrix, (float) POINT_A.x, (float) POINT_A.y, (float) POINT_A.z).color(r, g, b, 1F).next();
            builder.vertex(matrix, (float) POINT_B.x, (float) POINT_B.y, (float) POINT_B.z).color(r, g, b, 1F).next();

            POINT_A.set(POINT_B);
        }
    }

    private static Vector3d sample(Replay replay, int tick, Point relative, double halfHeight, Vector3d out)
    {
        return out.set(
            replay.props.x.evaluateAt(tick) + relative.x,
            replay.props.y.evaluateAt(tick) + relative.y + halfHeight,
            replay.props.z.evaluateAt(tick) + relative.z
        );
    }

    private static double halfHitbox(BaseFilmController controller, int replayIndex)
    {
        IEntity entity = controller.getEntities().get(replayIndex);

        return entity == null ? FALLBACK_HALF_HEIGHT : entity.getPickingHitbox().h / 2D;
    }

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
