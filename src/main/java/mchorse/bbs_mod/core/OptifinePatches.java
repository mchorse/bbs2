package mchorse.bbs_mod.core;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.util.function.Supplier;

/**
 * Patches of OptiFine's shader pipeline. OptiFine classes are not obfuscated,
 * and every patch is optional, because OptiFine versions differ.
 */
final class OptifinePatches
{
    private static final String SHADERS = "net.optifine.shaders.Shaders";
    private static final String HOOKS = "mchorse/bbs_mod/client/hooks/ShaderHooks";

    static void register(BBSClassTransformer.Registry registry)
    {
        returns(registry, "loadShaderPack", () -> Asm.list(Asm.call(HOOKS, "invalidateStructures", "()V")));
        returns(registry, "init", () -> Asm.list(Asm.call(HOOKS, "invalidateStructures", "()V")));
        head(registry, "loadShaderPack", () -> Asm.list(Asm.call(HOOKS, "resetUniforms", "()V")));
        returns(registry, "useProgram", () -> Asm.list(Asm.call(HOOKS, "uploadUniforms", "()V")));

        for (String name : new String[] {"createVertShader", "createGeomShader", "createFragShader"})
        {
            registry.optional(SHADERS, (node) ->
            {
                for (MethodNode method : Asm.methods(node, name))
                {
                    for (MethodInsnNode call : Asm.invokes(method, "glShaderSourceARB", null, "(ILjava/lang/CharSequence;)V"))
                    {
                        Asm.before(method, call, Asm.list(Asm.call(HOOKS, "processShader", "(Ljava/lang/CharSequence;)Ljava/lang/CharSequence;")));
                    }
                }
            });
        }

        registry.optional(SHADERS, (node) ->
        {
            for (MethodNode method : Asm.methods(node, "beginRender"))
            {
                FieldInsnNode counter = Asm.field(method, Opcodes.PUTSTATIC, "frameTimeCounter", null, 1);

                Asm.after(method, counter, Asm.list(Asm.call(HOOKS, "recordingTime", "()V")));
            }
        });
        head(registry, "beginRender", () -> Asm.list(Asm.call(HOOKS, "beginFrame", "()V")));

        head(registry, "beginSky", () -> ClientPatches.stage("SKY"));
        head(registry, "beginEntities", () -> ClientPatches.stage("ENTITIES"));
        head(registry, "beginBlockEntities", () -> ClientPatches.stage("BLOCK_ENTITIES"));
        head(registry, "beginLitParticles", () -> ClientPatches.stage("PARTICLES"));
        head(registry, "beginParticles", () -> ClientPatches.stage("PARTICLES"));
        head(registry, "beginClouds", () -> ClientPatches.stage("CLOUDS"));
        head(registry, "beginWeather", () -> ClientPatches.stage("RAIN_SNOW"));
        registry.optional(SHADERS, (node) ->
        {
            MethodNode hand = Asm.method(node, "beginHand", null, "(Z)V");

            Asm.head(hand, Asm.list(new VarInsnNode(Opcodes.ILOAD, 0), Asm.call(HOOKS, "handStage", "(Z)V")));
        });

        for (String name : new String[] {"endSky", "endEntities", "endBlockEntities", "endParticles", "endClouds", "endWeather", "endHand", "endRender"})
        {
            returns(registry, name, () -> ClientPatches.stage("NONE"));
        }

        head(registry, "preCelestialRotate", () -> Asm.list(Asm.call(HOOKS, "rotateSun", "()V")));
        registry.optional(SHADERS, (node) ->
        {
            for (MethodNode method : Asm.methods(node, "setCameraShadow"))
            {
                MethodInsnNode call = Asm.invoke(method, "glGetFloat", null, "(ILjava/nio/FloatBuffer;)V", 3);

                Asm.before(method, call, Asm.list(Asm.call(HOOKS, "rotateShadow", "()V")));
            }
        });

        registry.optional("net.optifine.shaders.config.ShaderOption", (node) ->
        {
            MethodNode set = Asm.method(node, "setValue", null, "(Ljava/lang/String;)Z");

            Asm.beforeReturns(set, () ->
            {
                MethodInsnNode name = new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name, "getName", "()Ljava/lang/String;", false);

                return Asm.list(new VarInsnNode(Opcodes.ALOAD, 0), name, new VarInsnNode(Opcodes.ALOAD, 1), Asm.call(HOOKS, "onOptionChanged", "(ZLjava/lang/String;Ljava/lang/String;)Z"));
            });
        });
    }

    private static void head(BBSClassTransformer.Registry registry, String name, Supplier<InsnList> code)
    {
        registry.optional(SHADERS, (node) ->
        {
            for (MethodNode method : Asm.methods(node, name))
            {
                Asm.head(method, code.get());
            }
        });
    }

    private static void returns(BBSClassTransformer.Registry registry, String name, Supplier<InsnList> code)
    {
        registry.optional(SHADERS, (node) ->
        {
            for (MethodNode method : Asm.methods(node, name))
            {
                Asm.beforeReturns(method, code);
            }
        });
    }

    private OptifinePatches()
    {}
}
