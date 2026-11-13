package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.logging.LogUtils;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.mixin.client.ShaderProgramAccessor;
import net.minecraft.client.gl.GlProgramManager;
import net.minecraft.client.gl.ShaderProgram;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Captures the Iris specular (_s) texels of everything drawn into a framebuffer, into its
 * second colour attachment, in the same draw calls as the colour.
 *
 * While a capture is active, every {@link ShaderProgram} bound for that framebuffer is
 * swapped for a copy whose fragment shader also writes the specular texel at the UV where
 * it samples Sampler0. Coverage, discards and depth stay exactly those of the original.
 */
public class SpecularCapture
{
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int SPECULAR_UNIT = 15;
    private static final String SPECULAR_OUTPUT = "bbs_Specular";
    private static final Pattern HEADER = Pattern.compile("(?m)^[ \\t]*#[ \\t]*(version|extension)\\b.*$");
    private static final Pattern OUTPUT = Pattern.compile("(?m)^\\s*out\\s+vec4\\s+(\\w+)\\s*;");
    private static final Pattern MAIN = Pattern.compile("void\\s+main\\s*\\(\\s*(?:void\\s*)?\\)\\s*\\{");
    private static final Pattern ALBEDO_SAMPLE = Pattern.compile("\\btexture\\s*\\(\\s*Sampler0\\s*,");
    private static final String DECLARATIONS = "\n" +
        "uniform sampler2D bbs_SpecularSampler;\n" +
        "out vec4 " + SPECULAR_OUTPUT + ";\n" +
        "\n" +
        "vec4 bbs_albedo(sampler2D albedo, vec2 uv)\n" +
        "{\n" +
        "    " + SPECULAR_OUTPUT + " = texture(bbs_SpecularSampler, uv);\n" +
        "\n" +
        "    return texture(albedo, uv);\n" +
        "}\n" +
        "\n" +
        "vec4 bbs_albedo(sampler2D albedo, vec2 uv, float bias)\n" +
        "{\n" +
        "    " + SPECULAR_OUTPUT + " = texture(bbs_SpecularSampler, uv);\n" +
        "\n" +
        "    return texture(albedo, uv, bias);\n" +
        "}\n";
    private static final Substitute FAILED = new Substitute();

    private static final Map<ShaderProgram, Substitute> substitutes = new IdentityHashMap<>();
    private static final FloatBuffer floats = BufferUtils.createFloatBuffer(16);
    private static final IntBuffer ints = BufferUtils.createIntBuffer(4);

    private static Framebuffer target;
    private static int drawBuffers;

    public static boolean isActive()
    {
        return target != null;
    }

    /**
     * Starts capturing into the given framebuffer, or suspends the current capture when
     * it is null. The framebuffer must be bound and have its specular texture attached
     * as the second colour attachment. Returns the capture to give back to {@link #end(Framebuffer)}.
     */
    public static Framebuffer begin(Framebuffer framebuffer)
    {
        Framebuffer previous = target;

        target = framebuffer;
        drawBuffers = 0;

        if (framebuffer != null)
        {
            setDrawBuffers(2);
        }

        return previous;
    }

    public static void end(Framebuffer previous)
    {
        if (target != null)
        {
            int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);

            for (Substitute substitute : substitutes.values())
            {
                if (substitute != FAILED && substitute.program == program)
                {
                    GlProgramManager.useProgram(0);
                    ShaderProgramAccessor.bbs$setActiveProgramGlRef(-1);

                    break;
                }
            }

            int active = GlStateManager._getActiveTexture();

            GL13.glActiveTexture(GL13.GL_TEXTURE0 + SPECULAR_UNIT);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
            GL13.glActiveTexture(active);

            RenderStates.bindDrawFramebuffer(target.id);
            GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);

            if (GL11.glIsEnabled(GL11.GL_BLEND))
            {
                GL30.glEnablei(GL11.GL_BLEND, 1);
            }
        }

        target = previous;
        drawBuffers = 0;
    }

    public static void substitute(ShaderProgram program)
    {
        if (target == null || GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) != target.id)
        {
            return;
        }

        Substitute substitute = substitutes.computeIfAbsent(program, SpecularCapture::create);

        if (substitute == FAILED)
        {
            setDrawBuffers(1);

            return;
        }

        setDrawBuffers(2);

        int specular = 0;

        if (substitute.albedoSampler >= 0)
        {
            int unit = GL20.glGetUniformi(program.getGlRef(), substitute.albedoSampler);
            int active = GlStateManager._getActiveTexture();

            GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);

            int albedo = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

            GL13.glActiveTexture(active);

            /* The lookup may load a PBR holder through GlStateManager, which must see the
             * active unit its cache believes in, so the raw unit switch is undone first. */
            specular = BBSRendering.getIrisSpecularTexture(albedo);
        }

        int active = GlStateManager._getActiveTexture();

        GL13.glActiveTexture(GL13.GL_TEXTURE0 + SPECULAR_UNIT);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, specular);
        GL13.glActiveTexture(active);

        GlProgramManager.useProgram(substitute.program);
        ShaderProgramAccessor.bbs$setActiveProgramGlRef(substitute.program);
        substitute.copyUniforms(program.getGlRef());
        GL20.glUniform1i(substitute.specularSampler, SPECULAR_UNIT);
        GL30.glDisablei(GL11.GL_BLEND, 1);
    }

    /**
     * Makes the original program current again, if its substitute is the current one, so
     * that uniform uploads land on the original. Call {@link #substitute(ShaderProgram)}
     * afterwards when it returns true.
     */
    public static boolean restore(ShaderProgram program)
    {
        Substitute substitute = substitutes.get(program);

        if (target == null || substitute == null || substitute == FAILED || GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) != substitute.program)
        {
            return false;
        }

        GlProgramManager.useProgram(program.getGlRef());
        ShaderProgramAccessor.bbs$setActiveProgramGlRef(program.getGlRef());

        return true;
    }

    /**
     * GL_BLEND enabled without an index turns blending on for every draw buffer. Specular
     * texels must replace what is below them: their alpha is emission, not coverage.
     */
    public static void onEnableBlend()
    {
        if (target != null && drawBuffers == 2)
        {
            GL30.glDisablei(GL11.GL_BLEND, 1);
        }
    }

    public static void release(ShaderProgram program)
    {
        Substitute substitute = substitutes.remove(program);

        if (substitute != null && substitute != FAILED)
        {
            GL20.glDeleteProgram(substitute.program);
            GL20.glDeleteShader(substitute.fragment);
        }
    }

    private static void setDrawBuffers(int count)
    {
        if (drawBuffers == count)
        {
            return;
        }

        drawBuffers = count;

        try (MemoryStack stack = MemoryStack.stackPush())
        {
            IntBuffer buffers = stack.ints(GL30.GL_COLOR_ATTACHMENT0, count == 2 ? GL30.GL_COLOR_ATTACHMENT1 : GL11.GL_NONE);

            GL20.glDrawBuffers(buffers);
        }
    }

    private static Substitute create(ShaderProgram program)
    {
        int ref = program.getGlRef();
        int vertex = 0;
        int fragment = 0;

        try (MemoryStack stack = MemoryStack.stackPush())
        {
            IntBuffer count = stack.mallocInt(1);
            IntBuffer shaders = stack.mallocInt(8);

            GL20.glGetAttachedShaders(ref, count, shaders);

            for (int i = 0; i < count.get(0); i++)
            {
                int shader = shaders.get(i);
                int type = GL20.glGetShaderi(shader, GL20.GL_SHADER_TYPE);

                if (type == GL20.GL_VERTEX_SHADER)
                {
                    vertex = shader;
                }
                else if (type == GL20.GL_FRAGMENT_SHADER)
                {
                    fragment = shader;
                }
            }
        }

        if (vertex == 0 || fragment == 0)
        {
            return fail(program, "no attached vertex and fragment shaders");
        }

        String source = GL20.glGetShaderSource(fragment);
        Matcher output = OUTPUT.matcher(source);
        Matcher main = MAIN.matcher(source);

        if (!output.find() || !main.find())
        {
            return fail(program, "no vec4 output or main()");
        }

        String patched = patch(source, main.end());
        int patchedFragment = GL20.glCreateShader(GL20.GL_FRAGMENT_SHADER);

        GL20.glShaderSource(patchedFragment, patched);
        GL20.glCompileShader(patchedFragment);

        if (GL20.glGetShaderi(patchedFragment, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE)
        {
            String log = GL20.glGetShaderInfoLog(patchedFragment);

            GL20.glDeleteShader(patchedFragment);

            return fail(program, log);
        }

        int substituteProgram = GL20.glCreateProgram();

        GL20.glAttachShader(substituteProgram, vertex);
        GL20.glAttachShader(substituteProgram, patchedFragment);
        copyAttributeLocations(ref, substituteProgram);
        GL30.glBindFragDataLocation(substituteProgram, 0, output.group(1));
        GL30.glBindFragDataLocation(substituteProgram, 1, SPECULAR_OUTPUT);
        GL20.glLinkProgram(substituteProgram);

        if (GL20.glGetProgrami(substituteProgram, GL20.GL_LINK_STATUS) == GL11.GL_FALSE)
        {
            String log = GL20.glGetProgramInfoLog(substituteProgram);

            GL20.glDeleteProgram(substituteProgram);
            GL20.glDeleteShader(patchedFragment);

            return fail(program, log);
        }

        Substitute substitute = new Substitute();

        substitute.program = substituteProgram;
        substitute.fragment = patchedFragment;
        substitute.albedoSampler = GL20.glGetUniformLocation(ref, "Sampler0");
        substitute.specularSampler = GL20.glGetUniformLocation(substituteProgram, "bbs_SpecularSampler");
        collectUniforms(ref, substitute);

        return substitute;
    }

    private static String patch(String source, int mainBody)
    {
        Matcher header = HEADER.matcher(source);
        int declarations = 0;

        while (header.find())
        {
            declarations = header.end();
        }

        String body = source.substring(declarations, mainBody) + "\n    " + SPECULAR_OUTPUT + " = vec4(0.0);" + source.substring(mainBody);

        body = ALBEDO_SAMPLE.matcher(body).replaceAll("bbs_albedo(Sampler0,");

        return source.substring(0, declarations) + DECLARATIONS + body;
    }

    private static void copyAttributeLocations(int source, int target)
    {
        try (MemoryStack stack = MemoryStack.stackPush())
        {
            IntBuffer size = stack.mallocInt(1);
            IntBuffer type = stack.mallocInt(1);
            int count = GL20.glGetProgrami(source, GL20.GL_ACTIVE_ATTRIBUTES);

            for (int i = 0; i < count; i++)
            {
                String name = GL20.glGetActiveAttrib(source, i, size, type);
                int location = GL20.glGetAttribLocation(source, name);

                if (location >= 0)
                {
                    GL20.glBindAttribLocation(target, location, name);
                }
            }
        }
    }

    private static void collectUniforms(int source, Substitute substitute)
    {
        try (MemoryStack stack = MemoryStack.stackPush())
        {
            IntBuffer size = stack.mallocInt(1);
            IntBuffer type = stack.mallocInt(1);
            int count = GL20.glGetProgrami(source, GL20.GL_ACTIVE_UNIFORMS);

            for (int i = 0; i < count; i++)
            {
                String name = GL20.glGetActiveUniform(source, i, size, type);

                if (name.startsWith("gl_"))
                {
                    continue;
                }

                int elements = size.get(0);
                String base = name.endsWith("[0]") ? name.substring(0, name.length() - 3) : name;

                for (int j = 0; j < elements; j++)
                {
                    String element = elements > 1 ? base + "[" + j + "]" : name;
                    int from = GL20.glGetUniformLocation(source, element);
                    int to = GL20.glGetUniformLocation(substitute.program, element);

                    if (from >= 0 && to >= 0)
                    {
                        substitute.uniforms.add(new int[] {from, to, type.get(0)});
                    }
                }
            }
        }
    }

    private static Substitute fail(ShaderProgram program, String reason)
    {
        LOGGER.warn("Specular capture can't patch shader \"{}\": {}", program.getName(), reason);

        return FAILED;
    }

    private static class Substitute
    {
        public int program;
        public int fragment;
        public int albedoSampler = -1;
        public int specularSampler = -1;
        public final List<int[]> uniforms = new ArrayList<>();

        public void copyUniforms(int source)
        {
            for (int[] uniform : this.uniforms)
            {
                copyUniform(source, uniform[0], uniform[1], uniform[2]);
            }
        }

        private static void copyUniform(int source, int from, int to, int type)
        {
            switch (type)
            {
                case GL11.GL_FLOAT, GL20.GL_FLOAT_VEC2, GL20.GL_FLOAT_VEC3, GL20.GL_FLOAT_VEC4 ->
                {
                    int components = type == GL11.GL_FLOAT ? 1 : type - GL20.GL_FLOAT_VEC2 + 2;

                    floats.clear();
                    GL20.glGetUniformfv(source, from, floats);
                    floats.limit(components);

                    switch (components)
                    {
                        case 1 -> GL20.glUniform1fv(to, floats);
                        case 2 -> GL20.glUniform2fv(to, floats);
                        case 3 -> GL20.glUniform3fv(to, floats);
                        default -> GL20.glUniform4fv(to, floats);
                    }
                }
                case GL20.GL_FLOAT_MAT2, GL20.GL_FLOAT_MAT3, GL20.GL_FLOAT_MAT4, GL21.GL_FLOAT_MAT2x3, GL21.GL_FLOAT_MAT2x4, GL21.GL_FLOAT_MAT3x2, GL21.GL_FLOAT_MAT3x4, GL21.GL_FLOAT_MAT4x2, GL21.GL_FLOAT_MAT4x3 ->
                {
                    floats.clear();
                    GL20.glGetUniformfv(source, from, floats);

                    switch (type)
                    {
                        case GL20.GL_FLOAT_MAT2 -> GL20.glUniformMatrix2fv(to, false, floats.limit(4));
                        case GL20.GL_FLOAT_MAT3 -> GL20.glUniformMatrix3fv(to, false, floats.limit(9));
                        case GL20.GL_FLOAT_MAT4 -> GL20.glUniformMatrix4fv(to, false, floats.limit(16));
                        case GL21.GL_FLOAT_MAT2x3 -> GL21.glUniformMatrix2x3fv(to, false, floats.limit(6));
                        case GL21.GL_FLOAT_MAT2x4 -> GL21.glUniformMatrix2x4fv(to, false, floats.limit(8));
                        case GL21.GL_FLOAT_MAT3x2 -> GL21.glUniformMatrix3x2fv(to, false, floats.limit(6));
                        case GL21.GL_FLOAT_MAT3x4 -> GL21.glUniformMatrix3x4fv(to, false, floats.limit(12));
                        case GL21.GL_FLOAT_MAT4x2 -> GL21.glUniformMatrix4x2fv(to, false, floats.limit(8));
                        default -> GL21.glUniformMatrix4x3fv(to, false, floats.limit(12));
                    }
                }
                case GL30.GL_UNSIGNED_INT, GL30.GL_UNSIGNED_INT_VEC2, GL30.GL_UNSIGNED_INT_VEC3, GL30.GL_UNSIGNED_INT_VEC4 ->
                {
                    int components = type == GL30.GL_UNSIGNED_INT ? 1 : type - GL30.GL_UNSIGNED_INT_VEC2 + 2;

                    ints.clear();
                    GL30.glGetUniformuiv(source, from, ints);
                    ints.limit(components);

                    switch (components)
                    {
                        case 1 -> GL30.glUniform1uiv(to, ints);
                        case 2 -> GL30.glUniform2uiv(to, ints);
                        case 3 -> GL30.glUniform3uiv(to, ints);
                        default -> GL30.glUniform4uiv(to, ints);
                    }
                }
                default ->
                {
                    int components = getIntComponents(type);

                    ints.clear();
                    GL20.glGetUniformiv(source, from, ints);
                    ints.limit(components);

                    switch (components)
                    {
                        case 1 -> GL20.glUniform1iv(to, ints);
                        case 2 -> GL20.glUniform2iv(to, ints);
                        case 3 -> GL20.glUniform3iv(to, ints);
                        default -> GL20.glUniform4iv(to, ints);
                    }
                }
            }
        }

        private static int getIntComponents(int type)
        {
            return switch (type)
            {
                case GL20.GL_INT_VEC2, GL20.GL_BOOL_VEC2 -> 2;
                case GL20.GL_INT_VEC3, GL20.GL_BOOL_VEC3 -> 3;
                case GL20.GL_INT_VEC4, GL20.GL_BOOL_VEC4 -> 4;
                default -> 1;
            };
        }
    }
}
