package mchorse.bbs_mod.core;

import net.minecraft.launchwrapper.IClassTransformer;
import net.minecraftforge.fml.relauncher.FMLLaunchHandler;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.ClassNode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Applies the BBS bytecode patches. Registered by {@link BBSCorePlugin} with a
 * sorting index after FML's deobfuscation, so classes arrive with MCP class
 * names and SRG (production) or MCP (development) member names.
 */
public final class BBSClassTransformer implements IClassTransformer
{
    private static final Logger LOGGER = LogManager.getLogger("BBS");

    private final Map<String, List<Patch>> patches = new HashMap<>();

    public BBSClassTransformer()
    {
        Registry registry = new Registry(this.patches);

        CommonPatches.register(registry);

        if (FMLLaunchHandler.side().isClient())
        {
            ClientPatches.register(registry);
            OptifinePatches.register(registry);
        }
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes)
    {
        List<Patch> list = bytes == null ? null : this.patches.get(transformedName);

        if (list == null)
        {
            return bytes;
        }

        ClassNode node = new ClassNode();

        new ClassReader(bytes).accept(node, 0);

        for (Patch patch : list)
        {
            try
            {
                patch.apply.accept(node);
            }
            catch (RuntimeException e)
            {
                if (patch.required)
                {
                    throw new IllegalStateException("BBS failed to patch " + transformedName, e);
                }

                LOGGER.warn("BBS skipped an optional patch of " + transformedName + ": " + e.getMessage());
            }
        }

        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);

        node.accept(writer);

        return writer.toByteArray();
    }

    public static final class Registry
    {
        private final Map<String, List<Patch>> patches;

        private Registry(Map<String, List<Patch>> patches)
        {
            this.patches = patches;
        }

        public void patch(String className, Consumer<ClassNode> apply)
        {
            this.add(className, new Patch(apply, true));
        }

        /**
         * A patch whose failure is only logged, for targets that other mods
         * (OptiFine) may change or remove.
         */
        public void optional(String className, Consumer<ClassNode> apply)
        {
            this.add(className, new Patch(apply, false));
        }

        private void add(String className, Patch patch)
        {
            this.patches.computeIfAbsent(className, (key) -> new ArrayList<>()).add(patch);
        }
    }

    private static final class Patch
    {
        private final Consumer<ClassNode> apply;
        private final boolean required;

        private Patch(Consumer<ClassNode> apply, boolean required)
        {
            this.apply = apply;
            this.required = required;
        }
    }
}
