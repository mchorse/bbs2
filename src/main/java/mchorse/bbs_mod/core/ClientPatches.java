package mchorse.bbs_mod.core;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Patches applied on the client only. Hooks live in
 * <code>mchorse.bbs_mod.client.hooks</code>, which a dedicated server does
 * not have.
 */
final class ClientPatches
{
    private static final String RENDER = "mchorse/bbs_mod/client/hooks/RenderHooks";
    private static final String ENTITY = "mchorse/bbs_mod/client/hooks/EntityHooks";
    private static final String RECORDING = "mchorse/bbs_mod/client/hooks/RecordingHooks";
    private static final String SHADER = "mchorse/bbs_mod/client/hooks/ShaderHooks";

    private static final String ENTITY_TYPE = "Lnet/minecraft/entity/Entity;";
    private static final String LIVING = "Lnet/minecraft/entity/EntityLivingBase;";
    private static final String PLAYER = "Lnet/minecraft/client/entity/AbstractClientPlayer;";
    private static final String MODEL_PART = "Lnet/minecraft/client/model/ModelRenderer;";

    static void register(BBSClassTransformer.Registry registry)
    {
        registry.patch("net.minecraft.client.renderer.EntityRenderer", ClientPatches::patchEntityRenderer);
        registry.patch("net.minecraft.client.renderer.RenderGlobal", ClientPatches::patchRenderGlobal);
        registry.patch("net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher", (node) ->
        {
            MethodNode render = Asm.method(node, "render", "func_180546_a", "(Lnet/minecraft/tileentity/TileEntity;FI)V");

            Asm.cancelHead(render, Asm.list(new VarInsnNode(Opcodes.ALOAD, 1), Asm.call(RENDER, "cancelTileEntity", "(Lnet/minecraft/tileentity/TileEntity;)Z")));
        });

        registry.patch("net.minecraft.client.renderer.entity.RenderManager", (node) ->
        {
            MethodNode render = Asm.method(node, "renderEntity", "func_188391_a", "(" + ENTITY_TYPE + "DDDFFZ)V");
            String doRender = "(" + ENTITY_TYPE + "DDDFF)V";

            for (MethodInsnNode call : Asm.invokes(render, "doRender", "func_76986_a", doRender))
            {
                Asm.replace(render, call, Asm.list(Asm.call(ENTITY, "renderEntity", "(Lnet/minecraft/client/renderer/entity/Render;" + ENTITY_TYPE + "DDDFF)V")));
            }

            Asm.cancelHead(render, Asm.list(new VarInsnNode(Opcodes.ALOAD, 1), Asm.call(ENTITY, "hidePlayer", "(" + ENTITY_TYPE + ")Z")));
        });

        registry.patch("net.minecraft.client.renderer.entity.Render", (node) ->
        {
            MethodNode label = Asm.method(node, "renderLivingLabel", "func_147906_a", "(" + ENTITY_TYPE + "Ljava/lang/String;DDDI)V");

            Asm.cancelHead(label, Asm.list(Asm.call(ENTITY, "cancelLabel", "()Z")));
        });

        registry.patch("net.minecraft.client.renderer.entity.RenderLivingBase", (node) ->
        {
            MethodNode render = Asm.method(node, "doRender", "func_76986_a", "(" + LIVING + "DDDFF)V");
            MethodInsnNode angles = Asm.invoke(render, "setRotationAngles", "func_78087_a", "(FFFFFF" + ENTITY_TYPE + ")V", 0);

            Asm.after(render, angles, Asm.list(new VarInsnNode(Opcodes.ALOAD, 1), Asm.call(ENTITY, "applyMobPose", "(" + LIVING + ")V")));
            Asm.tail(render, Asm.list(new VarInsnNode(Opcodes.ALOAD, 1), Asm.call(ENTITY, "restoreMobPose", "(" + LIVING + ")V")));
        });

        registry.patch("net.minecraft.client.renderer.entity.RenderPlayer", (node) ->
        {
            MethodNode render = Asm.method(node, "doRender", "func_76986_a", "(" + PLAYER + "DDDFF)V");
            MethodNode right = Asm.method(node, "renderRightArm", "func_177138_b", "(" + PLAYER + ")V");
            MethodNode left = Asm.method(node, "renderLeftArm", "func_177139_c", "(" + PLAYER + ")V");

            for (MethodInsnNode call : Asm.invokes(render, "isUser", "func_175144_cb", "()Z"))
            {
                Asm.replace(render, call, Asm.list(Asm.call(ENTITY, "isUser", "(" + PLAYER + ")Z")));
            }

            Asm.cancelHead(render, Asm.list(Asm.loadAll(render), Asm.call(ENTITY, "renderPlayer", "(Lnet/minecraft/client/renderer/entity/RenderPlayer;" + PLAYER + "DDDFF)Z")));
            Asm.cancelHead(right, Asm.list(new VarInsnNode(Opcodes.ALOAD, 1), new InsnNode(Opcodes.ICONST_1), Asm.call(ENTITY, "renderArm", "(" + PLAYER + "Z)Z")));
            Asm.cancelHead(left, Asm.list(new VarInsnNode(Opcodes.ALOAD, 1), new InsnNode(Opcodes.ICONST_0), Asm.call(ENTITY, "renderArm", "(" + PLAYER + "Z)Z")));
        });

        registry.patch("net.minecraft.client.model.ModelRenderer", (node) ->
        {
            MethodNode addChild = Asm.method(node, "addChild", "func_78792_a", "(" + MODEL_PART + ")V");
            MethodNode render = Asm.method(node, "render", "func_78785_a", "(F)V");
            MethodNode rotated = Asm.method(node, "renderWithRotation", "func_78791_b", "(F)V");

            Asm.addInterface(node, "mchorse/bbs_mod/forms/renderers/mob/IBBSModelPart");
            Asm.addLazyField(node, "bbs$part", "mchorse/bbs_mod/forms/renderers/mob/ModelPartData", "bbs$getPart", ENTITY, "createModelPart");

            Asm.beforeReturns(addChild, () -> Asm.list(Asm.loadAll(addChild), Asm.call(ENTITY, "onAddChild", "(" + MODEL_PART + MODEL_PART + ")V")));
            Asm.cancelHead(render, Asm.list(Asm.loadAll(render), Asm.call(ENTITY, "renderPart", "(" + MODEL_PART + "F)Z")));
            Asm.cancelHead(rotated, Asm.list(Asm.loadAll(rotated), Asm.call(ENTITY, "renderRotatedPart", "(" + MODEL_PART + "F)Z")));
        });

        registry.patch("net.minecraft.client.renderer.chunk.RenderChunk", (node) ->
        {
            MethodNode position = Asm.method(node, "setPosition", "func_189562_a", "(III)V");
            MethodNode needsUpdate = Asm.method(node, "setNeedsUpdate", "func_178575_a", "(Z)V");

            for (MethodInsnNode call : Asm.invokes(position, "stopCompileTask", "func_178585_h", "()V"))
            {
                InsnList code = Asm.list(new VarInsnNode(Opcodes.ALOAD, 0), new InsnNode(Opcodes.ICONST_0), new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name, needsUpdate.name, needsUpdate.desc, false));

                Asm.after(position, call, code);
            }
        });

        registry.patch("net.minecraft.client.renderer.RenderItem", (node) ->
        {
            MethodNode model = Asm.method(node, "renderItemModel", "func_184394_a", "(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/IBakedModel;Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;Z)V");
            MethodNode gui = Asm.method(node, "renderItemModelIntoGUI", "func_191962_a", "(Lnet/minecraft/item/ItemStack;IILnet/minecraft/client/renderer/block/model/IBakedModel;)V");
            MethodNode effect = Asm.method(node, "renderEffect", "func_191966_a", "(Lnet/minecraft/client/renderer/block/model/IBakedModel;)V");

            Asm.beforeReturns(model, () -> Asm.list(Asm.call(RENDER, "popItemTransform", "()V")));
            Asm.beforeReturns(gui, () -> Asm.list(Asm.call(RENDER, "popItemTransform", "()V")));
            Asm.head(model, Asm.list(new VarInsnNode(Opcodes.ALOAD, 3), Asm.call(RENDER, "pushItemTransform", "(Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;)V")));
            Asm.head(gui, Asm.list(Asm.call(RENDER, "pushGuiItemTransform", "()V")));

            for (MethodInsnNode call : Asm.invokes(effect, "getSystemTime", "func_71386_F", "()J"))
            {
                Asm.replace(effect, call, Asm.list(Asm.call(RENDER, "getGlintTime", "()J")));
            }

            Asm.cancelHead(effect, Asm.list(Asm.call(RENDER, "skipPickingGlint", "()Z")));
        });

        registry.patch("net.minecraft.client.renderer.WorldVertexBufferUploader", (node) ->
        {
            MethodNode draw = Asm.method(node, "draw", "func_181679_a", "(Lnet/minecraft/client/renderer/BufferBuilder;)V");

            Asm.beforeReturns(draw, () -> Asm.list(Asm.call(RENDER, "restoreBuffer", "()V")));
            Asm.head(draw, Asm.list(new VarInsnNode(Opcodes.ALOAD, 1), Asm.call(RENDER, "prepareBuffer", "(Lnet/minecraft/client/renderer/BufferBuilder;)V")));
        });

        registry.patch("net.minecraft.client.Minecraft", (node) ->
        {
            MethodNode shutdown = Asm.method(node, "shutdownMinecraftApplet", "func_71405_e", "()V");

            Asm.head(shutdown, Asm.list(Asm.call(RENDER, "shutdown", "()V")));
        });

        registry.patch("net.minecraft.client.entity.EntityPlayerSP", (node) ->
        {
            MethodNode sneaking = Asm.method(node, "isSneaking", "func_70093_af", "()Z");

            Asm.returnHead(sneaking, Asm.list(new VarInsnNode(Opcodes.ALOAD, 0), Asm.call(ENTITY, "isFilmSneaking", "(Lnet/minecraft/client/entity/EntityPlayerSP;)Ljava/lang/Boolean;")));
        });

        registry.patch("net.minecraft.entity.EntityLivingBase", (node) ->
        {
            MethodNode update = Asm.method(node, "onEntityUpdate", "func_70030_z", "()V");

            Asm.addInterface(node, "mchorse/bbs_mod/selectors/ISelectorOwnerProvider");
            Asm.addLazyField(node, "bbs$selector", "mchorse/bbs_mod/selectors/SelectorOwner", "getOwner", ENTITY, "createSelectorOwner");
            Asm.tail(update, Asm.list(new VarInsnNode(Opcodes.ALOAD, 0), Asm.call(ENTITY, "updateSelectorOwner", "(" + LIVING + ")V")));
        });

        registry.patch("net.minecraft.world.World", (node) ->
        {
            MethodNode time = Asm.method(node, "getWorldTime", "func_72820_D", "()J");
            MethodNode rain = Asm.method(node, "getRainStrength", "func_72867_j", "(F)F");

            Asm.returnHead(time, Asm.list(new VarInsnNode(Opcodes.ALOAD, 0), Asm.call(RENDER, "getWorldTime", "(Lnet/minecraft/world/World;)Ljava/lang/Long;")));
            Asm.returnHead(rain, Asm.list(new VarInsnNode(Opcodes.ALOAD, 0), Asm.call(RENDER, "getRainStrength", "(Lnet/minecraft/world/World;)Ljava/lang/Float;")));
        });

        registry.patch("net.minecraft.util.Timer", (node) ->
        {
            MethodNode update = Asm.method(node, "updateTimer", "func_74275_a", "()V");

            Asm.cancelHead(update, Asm.list(new VarInsnNode(Opcodes.ALOAD, 0), Asm.call(RECORDING, "updateTimer", "(Lnet/minecraft/util/Timer;)Z")));
        });

        registry.patch("net.minecraft.server.integrated.IntegratedServer", (node) ->
        {
            MethodNode tick = Asm.method(node, "tick", "func_71217_p", "()V");
            MethodInsnNode superTick = null;

            for (MethodInsnNode call : Asm.invokes(tick, "tick", "func_71217_p", "()V"))
            {
                if (call.getOpcode() == Opcodes.INVOKESPECIAL)
                {
                    superTick = call;
                }
            }

            if (superTick == null)
            {
                throw new IllegalStateException("BBS could not find super.tick() in IntegratedServer.tick");
            }

            MethodNode ticker = new MethodNode(Opcodes.ACC_PUBLIC, "bbs$tickServer", "()V", null, null);

            ticker.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
            ticker.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, superTick.owner, superTick.name, superTick.desc, false));
            ticker.instructions.add(new InsnNode(Opcodes.RETURN));
            node.methods.add(ticker);
            Asm.addInterface(node, "mchorse/bbs_mod/client/hooks/IServerTicker");
            Asm.replace(tick, superTick, Asm.list(Asm.call(RECORDING, "tickServer", "(Lnet/minecraft/server/integrated/IntegratedServer;)V")));
        });
    }

    private static void patchEntityRenderer(ClassNode node)
    {
        MethodNode orient = Asm.method(node, "orientCamera", "func_78467_g", "(F)V");
        MethodNode update = Asm.method(node, "updateCameraAndRender", "func_181560_a", "(FJ)V");
        MethodNode bobbing = Asm.method(node, "applyBobbing", "func_78475_f", "(F)V");
        MethodNode hurt = Asm.method(node, "hurtCameraEffect", "func_78482_e", "(F)V");
        MethodNode fov = Asm.method(node, "getFOVModifier", "func_78481_a", "(FZ)F");
        MethodNode hand = Asm.method(node, "renderHand", "func_78476_b", "(FI)V");
        MethodNode world = Asm.method(node, "renderWorld", "func_78471_a", "(FJ)V");
        MethodNode pass = Asm.method(node, "renderWorldPass", "func_175068_a", "(IFJ)V");
        MethodNode lightmap = Asm.method(node, "updateLightmap", "func_78472_g", "(F)V");

        Asm.beforeReturns(orient, () -> Asm.list(new VarInsnNode(Opcodes.FLOAD, 1), Asm.call(RENDER, "captureCamera", "(F)V")));
        Asm.cancelHead(orient, Asm.list(new VarInsnNode(Opcodes.FLOAD, 1), Asm.call(RENDER, "orientCamera", "(F)Z")));

        Asm.head(update, Asm.list(new VarInsnNode(Opcodes.FLOAD, 1), Asm.call(RENDER, "prepareFrame", "(F)V")));

        for (MethodInsnNode call : Asm.invokes(update, "setupOverlayRendering", "func_78478_c", "()V"))
        {
            Asm.after(update, call, Asm.list(Asm.call(RENDER, "finishWorld", "()V")));
        }

        Asm.cancelHead(bobbing, Asm.list(Asm.call(RENDER, "cancelCameraEffect", "()Z")));
        Asm.cancelHead(hurt, Asm.list(Asm.call(RENDER, "cancelCameraEffect", "()Z")));
        Asm.cancelHead(hand, Asm.list(Asm.call(RENDER, "cancelCameraEffect", "()Z")));
        Asm.beforeReturns(fov, () -> Asm.list(Asm.call(RENDER, "overrideFov", "(F)F")));

        Asm.beforeReturns(world, () -> Asm.list(Asm.call(RENDER, "endWorld", "()V")));
        Asm.head(world, Asm.list(Asm.call(RENDER, "beginWorld", "()V")));

        for (MethodInsnNode call : Asm.invokes(pass, "updateChunks", "func_174967_a", "(J)V"))
        {
            Asm.after(pass, call, Asm.list(Asm.call(RENDER, "waitForChunks", "()V")));
        }

        for (FieldInsnNode gamma : Asm.fields(lightmap, Opcodes.GETFIELD, "gammaSetting", "field_74333_Y"))
        {
            Asm.replace(lightmap, gamma, Asm.list(Asm.call(RENDER, "getGamma", "(Lnet/minecraft/client/settings/GameSettings;)F")));
        }
    }

    private static void patchRenderGlobal(ClassNode node)
    {
        MethodNode sky = Asm.method(node, "renderSky", "func_174976_a", "(FI)V");
        MethodNode layer = Asm.method(node, "renderBlockLayer", "func_174977_a", "(Lnet/minecraft/util/BlockRenderLayer;DI" + ENTITY_TYPE + ")I");
        MethodNode border = Asm.method(node, "renderWorldBorder", "func_180449_a", "(" + ENTITY_TYPE + "F)V");
        MethodNode selection = Asm.method(node, "drawSelectionBox", "func_72731_b", "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/RayTraceResult;IF)V");
        MethodNode damage = Asm.method(node, "drawBlockDamageTexture", "func_174981_a", "(Lnet/minecraft/client/renderer/Tessellator;Lnet/minecraft/client/renderer/BufferBuilder;" + ENTITY_TYPE + "F)V");
        MethodNode entities = Asm.method(node, "renderEntities", "func_180446_a", "(" + ENTITY_TYPE + "Lnet/minecraft/client/renderer/culling/ICamera;F)V");
        MethodNode outline = Asm.method(node, "createBindEntityOutlineFbs", "func_72720_a", "(II)V");
        MethodNode outlineShader = Asm.method(node, "makeEntityOutlineShader", "func_174966_b", "()V");

        for (LdcInsnNode constant : Asm.constants(sky, -90F))
        {
            Asm.after(sky, constant, Asm.list(Asm.call(RENDER, "rotateSun", "(F)F")));
        }

        for (MethodInsnNode call : Asm.invokes(sky, "bindTexture", "func_110577_a", "(Lnet/minecraft/util/ResourceLocation;)V"))
        {
            Asm.before(sky, call, Asm.list(Asm.call(SHADER, "celestialStage", "(Lnet/minecraft/util/ResourceLocation;)Lnet/minecraft/util/ResourceLocation;")));
        }

        for (MethodInsnNode call : Asm.invokes(sky, "calcSunriseSunsetColors", "func_76560_a", "(FF)[F"))
        {
            Asm.before(sky, call, stage("SUNSET"));
        }

        for (MethodInsnNode call : Asm.invokes(sky, "getStarBrightness", "func_72880_h", "(F)F"))
        {
            Asm.before(sky, call, stage("STARS"));
        }

        for (MethodInsnNode call : Asm.invokes(sky, "getHorizon", "func_72919_O", "()D"))
        {
            Asm.before(sky, call, stage("VOID"));
        }

        for (AbstractInsnNode insn = sky.instructions.getFirst(); insn != null; insn = insn.getNext())
        {
            /* Only present with OptiFine */
            if (insn instanceof MethodInsnNode && ((MethodInsnNode) insn).owner.equals("net/optifine/CustomSky") && ((MethodInsnNode) insn).name.equals("renderSky"))
            {
                Asm.before(sky, insn, stage("CUSTOM_SKY"));
            }
        }

        Asm.cancelHead(sky, Asm.list(Asm.call(RENDER, "renderChromaSky", "()Z")));

        Asm.beforeReturns(layer, () -> stage("NONE"));
        Asm.head(layer, Asm.list(new VarInsnNode(Opcodes.ALOAD, 1), Asm.call(SHADER, "terrainStage", "(Lnet/minecraft/util/BlockRenderLayer;)V")));
        Asm.returnHead(layer, Asm.list(Asm.call(RENDER, "hideTerrain", "()Ljava/lang/Integer;")));

        Asm.beforeReturns(border, () -> stage("NONE"));
        Asm.head(border, stage("WORLD_BORDER"));
        Asm.beforeReturns(selection, () -> stage("NONE"));
        Asm.head(selection, stage("OUTLINE"));
        Asm.beforeReturns(damage, () -> stage("NONE"));
        Asm.head(damage, stage("DESTROY"));

        Asm.beforeReturns(entities, () -> Asm.list(Asm.loadAll(entities), Asm.call(RENDER, "renderForms", "(Lnet/minecraft/client/renderer/RenderGlobal;" + ENTITY_TYPE + "Lnet/minecraft/client/renderer/culling/ICamera;F)V")));
        Asm.beforeReturns(outline, () -> Asm.list(Asm.call(RENDER, "resizeOutline", "()V")));
        Asm.beforeReturns(outlineShader, () -> Asm.list(Asm.call(RENDER, "resizeOutline", "()V")));
    }

    static InsnList stage(String stage)
    {
        return Asm.list(new LdcInsnNode(stage), Asm.call(SHADER, "stage", "(Ljava/lang/String;)V"));
    }

    private ClientPatches()
    {}
}
