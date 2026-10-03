package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.utils.colors.Colors;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.joml.Vector4f;

import java.util.Objects;

public record BBSWorldEnvironment(boolean chroma, int skyColor, boolean terrain, float sunRotation)
{
    private static final RenderStateDataKey<BBSWorldEnvironment> KEY = RenderStateDataKey.create(() -> "BBS world environment");
    private static final BBSWorldEnvironment DEFAULT = new BBSWorldEnvironment(false, 0, true, 0F);

    private static ClientLevel previousLevel;
    private static Long previousTime;
    private static Double previousWeather;

    public static void reset()
    {
        previousLevel = null;
        previousTime = null;
        previousWeather = null;
    }

    public static void prepareCamera()
    {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        Long time = BBSRendering.getTimeOfDay();
        Double weather = BBSRendering.getWeather();

        if (level != null && (level != previousLevel || !Objects.equals(time, previousTime) || !Objects.equals(weather, previousWeather)))
        {
            Camera camera = mc.gameRenderer.mainCamera();

            level.environmentAttributes().invalidateTickCache();
            camera.attributeProbe().reset();
            camera.attributeProbe().tick(level, camera.position());
        }

        previousLevel = level;
        previousTime = time;
        previousWeather = weather;
    }

    public static BBSWorldEnvironment current()
    {
        BBSWorldEnvironment state = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.getData(KEY);

        return state == null ? DEFAULT : state;
    }

    public static void extract(LevelRenderState level)
    {
        Integer color = BBSRendering.getChromaSkyColorArgb();
        BBSWorldEnvironment state = new BBSWorldEnvironment(BBSSettings.chromaSkyEnabled.get(), color == null ? BBSSettings.chromaSkyColor.get() : color, BBSSettings.chromaSkyTerrain.get(), BBSRendering.getSunHorizontalRotation());

        level.setData(KEY, state);

        if (state.chroma)
        {
            level.cameraRenderState.fogData.color.set(state.color());
        }
    }

    public Vector4f color()
    {
        return new Vector4f(Colors.getR(this.skyColor), Colors.getG(this.skyColor), Colors.getB(this.skyColor), 1F);
    }
}
