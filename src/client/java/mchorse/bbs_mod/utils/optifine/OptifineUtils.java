package mchorse.bbs_mod.utils.optifine;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureManager;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.resources.FilteredLink;
import mchorse.bbs_mod.utils.resources.MultiLink;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.WeakHashMap;

public class OptifineUtils
{
    private static final Class<?> SHADERS = findClass("net.optifine.shaders.Shaders");
    private static final Class<?> SHADERS_TEX = findClass("net.optifine.shaders.ShadersTex");
    private static final Class<?> PROGRAM = findClass("net.optifine.shaders.Program");
    private static final Map<String, Field> FIELDS = new HashMap<>();
    private static final Map<String, Method> METHODS = new HashMap<>();
    private static final Set<String> REPORTED = new HashSet<>();
    private static final Map<Texture, Link> TEXTURES = new WeakHashMap<>();
    private static final Map<Integer, Map<String, Integer>> UNIFORMS = new HashMap<>();
    private static final Map<String, Float> FRAME_VALUES = new HashMap<>();

    private static DynamicTexture defaultNormal;
    private static DynamicTexture defaultSpecular;
    private static boolean loadingCompanions;
    private static String lastPack = "(internal)";
    private static ShaderRenderStage renderStage = ShaderRenderStage.NONE;

    private static Class<?> findClass(String name)
    {
        try
        {
            return Class.forName(name, false, OptifineUtils.class.getClassLoader());
        }
        catch (ClassNotFoundException | LinkageError e)
        {
            return null;
        }
    }

    private static Object invoke(Object owner, String name, Class<?>[] parameters, Object... args)
    {
        if (owner == null)
        {
            return null;
        }

        Class<?> type = owner instanceof Class ? (Class<?>) owner : owner.getClass();
        String key = type.getName() + "." + name + Arrays.toString(parameters);

        try
        {
            Method method = METHODS.get(key);

            if (method == null)
            {
                method = type.getMethod(name, parameters);
                method.setAccessible(true);
                METHODS.put(key, method);
            }

            return method.invoke(owner instanceof Class ? null : owner, args);
        }
        catch (ReflectiveOperationException e)
        {
            report(key, e);

            return null;
        }
    }

    private static void report(String operation, Exception error)
    {
        if (REPORTED.add(operation))
        {
            System.err.println("[BBS] OptiFine integration failed: " + operation);
            error.printStackTrace();
        }
    }

    private static Field field(String name) throws ReflectiveOperationException
    {
        Field field = FIELDS.get(name);

        if (field == null)
        {
            field = SHADERS.getDeclaredField(name);
            field.setAccessible(true);
            FIELDS.put(name, field);
        }

        return field;
    }

    public static Object get(String name)
    {
        if (SHADERS != null)
        {
            try
            {
                return field(name).get(null);
            }
            catch (ReflectiveOperationException e)
            {
                report(name, e);
            }
        }

        return null;
    }

    public static void set(String name, Object value)
    {
        if (SHADERS != null)
        {
            try
            {
                field(name).set(null, value);
            }
            catch (ReflectiveOperationException e)
            {
                report(name, e);
            }
        }
    }

    public static boolean isPresent()
    {
        return SHADERS != null;
    }

    public static boolean isShaderPackEnabled()
    {
        return Boolean.TRUE.equals(get("shaderPackLoaded"));
    }

    public static boolean isShadowPass()
    {
        return Boolean.TRUE.equals(get("isShadowPass"));
    }

    public static boolean shouldOverrideShaders()
    {
        return isShaderPackEnabled() && Boolean.TRUE.equals(get("isRenderingWorld"));
    }

    public static void useProgram(Object program)
    {
        if (program != null)
        {
            invoke(SHADERS, "useProgram", new Class<?>[] {PROGRAM}, program);
        }
    }

    public static void nextEntity(Entity entity)
    {
        if (shouldOverrideShaders())
        {
            invoke(SHADERS, "nextEntity", new Class<?>[] {Entity.class}, entity);
        }
    }

    public static void nextBlockEntity(TileEntity entity)
    {
        if (shouldOverrideShaders())
        {
            invoke(SHADERS, "nextBlockEntity", new Class<?>[] {TileEntity.class}, entity);
        }
    }

    public static void renderOffscreen(Runnable render)
    {
        if (!isShaderPackEnabled())
        {
            render.run();

            return;
        }

        Object program = get("activeProgram");
        Object shadow = get("isShadowPass");
        Object world = get("isRenderingWorld");
        Object deferred = get("isRenderingDfb");
        Object glowing = get("isEntitiesGlowing");
        int rawProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);

        try
        {
            set("isShadowPass", false);
            set("isRenderingWorld", false);
            set("isRenderingDfb", false);
            set("isEntitiesGlowing", false);
            useProgram(get("ProgramNone"));
            render.run();
        }
        finally
        {
            /* Restore the program before the caller restores the world framebuffer. */
            useProgram(program);
            set("isShadowPass", shadow);
            set("isRenderingWorld", world);
            set("isRenderingDfb", deferred);
            set("isEntitiesGlowing", glowing);
            GL20.glUseProgram(rawProgram);
        }
    }

    public static List<String> getShaderPacks() throws IOException
    {
        Object packs = invoke(SHADERS, "listOfShaders", new Class<?>[0]);

        return packs instanceof List ? new ArrayList<>((List<String>) packs) : Collections.emptyList();
    }

    public static String getShaderPackName()
    {
        Object name = get("currentShaderName");

        return name instanceof String ? (String) name : "OFF";
    }

    public static void selectShaderPack(String name)
    {
        if (!isPresent())
        {
            return;
        }

        invoke(SHADERS, "setShaderPack", new Class<?>[] {String.class}, name);
        invoke(SHADERS, "storeConfig", new Class<?>[0]);
        invoke(SHADERS, "uninit", new Class<?>[0]);
    }

    public static void toggleShaderPack()
    {
        if (isShaderPackEnabled())
        {
            lastPack = getShaderPackName();
            selectShaderPack("OFF");
        }
        else
        {
            selectShaderPack(lastPack);
        }
    }

    public static List<String> getSliderProperties()
    {
        Object sliders = get("shaderPackOptionSliders");

        return sliders instanceof Set ? new ArrayList<>((Set<String>) sliders) : Collections.emptyList();
    }

    public static Map<String, String> getShadersRawLanguageMap(String language)
    {
        Map<String, String> translations = new HashMap<>();

        for (String locale : new String[] {"en_US", "en_us", language.replace('_', '-').split("-")[0] + "_" + language.substring(Math.max(language.length() - 2, 0)).toUpperCase(), language})
        {
            try (InputStream stream = (InputStream) invoke(SHADERS, "getShaderPackResourceStream", new Class<?>[] {String.class}, "/shaders/lang/" + locale + ".lang"))
            {
                if (stream != null)
                {
                    Properties properties = new Properties();

                    properties.load(new InputStreamReader(stream, StandardCharsets.UTF_8));

                    for (String key : properties.stringPropertyNames())
                    {
                        translations.put(key, properties.getProperty(key));
                    }
                }
            }
            catch (IOException e)
            {
                report("language " + locale, e);
            }
        }

        return translations;
    }

    public static Map<String, String> getShadersLanguageMap(String language)
    {
        Map<String, String> translations = getShadersRawLanguageMap(language);
        ShaderMenu menu = buildShaderMenu();

        if (menu != null)
        {
            Map<String, String> paths = new HashMap<>();

            collectPaths(menu, menu.mainScreen, "", translations, paths, new HashSet<>());
            translations.putAll(paths);
        }

        return translations;
    }

    private static void collectPaths(ShaderMenu menu, ShaderMenu.Screen screen, String prefix, Map<String, String> translations, Map<String, String> paths, Set<String> visited)
    {
        if (screen == null || !visited.add(screen.id))
        {
            return;
        }

        for (ShaderMenu.Cell cell : screen.cells)
        {
            if (cell.type == ShaderMenu.CellType.OPTION)
            {
                String key = "option." + cell.optionId;

                paths.put(key, prefix + translations.getOrDefault(key, cell.optionId));
            }
            else if (cell.type == ShaderMenu.CellType.LINK)
            {
                String title = translations.getOrDefault("screen." + cell.targetScreenId, cell.targetScreenId);

                collectPaths(menu, menu.getScreen(cell.targetScreenId), prefix + title + " > ", translations, paths, visited);
            }
        }
    }

    public static ShaderMenu buildShaderMenu()
    {
        if (!isShaderPackEnabled())
        {
            return null;
        }

        Map<String, ShaderMenu.Screen> screens = new LinkedHashMap<>();
        ShaderMenu.Screen root = buildScreen(null, screens, new HashSet<>());

        return new ShaderMenu(root, screens);
    }

    private static ShaderMenu.Screen buildScreen(String name, Map<String, ShaderMenu.Screen> screens, Set<String> visited)
    {
        String id = name == null ? ShaderMenu.MAIN_SCREEN : name;
        List<ShaderMenu.Cell> cells = new ArrayList<>();
        Object[] options = (Object[]) invoke(SHADERS, "getShaderPackOptions", new Class<?>[] {String.class}, name);
        Object columns = invoke(SHADERS, "getShaderPackColumns", new Class<?>[] {String.class, int.class}, name, 2);

        visited.add(id);

        if (options != null)
        {
            for (Object option : options)
            {
                if (option == null)
                {
                    cells.add(ShaderMenu.Cell.empty());

                    continue;
                }

                String key = (String) invoke(option, "getName", new Class<?>[0]);
                String value = (String) invoke(option, "getValue", new Class<?>[0]);
                String type = option.getClass().getSimpleName();

                if (type.equals("ShaderOptionScreen"))
                {
                    cells.add(ShaderMenu.Cell.link(key));

                    if (!visited.contains(key))
                    {
                        screens.put(key, buildScreen(key, screens, visited));
                    }
                }
                else if (type.equals("ShaderOptionProfile"))
                {
                    cells.add(ShaderMenu.Cell.profile(value));
                }
                else
                {
                    boolean slider = getSliderProperties().contains(key);
                    boolean bool = type.equals("ShaderOptionSwitch") || type.equals("ShaderOptionSwitchConst");

                    cells.add(ShaderMenu.Cell.option(key, slider, bool, ShaderCurves.variableMap.containsKey(key), value));
                }
            }
        }

        return new ShaderMenu.Screen(id, columns instanceof Number ? ((Number) columns).intValue() : 2, cells);
    }

    public static void resetUniforms()
    {
        UNIFORMS.clear();
        FRAME_VALUES.clear();
        renderStage = ShaderRenderStage.NONE;
        ShaderCurves.reset();
    }

    public static void setRenderStage(ShaderRenderStage stage)
    {
        if (renderStage == stage || !isShaderPackEnabled())
        {
            return;
        }

        renderStage = stage;
        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);

        if (program != 0)
        {
            Map<String, Integer> locations = UNIFORMS.computeIfAbsent(program, (id) -> new HashMap<>());

            GL20.glUniform1i(locations.computeIfAbsent("renderStage", (name) -> GL20.glGetUniformLocation(program, name)), stage.ordinal());
        }
    }

    public static void beginFrame()
    {
        FRAME_VALUES.clear();

        for (ShaderCurves.ShaderVariable variable : ShaderCurves.variableMap.values())
        {
            FRAME_VALUES.put(variable.uniformName, variable.getValue());
        }
    }

    public static void uploadUniforms()
    {
        if (!isShaderPackEnabled())
        {
            return;
        }

        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);

        if (program == 0)
        {
            return;
        }

        Map<String, Integer> locations = UNIFORMS.computeIfAbsent(program, (id) -> new HashMap<>());

        GL20.glUniform1i(locations.computeIfAbsent("renderStage", (name) -> GL20.glGetUniformLocation(program, name)), renderStage.ordinal());
        GL20.glUniform1f(locations.computeIfAbsent(ShaderSunRotation.UNIFORM, (name) -> GL20.glGetUniformLocation(program, name)), BBSRendering.getSunHorizontalRotation());

        for (ShaderCurves.ShaderVariable variable : ShaderCurves.variableMap.values())
        {
            int location = locations.computeIfAbsent(variable.uniformName, (name) -> GL20.glGetUniformLocation(program, name));
            float value = FRAME_VALUES.getOrDefault(variable.uniformName, variable.defaultValue);

            if (variable.integer)
            {
                GL20.glUniform1i(location, (int) value);
            }
            else
            {
                GL20.glUniform1f(location, value);
            }
        }
    }

    private static Link companion(Link link, String suffix)
    {
        if (link instanceof MultiLink multi)
        {
            MultiLink result = (MultiLink) multi.copy();

            for (FilteredLink child : result.children)
            {
                if (child.path != null)
                {
                    child.path = companion(child.path, suffix);
                }
            }

            return result;
        }

        return new Link(link.source, StringUtils.removeExtension(link.path) + suffix);
    }

    private static int companionTexture(TextureManager manager, Link link, String suffix, int frame, int fallback)
    {
        Texture texture = manager.getTexture(companion(link, suffix), TextureFilter.NEAREST, true);

        if (texture == null || texture == manager.getError())
        {
            return fallback;
        }

        if (frame >= 0 && texture.getParent() != null)
        {
            Texture animated = CollectionUtils.getSafe(texture.getParent().textures, frame);

            if (animated != null)
            {
                texture = animated;
            }
        }

        return texture.id;
    }

    public static void trackTexture(Texture texture)
    {
        if (!shouldOverrideShaders() || loadingCompanions || GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE) != GL13.GL_TEXTURE0)
        {
            return;
        }

        TextureManager manager = BBSModClient.getTextures();
        Link link = TEXTURES.get(texture);

        if (link == null)
        {
            link = CollectionUtils.getKey(manager.textures, texture);

            if (link == null && texture.getParent() != null)
            {
                link = CollectionUtils.getKey(manager.animatedTextures, texture.getParent());
            }

            if (link != null)
            {
                TEXTURES.put(texture, link);
            }
        }

        int active = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);

        loadingCompanions = true;

        try
        {
            if (defaultNormal == null)
            {
                defaultNormal = new DynamicTexture(1, 1);
                defaultSpecular = new DynamicTexture(1, 1);
                defaultNormal.getTextureData()[0] = 0xFF7F7FFF;
                defaultSpecular.getTextureData()[0] = 0;
                defaultNormal.updateDynamicTexture();
                defaultSpecular.updateDynamicTexture();
            }

            int frame = texture.getParent() == null ? -1 : texture.getParent().textures.indexOf(texture);
            int normal = defaultNormal.getGlTextureId();
            int specular = defaultSpecular.getGlTextureId();

            if (link != null)
            {
                normal = companionTexture(manager, link, "_n.png", frame, normal);
                specular = companionTexture(manager, link, "_s.png", frame, specular);
            }

            GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
            invoke(SHADERS_TEX, "bindTextures", new Class<?>[] {int.class, int.class, int.class}, texture.id, normal, specular);
        }
        finally
        {
            GlStateManager.setActiveTexture(active);
            loadingCompanions = false;
        }
    }

    public static float[] calculateTangents(float[] vertices, float[] normals, float[] uv)
    {
        return calculateTangents(new float[vertices.length / 3 * 4], vertices, normals, uv);
    }

    public static float[] calculateTangents(float[] tangents, float[] vertices, float[] normals, float[] uv)
    {
        int triangles = vertices.length / 9;

        if (normals.length != vertices.length || uv.length != triangles * 6 || tangents.length != triangles * 12)
        {
            throw new IllegalArgumentException("Mismatched model vertex attributes");
        }

        for (int triangle = 0; triangle < triangles; triangle++)
        {
            int v = triangle * 9;
            int u = triangle * 6;
            Vector3f edge1 = new Vector3f(vertices[v + 3] - vertices[v], vertices[v + 4] - vertices[v + 1], vertices[v + 5] - vertices[v + 2]);
            Vector3f edge2 = new Vector3f(vertices[v + 6] - vertices[v], vertices[v + 7] - vertices[v + 1], vertices[v + 8] - vertices[v + 2]);
            float du1 = uv[u + 2] - uv[u];
            float dv1 = uv[u + 3] - uv[u + 1];
            float du2 = uv[u + 4] - uv[u];
            float dv2 = uv[u + 5] - uv[u + 1];
            float determinant = du1 * dv2 - du2 * dv1;
            float inverse = Math.abs(determinant) > 1E-8F ? 1F / determinant : 0F;
            Vector3f tangent = new Vector3f(edge1).mul(dv2).sub(new Vector3f(edge2).mul(dv1)).mul(inverse);
            Vector3f bitangent = new Vector3f(edge2).mul(du1).sub(new Vector3f(edge1).mul(du2)).mul(inverse);

            for (int vertex = 0; vertex < 3; vertex++)
            {
                int n = v + vertex * 3;
                int t = triangle * 12 + vertex * 4;
                Vector3f normal = new Vector3f(normals[n], normals[n + 1], normals[n + 2]);

                if (normal.lengthSquared() < 1E-8F) normal.set(0F, 1F, 0F);
                normal.normalize();

                Vector3f direction = new Vector3f(tangent).sub(new Vector3f(normal).mul(normal.dot(tangent)));

                if (direction.lengthSquared() < 1E-8F)
                {
                    direction.set(Math.abs(normal.y) < 0.9F ? new Vector3f(0F, 1F, 0F) : new Vector3f(1F, 0F, 0F)).cross(normal);
                }

                direction.normalize();
                tangents[t] = direction.x;
                tangents[t + 1] = direction.y;
                tangents[t + 2] = direction.z;
                tangents[t + 3] = new Vector3f(normal).cross(direction).dot(bitangent) < 0F ? -1F : 1F;
            }
        }

        return tangents;
    }

    public static void close()
    {
        if (defaultNormal != null)
        {
            defaultNormal.deleteGlTexture();
            defaultSpecular.deleteGlTexture();
            defaultNormal = null;
            defaultSpecular = null;
        }

        TEXTURES.clear();
        UNIFORMS.clear();
    }
}
