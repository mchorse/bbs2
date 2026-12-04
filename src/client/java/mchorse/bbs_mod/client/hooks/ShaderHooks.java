package mchorse.bbs_mod.client.hooks;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.structure.StructureManager;
import mchorse.bbs_mod.utils.optifine.OptifineUtils;
import mchorse.bbs_mod.utils.optifine.ShaderCurves;
import mchorse.bbs_mod.utils.optifine.ShaderRenderStage;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Called from bytecode that {@link mchorse.bbs_mod.core.ClientPatches} and
 * {@link mchorse.bbs_mod.core.OptifinePatches} insert. Names and signatures
 * must match the descriptors there.
 */
public final class ShaderHooks
{
    private static float time;
    private static int heldFrames;

    public static void stage(String stage)
    {
        OptifineUtils.setRenderStage(ShaderRenderStage.valueOf(stage));
    }

    public static void handStage(boolean translucent)
    {
        OptifineUtils.setRenderStage(translucent ? ShaderRenderStage.HAND_TRANSLUCENT : ShaderRenderStage.HAND_SOLID);
    }

    public static void terrainStage(BlockRenderLayer layer)
    {
        switch (layer)
        {
            case SOLID: OptifineUtils.setRenderStage(ShaderRenderStage.TERRAIN_SOLID); break;
            case CUTOUT_MIPPED: OptifineUtils.setRenderStage(ShaderRenderStage.TERRAIN_CUTOUT_MIPPED); break;
            case CUTOUT: OptifineUtils.setRenderStage(ShaderRenderStage.TERRAIN_CUTOUT); break;
            case TRANSLUCENT: OptifineUtils.setRenderStage(ShaderRenderStage.TERRAIN_TRANSLUCENT); break;
        }
    }

    public static ResourceLocation celestialStage(ResourceLocation texture)
    {
        if (texture.getPath().equals("textures/environment/sun.png"))
        {
            OptifineUtils.setRenderStage(ShaderRenderStage.SUN);
        }
        else if (texture.getPath().equals("textures/environment/moon_phases.png"))
        {
            OptifineUtils.setRenderStage(ShaderRenderStage.MOON);
        }

        return texture;
    }

    public static void resetUniforms()
    {
        OptifineUtils.resetUniforms();
    }

    public static void invalidateStructures()
    {
        /* Shader compilation sets AO after loadShaderPack has returned */
        StructureManager structures = BBSModClient.getStructures();

        if (structures != null)
        {
            structures.invalidateMeshes();
        }
    }

    public static CharSequence processShader(CharSequence source)
    {
        return ShaderCurves.processSource(source.toString());
    }

    public static void uploadUniforms()
    {
        OptifineUtils.uploadUniforms();
    }

    public static void beginFrame()
    {
        OptifineUtils.setRenderStage(ShaderRenderStage.NONE);
        OptifineUtils.beginFrame();

        Object counter = OptifineUtils.get("frameTimeCounter");

        time = counter instanceof Number ? ((Number) counter).floatValue() : 0F;
    }

    public static void recordingTime()
    {
        if (BBSRendering.isHoldingExportFrame())
        {
            heldFrames = 0;
            OptifineUtils.set("frameTime", 0F);
            OptifineUtils.set("diffSystemTime", 0L);
            OptifineUtils.set("frameTimeCounter", time);
        }
        else if (BBSModClient.getVideoRecorder().isRecording())
        {
            float delta = BBSRendering.getHeldFrameShare(heldFrames) / BBSRendering.getVideoFrameRate();

            heldFrames = (heldFrames + 1) % Math.max(1, BBSSettings.videoHeldFrames.get());
            OptifineUtils.set("frameTime", delta);
            OptifineUtils.set("diffSystemTime", (long) (delta * 1000F));
            OptifineUtils.set("frameTimeCounter", (time + delta) % 3600F);
        }
        else
        {
            heldFrames = 0;
        }
    }

    public static void rotateShadow()
    {
        GL11.glRotatef(-BBSRendering.getSunHorizontalRotation(), 0F, 1F, 0F);
    }

    public static boolean onOptionChanged(boolean changed, String name, String value)
    {
        ShaderCurves.ShaderVariable variable = ShaderCurves.variableMap.get(name);

        if (changed && variable != null)
        {
            try
            {
                variable.defaultValue = Float.parseFloat(value);
            }
            catch (NumberFormatException e)
            {}
        }

        return changed;
    }

    private ShaderHooks()
    {}
}
