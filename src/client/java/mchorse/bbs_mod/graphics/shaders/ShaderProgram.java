package mchorse.bbs_mod.graphics.shaders;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.vertex.VertexFormat;
import mchorse.bbs_mod.utils.FIOUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.IResource;
import mchorse.bbs_mod.client.CoreShaderOpacity;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ShaderProgram implements AutoCloseable
{
    private static final Pattern IMPORT = Pattern.compile("(?m)^\\s*#moj_import\\s+[<\"]([^>\"]+)[>\"]\\s*$");

    public final Uniform projectionMat;
    public final Uniform modelViewMat;
    public final Uniform viewRotationMat;
    public final Uniform fogStart;
    public final Uniform fogEnd;
    public final Uniform fogColor;
    public final Uniform fogShape;
    public final Uniform colorModulator;
    public final Uniform gameTime;
    public final Uniform textureMat;

    private final VertexFormat format;
    private final Map<String, Uniform> uniforms = new LinkedHashMap<>();
    private final Map<String, Integer> samplers = new LinkedHashMap<>();
    private final Deque<Binding> bindings = new ArrayDeque<>();
    private int program;

    private static String read(String path) throws IOException
    {
        ResourceLocation location = new ResourceLocation("bbs", "shaders/" + path);

        try (IResource resource = Minecraft.getMinecraft().getResourceManager().getResource(location); InputStream stream = resource.getInputStream())
        {
            return FIOUtils.readText(stream);
        }
    }

    private static String preprocess(String source, Set<String> imported) throws IOException
    {
        Matcher matcher = IMPORT.matcher(source);
        StringBuffer result = new StringBuffer();

        while (matcher.find())
        {
            String path = matcher.group(1);
            String included = imported.add(path) ? preprocess(read("include/" + path), imported) : "";

            matcher.appendReplacement(result, Matcher.quoteReplacement(included));
        }

        matcher.appendTail(result);

        return result.toString();
    }

    private static int compile(String name, int type, String extension) throws IOException
    {
        int shader = GL20.glCreateShader(type);

        try
        {
            GL20.glShaderSource(shader, CoreShaderOpacity.fixOpacity(preprocess(read("core/" + name + extension), new HashSet<>())));
            GL20.glCompileShader(shader);

            if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0)
            {
                throw new IOException("Cannot compile shader " + name + extension + ": " + GL20.glGetShaderInfoLog(shader, 32768));
            }

            return shader;
        }
        catch (IOException | RuntimeException e)
        {
            GL20.glDeleteShader(shader);

            throw e;
        }
    }

    public ShaderProgram(String name, VertexFormat format) throws IOException
    {
        this.format = format;

        JsonObject json = new JsonParser().parse(read("core/" + name + ".json")).getAsJsonObject();
        int vertex = compile(json.get("vertex").getAsString(), GL20.GL_VERTEX_SHADER, ".vsh");
        int fragment = 0;

        try
        {
            fragment = compile(json.get("fragment").getAsString(), GL20.GL_FRAGMENT_SHADER, ".fsh");
            this.program = GL20.glCreateProgram();

            GL20.glAttachShader(this.program, vertex);
            GL20.glAttachShader(this.program, fragment);

            JsonArray attributes = json.getAsJsonArray("attributes");

            for (int i = 0; i < attributes.size(); i++)
            {
                GL20.glBindAttribLocation(this.program, i, attributes.get(i).getAsString());
            }

            GL20.glLinkProgram(this.program);

            if (GL20.glGetProgrami(this.program, GL20.GL_LINK_STATUS) == 0)
            {
                throw new IOException("Cannot link shader " + name + ": " + GL20.glGetProgramInfoLog(this.program, 32768));
            }

            if (json.has("uniforms"))
            {
                for (JsonElement element : json.getAsJsonArray("uniforms"))
                {
                    JsonObject definition = element.getAsJsonObject();
                    String uniformName = definition.get("name").getAsString();
                    Uniform uniform = new Uniform(this.program, uniformName, definition.get("type").getAsString(), definition.get("count").getAsInt());
                    JsonArray values = definition.getAsJsonArray("values");
                    float[] initial = new float[values.size()];

                    for (int i = 0; i < initial.length; i++)
                    {
                        initial[i] = values.get(i).getAsFloat();
                    }

                    uniform.set(initial);
                    this.uniforms.put(uniformName, uniform);
                }
            }

            if (json.has("samplers"))
            {
                for (JsonElement sampler : json.getAsJsonArray("samplers"))
                {
                    this.samplers.put(sampler.getAsJsonObject().get("name").getAsString(), 0);
                }
            }
        }
        catch (IOException | RuntimeException e)
        {
            this.close();

            throw e;
        }
        finally
        {
            GL20.glDeleteShader(vertex);

            if (fragment != 0) GL20.glDeleteShader(fragment);
        }

        this.projectionMat = this.getUniform("ProjMat");
        this.modelViewMat = this.getUniform("ModelViewMat");
        this.viewRotationMat = this.getUniform("IViewRotMat");
        this.fogStart = this.getUniform("FogStart");
        this.fogEnd = this.getUniform("FogEnd");
        this.fogColor = this.getUniform("FogColor");
        this.fogShape = this.getUniform("FogShape");
        this.colorModulator = this.getUniform("ColorModulator");
        this.gameTime = this.getUniform("GameTime");
        this.textureMat = this.getUniform("TextureMat");
    }

    public VertexFormat getFormat()
    {
        return this.format;
    }

    public int getGlRef()
    {
        return this.program;
    }

    public Uniform getUniform(String name)
    {
        return this.uniforms.get(name);
    }

    public void addSampler(String name, int texture)
    {
        if (this.samplers.containsKey(name))
        {
            this.samplers.put(name, texture);
        }
    }

    public void bind()
    {
        Binding binding = new Binding(GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM), GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE), this.samplers.size());

        this.bindings.push(binding);
        GL20.glUseProgram(this.program);

        int unit = 0;

        for (Map.Entry<String, Integer> sampler : this.samplers.entrySet())
        {
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE0 + unit);
            binding.textures[unit] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            GlStateManager.bindTexture(sampler.getValue());
            GL20.glUniform1i(GL20.glGetUniformLocation(this.program, sampler.getKey()), unit++);
        }

        GlStateManager.setActiveTexture(binding.activeTexture);
        this.uploadUniforms();
    }

    public void uploadUniforms()
    {
        for (Uniform uniform : this.uniforms.values())
        {
            uniform.upload();
        }
    }

    public void unbind()
    {
        if (this.bindings.isEmpty())
        {
            return;
        }

        Binding binding = this.bindings.pop();

        for (int i = 0; i < binding.textures.length; i++)
        {
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE0 + i);
            GlStateManager.bindTexture(binding.textures[i]);
        }

        GlStateManager.setActiveTexture(binding.activeTexture);
        GL20.glUseProgram(binding.program);
    }

    @Override
    public void close()
    {
        while (!this.bindings.isEmpty())
        {
            this.unbind();
        }

        if (this.program != 0)
        {
            GL20.glDeleteProgram(this.program);
            this.program = 0;
        }
    }

    private static class Binding
    {
        private final int program;
        private final int activeTexture;
        private final int[] textures;

        private Binding(int program, int activeTexture, int samplers)
        {
            this.program = program;
            this.activeTexture = activeTexture;
            this.textures = new int[samplers];
        }
    }
}
