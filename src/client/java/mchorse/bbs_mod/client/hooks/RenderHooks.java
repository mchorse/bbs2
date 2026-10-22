package mchorse.bbs_mod.client.hooks;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.camera.controller.CameraController;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.ClientFrameClock;
import mchorse.bbs_mod.client.RecordingClock;
import mchorse.bbs_mod.client.WorldCamera;
import mchorse.bbs_mod.client.renderer.item.ItemRenderContext;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.graphics.DepthPicker;
import mchorse.bbs_mod.graphics.LegacyRenderUtils;
import mchorse.bbs_mod.graphics.RenderStates;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import mchorse.bbs_mod.items.GunZoom;
import mchorse.bbs_mod.utils.ChunkRecordingSync;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.client.MinecraftForgeClient;
import org.joml.Matrix4f;

/**
 * Called from bytecode that {@link mchorse.bbs_mod.core.ClientPatches} inserts. Names
 * and signatures must match the descriptors there.
 */
public final class RenderHooks
{
    private static ShaderProgram picker;

    public static boolean cancelTileEntity(TileEntity entity)
    {
        return BBSSettings.chromaSkyEnabled.get() && !BBSSettings.chromaSkyTerrain.get() && !(entity instanceof ModelBlockEntity);
    }

    public static boolean orientCamera(float transition)
    {
        if (!WorldCamera.isControlled())
        {
            return false;
        }

        CameraController controller = BBSModClient.getCameraController();

        GlStateManager.rotate(controller.getRoll(), 0F, 0F, 1F);
        GlStateManager.rotate(controller.getPitch(), 1F, 0F, 0F);
        GlStateManager.rotate(controller.getYaw() + 180F, 0F, 1F, 0F);
        WorldCamera.capture(transition);

        return true;
    }

    public static void captureCamera(float transition)
    {
        WorldCamera.capture(transition);
    }

    public static void prepareFrame(float transition)
    {
        ClientFrameClock.update();
        WorldCamera.prepare(transition);
    }

    public static boolean cancelCameraEffect()
    {
        return WorldCamera.isControlled();
    }

    public static float overrideFov(float fov)
    {
        CameraController controller = BBSModClient.getCameraController();
        GunZoom zoom = BBSModClient.getGunZoom();

        if (WorldCamera.isControlled() && !BBSRendering.isShadowPass())
        {
            return (float) controller.getFOV();
        }
        else if (zoom != null)
        {
            return zoom.getFOV(fov);
        }

        return fov;
    }

    public static void beginWorld()
    {
        BBSRendering.onWorldRenderBegin();
    }

    public static void endWorld()
    {
        BBSRendering.onWorldRenderEnd();
    }

    public static void finishWorld()
    {
        BBSRendering.onRenderPostProcessing();

        if (Minecraft.getMinecraft().gameSettings.hideGUI)
        {
            BBSRendering.onRenderBeforeScreen();
        }
    }

    public static void waitForChunks()
    {
        Matrix4f projection = RenderSystem.getProjectionMatrix();

        DepthPicker.INSTANCE.snapshotProjection(projection);
        BBSRendering.captureProjection(projection);
        ChunkRecordingSync.forceBakeVisibleChunks(Minecraft.getMinecraft().renderGlobal, WorldCamera.get());
    }

    public static float getGamma(GameSettings settings)
    {
        Double brightness = BBSRendering.getBrightness();

        return brightness == null ? settings.gammaSetting : brightness.floatValue();
    }

    public static Long getWorldTime(World world)
    {
        return world instanceof WorldClient ? BBSRendering.getTimeOfDay() : null;
    }

    public static Float getRainStrength(World world)
    {
        Double rainFactor = BBSRendering.getWeather();

        return rainFactor == null ? null : rainFactor.floatValue();
    }

    public static float rotateSun(float rotation)
    {
        return rotation + BBSRendering.getSunHorizontalRotation();
    }

    public static boolean renderChromaSky()
    {
        if (!BBSSettings.chromaSkyEnabled.get())
        {
            return false;
        }

        Integer curve = BBSRendering.getChromaSkyColorArgb();
        Color color = Color.rgba(curve != null ? curve : BBSSettings.chromaSkyColor.get());

        RenderSystem.clearColor(color.r, color.g, color.b, 1F);
        RenderStates.clearColor();
        RenderSystem.setShaderFogColor(color.r, color.g, color.b, 1F);

        return true;
    }

    public static Integer hideTerrain()
    {
        return BBSSettings.chromaSkyEnabled.get() && !BBSSettings.chromaSkyTerrain.get() ? 0 : null;
    }

    public static void renderForms(RenderGlobal renderGlobal, Entity entity, ICamera camera, float transition)
    {
        if (MinecraftForgeClient.getRenderPass() == 0)
        {
            BBSRendering.renderWorldForms(transition);
        }
    }

    public static void resizeOutline()
    {
        BBSRendering.resizeExtraFramebuffers();
    }

    public static void pushItemTransform(TransformType type)
    {
        ItemRenderContext.push(type);
    }

    public static void pushGuiItemTransform()
    {
        ItemRenderContext.push(TransformType.GUI);
    }

    public static void popItemTransform()
    {
        ItemRenderContext.pop();
    }

    public static long getGlintTime()
    {
        return RecordingClock.getTime();
    }

    public static boolean skipPickingGlint()
    {
        return FormUtilsClient.isPicking();
    }

    public static void prepareBuffer(BufferBuilder buffer)
    {
        picker = LegacyRenderUtils.prepareBuffer(buffer);
    }

    public static void restoreBuffer()
    {
        if (picker != null)
        {
            picker.unbind();
            picker = null;
        }
    }

    public static void shutdown()
    {
        BBSModClient.shutdown();
    }

    private RenderHooks()
    {}
}
