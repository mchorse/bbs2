package mchorse.bbs_mod.core;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

final class CommonPatches
{
    private static final String HOOKS = "mchorse/bbs_mod/hooks/CommonHooks";

    private static final String ITEM_STACK = "Lnet/minecraft/item/ItemStack;";
    private static final String PLAYER = "Lnet/minecraft/entity/player/EntityPlayer;";
    private static final String WORLD = "Lnet/minecraft/world/World;";
    private static final String POS = "Lnet/minecraft/util/math/BlockPos;";
    private static final String HAND = "Lnet/minecraft/util/EnumHand;";
    private static final String FACING = "Lnet/minecraft/util/EnumFacing;";
    private static final String STATE = "Lnet/minecraft/block/state/IBlockState;";
    private static final String NBT = "Lnet/minecraft/nbt/NBTTagCompound;";
    private static final String ENTITY_ITEM = "Lnet/minecraft/entity/item/EntityItem;";
    private static final String HANDLER = "Lnet/minecraft/network/NetHandlerPlayServer;";
    private static final String MANAGER = "Lnet/minecraft/server/management/PlayerInteractionManager;";
    private static final String RIGHT_CLICK = "(" + PLAYER + WORLD + ITEM_STACK + HAND + POS + FACING + "FFF)Lnet/minecraft/util/EnumActionResult;";

    static void register(BBSClassTransformer.Registry registry)
    {
        registry.patch("net.minecraft.item.ItemBlock", (node) ->
        {
            MethodNode method = Asm.method(node, "placeBlockAt", null, "(" + ITEM_STACK + PLAYER + WORLD + POS + FACING + "FFF" + STATE + ")Z");
            String hook = "(Z" + ITEM_STACK + PLAYER + WORLD + POS + FACING + "FFF" + STATE + ")Z";

            Asm.beforeReturns(method, () -> Asm.list(Asm.loadArguments(method), Asm.call(HOOKS, "onPlaceBlockAt", hook)));
        });

        registry.patch("net.minecraft.item.ItemStack", (node) ->
        {
            MethodNode use = Asm.method(node, "useItemRightClick", "func_77957_a", "(" + WORLD + PLAYER + HAND + ")Lnet/minecraft/util/ActionResult;");
            MethodNode useOn = Asm.method(node, "onItemUse", "func_179546_a", "(" + PLAYER + WORLD + POS + HAND + FACING + "FFF)Lnet/minecraft/util/EnumActionResult;");

            Asm.head(use, Asm.list(Asm.loadAll(use), Asm.call(HOOKS, "onUseItem", "(" + ITEM_STACK + WORLD + PLAYER + HAND + ")V")));
            Asm.head(useOn, Asm.list(Asm.loadAll(useOn), Asm.call(HOOKS, "onUseItemOnBlock", "(" + ITEM_STACK + PLAYER + WORLD + POS + HAND + FACING + "FFF)V")));
        });

        registry.patch("net.minecraft.entity.EntityLivingBase", (node) ->
        {
            MethodNode damage = Asm.method(node, "damageEntity", "func_70665_d", "(Lnet/minecraft/util/DamageSource;F)V");

            Asm.head(damage, Asm.list(Asm.loadAll(damage), Asm.call(HOOKS, "onDamageEntity", "(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/util/DamageSource;F)V")));
        });

        registry.patch("net.minecraft.entity.player.EntityPlayer", (node) ->
        {
            MethodNode write = Asm.method(node, "writeEntityToNBT", "func_70014_b", "(" + NBT + ")V");
            MethodNode read = Asm.method(node, "readEntityFromNBT", "func_70037_a", "(" + NBT + ")V");
            MethodNode size = Asm.method(node, "updateSize", "func_184808_cD", "()V");
            MethodNode eye = Asm.method(node, "getEyeHeight", "func_70047_e", "()F");
            MethodNode update = Asm.method(node, "onUpdate", "func_70071_h_", "()V");
            MethodNode living = Asm.method(node, "onLivingUpdate", "func_70636_d", "()V");
            MethodNode drop = Asm.method(node, "dropItem", "func_146097_a", "(" + ITEM_STACK + "ZZ)" + ENTITY_ITEM);

            Asm.addInterface(node, "mchorse/bbs_mod/morphing/IMorphProvider");
            Asm.addLazyField(node, "bbs$morph", "mchorse/bbs_mod/morphing/Morph", "getMorph", HOOKS, "createMorph");

            Asm.tail(write, Asm.list(Asm.loadAll(write), Asm.call(HOOKS, "onWritePlayerNbt", "(" + PLAYER + NBT + ")V")));
            Asm.tail(read, Asm.list(Asm.loadAll(read), Asm.call(HOOKS, "onReadPlayerNbt", "(" + PLAYER + NBT + ")V")));
            Asm.beforeReturns(size, () -> Asm.list(Asm.loadAll(size), Asm.call(HOOKS, "onUpdatePlayerSize", "(" + PLAYER + ")V")));
            Asm.returnHead(eye, Asm.list(Asm.loadAll(eye), Asm.call(HOOKS, "getPlayerEyeHeight", "(" + PLAYER + ")Ljava/lang/Float;")));
            Asm.head(update, Asm.list(Asm.loadAll(update), Asm.call(HOOKS, "updateMorph", "(" + PLAYER + ")V")));
            Asm.beforeReturns(drop, () -> Asm.list(new VarInsnNode(Opcodes.ALOAD, 0), Asm.call(HOOKS, "onDropItem", "(" + ENTITY_ITEM + PLAYER + ")" + ENTITY_ITEM)));

            for (MethodInsnNode call : Asm.invokes(living, "getWalkSpeed", "func_75094_b", "()F"))
            {
                Asm.replace(living, call, Asm.list(new VarInsnNode(Opcodes.ALOAD, 0), Asm.call(HOOKS, "getWalkSpeed", "(Lnet/minecraft/entity/player/PlayerCapabilities;" + PLAYER + ")F")));
            }
        });

        registry.patch("net.minecraft.network.NetHandlerPlayServer", (node) ->
        {
            MethodNode command = Asm.method(node, "handleSlashCommand", "func_147361_d", "(Ljava/lang/String;)V");
            MethodNode useOnBlock = Asm.method(node, "processTryUseItemOnBlock", "func_184337_a", "(Lnet/minecraft/network/play/client/CPacketPlayerTryUseItemOnBlock;)V");

            Asm.head(command, Asm.list(Asm.loadAll(command), Asm.call(HOOKS, "onSlashCommand", "(" + HANDLER + "Ljava/lang/String;)V")));

            for (MethodInsnNode call : Asm.invokes(useOnBlock, "processRightClickBlock", "func_187251_a", RIGHT_CLICK))
            {
                String hook = "(" + MANAGER + PLAYER + WORLD + ITEM_STACK + HAND + POS + FACING + "FFF" + HANDLER + ")Lnet/minecraft/util/EnumActionResult;";

                Asm.replace(useOnBlock, call, Asm.list(new VarInsnNode(Opcodes.ALOAD, 0), Asm.call(HOOKS, "processRightClickBlock", hook)));
            }
        });

        registry.patch("net.minecraft.world.WorldServer", (node) ->
        {
            MethodNode spawn = Asm.method(node, "spawnEntity", "func_72838_d", "(Lnet/minecraft/entity/Entity;)Z");

            Asm.head(spawn, Asm.list(new VarInsnNode(Opcodes.ALOAD, 1), Asm.call(HOOKS, "onSpawnEntity", "(Lnet/minecraft/entity/Entity;)V")));
        });

        registry.patch("net.minecraft.world.World", (node) ->
        {
            MethodNode set = Asm.method(node, "setBlockState", "func_180501_a", "(" + POS + STATE + "I)Z");
            MethodNode progress = Asm.method(node, "sendBlockBreakProgress", "func_175715_c", "(I" + POS + "I)V");

            Asm.head(set, Asm.list(Asm.loadAll(set), Asm.call(HOOKS, "onSetBlockState", "(" + WORLD + POS + STATE + "I)V")));
            Asm.head(progress, Asm.list(Asm.loadAll(progress), Asm.call(HOOKS, "onBlockBreakProgress", "(" + WORLD + "I" + POS + "I)V")));
        });
    }

    private CommonPatches()
    {}
}
