package mchorse.bbs_mod.mixin.client.optifine;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.structure.StructureManager;
import mchorse.bbs_mod.utils.optifine.OptifineUtils;
import mchorse.bbs_mod.utils.optifine.ShaderCurves;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.optifine.shaders.Shaders", remap = false)
public class ShadersMixin
{
    @Unique
    private static float bbs$time;
    @Unique
    private static int bbs$heldFrames;

    @Inject(method = "loadShaderPack", at = @At("HEAD"), require = 0)
    private static void bbs$reset(CallbackInfo info)
    {
        OptifineUtils.resetUniforms();
    }

    @Inject(method = {"loadShaderPack", "init"}, at = @At("RETURN"), require = 0)
    private static void bbs$invalidateStructures(CallbackInfo info)
    {
        /* Shader compilation sets AO after loadShaderPack has returned. */
        StructureManager structures = BBSModClient.getStructures();

        if (structures != null)
        {
            structures.invalidateMeshes();
        }
    }

    @ModifyArg(method = {"createVertShader", "createGeomShader", "createFragShader"}, at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/ARBShaderObjects;glShaderSourceARB(ILjava/lang/CharSequence;)V"), index = 1, require = 0)
    private static CharSequence bbs$processShader(CharSequence source)
    {
        return ShaderCurves.processSource(source.toString());
    }

    @Inject(method = "useProgram", at = @At("RETURN"), require = 0)
    private static void bbs$uniforms(CallbackInfo info)
    {
        OptifineUtils.uploadUniforms();
    }

    @Inject(method = "beginRender", at = @At("HEAD"), require = 0)
    private static void bbs$frame(CallbackInfo info)
    {
        OptifineUtils.beginFrame();
        Object time = OptifineUtils.get("frameTimeCounter");

        bbs$time = time instanceof Number ? ((Number) time).floatValue() : 0F;
    }

    @Inject(method = "beginRender", at = @At(value = "FIELD", target = "Lnet/optifine/shaders/Shaders;frameTimeCounter:F", opcode = 179, ordinal = 1, shift = At.Shift.AFTER), require = 0)
    private static void bbs$recordingTime(CallbackInfo info)
    {
        if (BBSModClient.getVideoRecorder().isRecording())
        {
            float delta = bbs$heldFrames == 0 ? 1F / BBSRendering.getVideoFrameRate() : 0F;

            bbs$heldFrames = (bbs$heldFrames + 1) % Math.max(1, BBSSettings.videoHeldFrames.get());
            OptifineUtils.set("frameTime", delta);
            OptifineUtils.set("diffSystemTime", (long) (delta * 1000F));
            OptifineUtils.set("frameTimeCounter", (bbs$time + delta) % 3600F);
        }
        else
        {
            bbs$heldFrames = 0;
        }
    }

    @Inject(method = "preCelestialRotate", at = @At("HEAD"), require = 0)
    private static void bbs$rotateSun(CallbackInfo info)
    {
        GL11.glRotatef(BBSRendering.getSunHorizontalRotation(), 0F, 1F, 0F);
    }

    @Inject(method = "setCameraShadow", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glGetFloat(ILjava/nio/FloatBuffer;)V", ordinal = 3), require = 0)
    private static void bbs$rotateShadow(CallbackInfo info)
    {
        GL11.glRotatef(-BBSRendering.getSunHorizontalRotation(), 0F, 1F, 0F);
    }
}
