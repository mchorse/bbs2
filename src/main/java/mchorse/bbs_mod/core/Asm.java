package mchorse.bbs_mod.core;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Bytecode helpers for {@link BBSClassTransformer}. Members are matched by
 * their MCP name (development) or SRG name (production), because the
 * transformer runs after FML's deobfuscation remapper.
 */
public final class Asm
{

    public static boolean is(String actual, String mcp, String srg)
    {
        return actual.equals(mcp) || (srg != null && actual.equals(srg));
    }

    public static MethodNode find(ClassNode node, String mcp, String srg, String desc)
    {
        for (MethodNode method : node.methods)
        {
            if (is(method.name, mcp, srg) && method.desc.equals(desc))
            {
                return method;
            }
        }

        return null;
    }

    public static MethodNode method(ClassNode node, String mcp, String srg, String desc)
    {
        MethodNode method = find(node, mcp, srg, desc);

        if (method == null)
        {
            throw new IllegalStateException("BBS could not find " + node.name + "." + mcp + desc);
        }

        return method;
    }

    /**
     * Every method with the given name, regardless of its descriptor.
     */
    public static List<MethodNode> methods(ClassNode node, String name)
    {
        List<MethodNode> found = new ArrayList<>();

        for (MethodNode method : node.methods)
        {
            if (method.name.equals(name))
            {
                found.add(method);
            }
        }

        if (found.isEmpty())
        {
            throw new IllegalStateException("BBS could not find " + node.name + "." + name);
        }

        return found;
    }

    public static List<MethodInsnNode> invokes(MethodNode method, String mcp, String srg, String desc)
    {
        List<MethodInsnNode> found = new ArrayList<>();

        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext())
        {
            if (insn instanceof MethodInsnNode)
            {
                MethodInsnNode call = (MethodInsnNode) insn;

                if (is(call.name, mcp, srg) && call.desc.equals(desc))
                {
                    found.add(call);
                }
            }
        }

        if (found.isEmpty())
        {
            throw new IllegalStateException("BBS could not find a call to " + mcp + desc + " in " + method.name);
        }

        return found;
    }

    public static MethodInsnNode invoke(MethodNode method, String mcp, String srg, String desc, int ordinal)
    {
        List<MethodInsnNode> found = invokes(method, mcp, srg, desc);

        if (ordinal >= found.size())
        {
            throw new IllegalStateException("BBS could not find call #" + ordinal + " to " + mcp + desc + " in " + method.name);
        }

        return found.get(ordinal);
    }

    public static List<FieldInsnNode> fields(MethodNode method, int opcode, String mcp, String srg)
    {
        List<FieldInsnNode> found = new ArrayList<>();

        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext())
        {
            if (insn.getOpcode() == opcode && is(((FieldInsnNode) insn).name, mcp, srg))
            {
                found.add((FieldInsnNode) insn);
            }
        }

        if (found.isEmpty())
        {
            throw new IllegalStateException("BBS could not find a field access to " + mcp + " in " + method.name);
        }

        return found;
    }

    public static FieldInsnNode field(MethodNode method, int opcode, String mcp, String srg, int ordinal)
    {
        List<FieldInsnNode> found = fields(method, opcode, mcp, srg);

        if (ordinal >= found.size())
        {
            throw new IllegalStateException("BBS could not find field access #" + ordinal + " to " + mcp + " in " + method.name);
        }

        return found.get(ordinal);
    }

    public static List<LdcInsnNode> constants(MethodNode method, Object value)
    {
        List<LdcInsnNode> found = new ArrayList<>();

        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext())
        {
            if (insn instanceof LdcInsnNode && value.equals(((LdcInsnNode) insn).cst))
            {
                found.add((LdcInsnNode) insn);
            }
        }

        if (found.isEmpty())
        {
            throw new IllegalStateException("BBS could not find constant " + value + " in " + method.name);
        }

        return found;
    }

    /**
     * Load <code>this</code> (for instance methods) followed by every argument.
     */
    public static InsnList loadAll(MethodNode method)
    {
        InsnList list = new InsnList();
        boolean isStatic = (method.access & Opcodes.ACC_STATIC) != 0;
        int index = 0;

        if (!isStatic)
        {
            list.add(new VarInsnNode(Opcodes.ALOAD, 0));
            index = 1;
        }

        for (Type type : Type.getArgumentTypes(method.desc))
        {
            list.add(new VarInsnNode(type.getOpcode(Opcodes.ILOAD), index));
            index += type.getSize();
        }

        return list;
    }

    /**
     * Load every argument, but not <code>this</code>.
     */
    public static InsnList loadArguments(MethodNode method)
    {
        InsnList list = loadAll(method);

        if ((method.access & Opcodes.ACC_STATIC) == 0)
        {
            list.remove(list.getFirst());
        }

        return list;
    }

    public static InsnList list(AbstractInsnNode... insns)
    {
        InsnList list = new InsnList();

        for (AbstractInsnNode insn : insns)
        {
            list.add(insn);
        }

        return list;
    }

    public static InsnList list(InsnList loads, AbstractInsnNode... insns)
    {
        InsnList list = new InsnList();

        list.add(loads);

        for (AbstractInsnNode insn : insns)
        {
            list.add(insn);
        }

        return list;
    }

    public static MethodInsnNode call(String owner, String name, String desc)
    {
        return new MethodInsnNode(Opcodes.INVOKESTATIC, owner, name, desc, false);
    }

    public static void head(MethodNode method, InsnList code)
    {
        method.instructions.insert(code);
    }

    /**
     * Insert <code>if (call) return;</code> at the start of a void method. The
     * call must leave a boolean on the stack.
     */
    public static void cancelHead(MethodNode method, InsnList call)
    {
        LabelNode resume = new LabelNode();
        InsnList code = new InsnList();

        code.add(call);
        code.add(new JumpInsnNode(Opcodes.IFEQ, resume));
        code.add(new InsnNode(Opcodes.RETURN));
        code.add(resume);
        code.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        /* Keeps our frame and a frame at the original first instruction on different offsets */
        code.add(new InsnNode(Opcodes.NOP));
        method.instructions.insert(code);
    }

    /**
     * Insert <code>Boxed value = call; if (value != null) return value;</code>
     * at the start of a method. The call must leave the boxed return type (or
     * null) on the stack.
     */
    public static void returnHead(MethodNode method, InsnList call)
    {
        Type returnType = Type.getReturnType(method.desc);
        String boxed = boxedType(returnType);
        LabelNode resume = new LabelNode();
        InsnList code = new InsnList();

        code.add(call);
        code.add(new InsnNode(Opcodes.DUP));
        code.add(new JumpInsnNode(Opcodes.IFNULL, resume));
        unbox(code, returnType, boxed);
        code.add(new InsnNode(returnType.getOpcode(Opcodes.IRETURN)));
        code.add(resume);
        code.add(new FrameNode(Opcodes.F_SAME1, 0, null, 1, new Object[] {boxed}));
        code.add(new InsnNode(Opcodes.POP));
        method.instructions.insert(code);
    }

    /**
     * Insert code before every return. Apply this before {@link #cancelHead}
     * or {@link #returnHead}, so the early return they add is not affected
     * (same as Mixin's RETURN injections).
     */
    public static void beforeReturns(MethodNode method, Supplier<InsnList> code)
    {
        for (AbstractInsnNode insn : returns(method))
        {
            method.instructions.insertBefore(insn, code.get());
        }
    }

    /**
     * Insert code before the last return only (Mixin's TAIL).
     */
    public static void tail(MethodNode method, InsnList code)
    {
        List<AbstractInsnNode> returns = returns(method);

        method.instructions.insertBefore(returns.get(returns.size() - 1), code);
    }

    public static void before(MethodNode method, AbstractInsnNode insn, InsnList code)
    {
        method.instructions.insertBefore(insn, code);
    }

    public static void after(MethodNode method, AbstractInsnNode insn, InsnList code)
    {
        method.instructions.insert(insn, code);
    }

    public static List<AbstractInsnNode> returns(MethodNode method)
    {
        List<AbstractInsnNode> found = new ArrayList<>();

        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext())
        {
            int opcode = insn.getOpcode();

            if (opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN)
            {
                found.add(insn);
            }
        }

        return found;
    }

    public static void replace(MethodNode method, AbstractInsnNode insn, InsnList code)
    {
        method.instructions.insertBefore(insn, code);
        method.instructions.remove(insn);
    }

    public static void addInterface(ClassNode node, String iface)
    {
        if (!node.interfaces.contains(iface))
        {
            node.interfaces.add(iface);
        }
    }

    /**
     * Add a private field and a public getter that lazily fills it from a
     * static factory taking the owner instance.
     */
    public static void addLazyField(ClassNode node, String field, String fieldType, String getter, String factoryOwner, String factory)
    {
        String desc = "L" + fieldType + ";";
        LabelNode ready = new LabelNode();
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, getter, "()" + desc, null, null);
        InsnList code = method.instructions;

        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE, field, desc, null, null));

        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, field, desc));
        code.add(new JumpInsnNode(Opcodes.IFNONNULL, ready));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(call(factoryOwner, factory, "(L" + node.name + ";)" + desc));
        code.add(new FieldInsnNode(Opcodes.PUTFIELD, node.name, field, desc));
        code.add(ready);
        code.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, field, desc));
        code.add(new InsnNode(Opcodes.ARETURN));
        node.methods.add(method);
    }

    private static String boxedType(Type type)
    {
        switch (type.getSort())
        {
            case Type.BOOLEAN: return "java/lang/Boolean";
            case Type.INT: return "java/lang/Integer";
            case Type.LONG: return "java/lang/Long";
            case Type.FLOAT: return "java/lang/Float";
            case Type.DOUBLE: return "java/lang/Double";
            case Type.OBJECT: return type.getInternalName();
            default: throw new IllegalArgumentException("BBS cannot box " + type);
        }
    }

    private static void unbox(InsnList code, Type type, String boxed)
    {
        switch (type.getSort())
        {
            case Type.BOOLEAN: code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, boxed, "booleanValue", "()Z", false)); break;
            case Type.INT: code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, boxed, "intValue", "()I", false)); break;
            case Type.LONG: code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, boxed, "longValue", "()J", false)); break;
            case Type.FLOAT: code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, boxed, "floatValue", "()F", false)); break;
            case Type.DOUBLE: code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, boxed, "doubleValue", "()D", false)); break;
            default: code.add(new TypeInsnNode(Opcodes.CHECKCAST, boxed)); break;
        }
    }

    private Asm()
    {}
}
