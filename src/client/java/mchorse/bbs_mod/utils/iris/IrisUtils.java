package mchorse.bbs_mod.utils.iris;

import joptsimple.internal.Strings;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureManager;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.DataPath;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.api.v0.IrisApi;
import net.irisshaders.iris.gl.uniform.UniformUpdateFrequency;
import net.irisshaders.iris.pipeline.ShaderRenderingPipeline;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import net.irisshaders.iris.shaderpack.LanguageMap;
import net.irisshaders.iris.shaderpack.ShaderPack;
import net.irisshaders.iris.shaderpack.option.MergedBooleanOption;
import net.irisshaders.iris.shaderpack.option.MergedStringOption;
import net.irisshaders.iris.shaderpack.option.OptionSet;
import net.irisshaders.iris.shaderpack.option.ProfileSet;
import net.irisshaders.iris.shaderpack.option.ShaderPackOptions;
import net.irisshaders.iris.shaderpack.option.menu.OptionMenuBooleanOptionElement;
import net.irisshaders.iris.shaderpack.option.menu.OptionMenuContainer;
import net.irisshaders.iris.shaderpack.option.menu.OptionMenuElement;
import net.irisshaders.iris.shaderpack.option.menu.OptionMenuElementScreen;
import net.irisshaders.iris.shaderpack.option.menu.OptionMenuLinkElement;
import net.irisshaders.iris.shaderpack.option.menu.OptionMenuOptionElement;
import net.irisshaders.iris.shaderpack.option.menu.OptionMenuProfileElement;
import net.irisshaders.iris.shaderpack.option.menu.OptionMenuStringOptionElement;
import net.irisshaders.iris.shaderpack.option.values.MutableOptionValues;
import net.irisshaders.iris.shaderpack.option.values.OptionValues;
import net.irisshaders.iris.shaderpack.properties.ShaderProperties;
import net.irisshaders.iris.shadows.ShadowRenderer;
import net.irisshaders.iris.texture.TextureTracker;
import net.irisshaders.iris.texture.pbr.PBRTextureManager;
import net.irisshaders.iris.texture.pbr.loader.PBRTextureLoaderRegistry;
import net.irisshaders.iris.uniforms.custom.cached.CachedUniform;
import net.irisshaders.iris.uniforms.custom.cached.FloatCachedUniform;
import net.irisshaders.iris.uniforms.custom.cached.IntCachedUniform;
import net.irisshaders.iris.vertices.NormI8;
import net.irisshaders.iris.vertices.NormalHelper;
import net.irisshaders.iris.vertices.views.TriView;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.WeakHashMap;

public class IrisUtils
{
    private static final Map<Texture, IrisFramebufferTexture> framebufferTextures = new WeakHashMap<>();

    private static Set<Texture> textureSet = new HashSet<>();
    private static ShaderProperties properties;

    public static boolean shouldOverrideShaders()
    {
        WorldRenderingPipeline pipeline = Iris.getPipelineManager().getPipelineNullable();

        return pipeline instanceof ShaderRenderingPipeline shaders && shaders.shouldOverrideShaders();
    }

    public static void renderOffscreen(Runnable render)
    {
        WorldRenderingPipeline pipeline = Iris.getPipelineManager().getPipelineNullable();
        boolean override = pipeline instanceof ShaderRenderingPipeline shaders && shaders.shouldOverrideShaders();
        boolean shadow = ShadowRenderer.ACTIVE;

        try
        {
            if (override)
            {
                pipeline.getRenderTargetStateListener().setIsMainBound(false);
            }

            ShadowRenderer.ACTIVE = false;
            render.run();
        }
        finally
        {
            ShadowRenderer.ACTIVE = shadow;

            if (override)
            {
                pipeline.getRenderTargetStateListener().setIsMainBound(true);
            }
        }
    }

    public static void setShaderProperties(ShaderProperties shaderProperties)
    {
        properties = shaderProperties;
    }

    public static List<String> getSliderProperties()
    {
        return properties == null ? Collections.emptyList() : properties.getSliderOptions();
    }

    public static Map<String, String> getShadersLanguageMap(String language)
    {
        if (Iris.getCurrentPack().isPresent())
        {
            Map<String, String> map = new HashMap<>();
            ShaderPack shaderPack = Iris.getCurrentPack().get();
            LanguageMap languageMap = shaderPack.getLanguageMap();

            Map<String, String> target = languageMap.getTranslations(language);
            Map<String, String> fallback = languageMap.getTranslations("en_us");
            final String prefix = "option.";

            Map<String, DataPath> pathMap = new HashMap<>();

            collectPaths(pathMap, shaderPack.getMenuContainer(), shaderPack.getMenuContainer().mainScreen, Collections.emptyList());
            fillInPaths(map, fallback, pathMap, prefix);
            fillInPaths(map, target, pathMap, prefix);

            return map;
        }

        return Collections.emptyMap();
    }

    private static void fillInPaths(Map<String, String> map, Map<String, String> language, Map<String, DataPath> pathMap, String prefix)
    {
        if (language == null)
        {
            return;
        }

        for (Map.Entry<String, String> entry : language.entrySet())
        {
            if (entry.getKey().startsWith(prefix))
            {
                String optionId = entry.getKey().substring(prefix.length());
                DataPath path = pathMap.get(optionId);
                String value = entry.getValue();

                if (path != null)
                {
                    List<String> translations = new ArrayList<>();

                    for (int i = 0, c = path.strings.size(); i < c; i++)
                    {
                        String string = path.strings.get(i);

                        if (i == c - 1) translations.add(value);
                        else translations.add(language.getOrDefault("screen." + string, string));
                    }

                    value = Strings.join(translations, " > ");
                }

                map.put(entry.getKey(), value);
            }
        }
    }

    private static void collectPaths(Map<String, DataPath> pathMap, OptionMenuContainer container, OptionMenuElementScreen mainScreen, List<String> prefix)
    {
        for (OptionMenuElement element : mainScreen.elements)
        {
            if (element instanceof OptionMenuOptionElement option)
            {
                ArrayList<String> strings = new ArrayList<>(prefix);

                strings.add(option.optionId);
                pathMap.put(option.optionId, new DataPath(strings));
            }
            else if (element instanceof OptionMenuLinkElement link)
            {
                OptionMenuElementScreen screen = container.subScreens.get(link.targetScreenId);

                if (screen != null)
                {
                    ArrayList<String> strings = new ArrayList<>(prefix);

                    strings.add(link.targetScreenId);
                    collectPaths(pathMap, container, screen, strings);
                }
            }
        }
    }

    public static Map<String, String> getShadersRawLanguageMap(String language)
    {
        if (Iris.getCurrentPack().isPresent())
        {
            LanguageMap languageMap = Iris.getCurrentPack().get().getLanguageMap();
            Map<String, String> map = new HashMap<>();
            Map<String, String> fallback = languageMap.getTranslations("en_us");
            Map<String, String> target = languageMap.getTranslations(language);

            if (fallback != null)
            {
                map.putAll(fallback);
            }

            if (target != null)
            {
                map.putAll(target);
            }

            return map;
        }

        return Collections.emptyMap();
    }

    public static ShaderMenu buildShaderMenu()
    {
        Optional<ShaderPack> packOptional = Iris.getCurrentPack();

        if (packOptional.isEmpty())
        {
            return null;
        }

        OptionMenuContainer container = packOptional.get().getMenuContainer();
        Set<String> curvable = ShaderCurves.variableMap.keySet();

        ShaderMenu.Screen mainScreen = buildShaderScreen(ShaderMenu.MAIN_SCREEN, container.mainScreen, curvable);
        Map<String, ShaderMenu.Screen> subScreens = new LinkedHashMap<>();

        for (Map.Entry<String, OptionMenuElementScreen> entry : container.subScreens.entrySet())
        {
            subScreens.put(entry.getKey(), buildShaderScreen(entry.getKey(), entry.getValue(), curvable));
        }

        return new ShaderMenu(mainScreen, subScreens);
    }

    private static ShaderMenu.Screen buildShaderScreen(String id, OptionMenuElementScreen screen, Set<String> curvable)
    {
        List<ShaderMenu.Cell> cells = new ArrayList<>();

        for (OptionMenuElement element : screen.elements)
        {
            cells.add(buildShaderCell(element, curvable));
        }

        return new ShaderMenu.Screen(id, screen.getColumnCount(), cells);
    }

    private static ShaderMenu.Cell buildShaderCell(OptionMenuElement element, Set<String> curvable)
    {
        if (element instanceof OptionMenuLinkElement link)
        {
            return ShaderMenu.Cell.link(link.targetScreenId);
        }
        else if (element instanceof OptionMenuProfileElement profile)
        {
            ProfileSet.ProfileResult result = profile.profiles.scan(profile.options, profile.getPendingOptionValues());
            String name = result.current.map((p) -> p.name).orElse(null);

            return ShaderMenu.Cell.profile(name);
        }
        else if (element instanceof OptionMenuOptionElement option)
        {
            String optionId = option.optionId;
            boolean curve = curvable.contains(optionId);
            OptionValues values = option.getAppliedOptionValues();

            if (element instanceof OptionMenuBooleanOptionElement)
            {
                return ShaderMenu.Cell.option(optionId, option.slider, true, curve, Boolean.toString(values.getBooleanValueOrDefault(optionId)));
            }
            else if (element instanceof OptionMenuStringOptionElement)
            {
                return ShaderMenu.Cell.option(optionId, option.slider, false, curve, values.getStringValueOrDefault(optionId));
            }
            return ShaderMenu.Cell.option(optionId, option.slider, false, curve, null);
        }

        return ShaderMenu.Cell.empty();
    }

    /* Shader pack options */

    /** The loaded pack's applied option values, switches as "true"/"false"; empty without a pack */
    public static Map<String, String> getAppliedOptions()
    {
        Optional<ShaderPack> pack = Iris.getCurrentPack();
        Map<String, String> values = new HashMap<>();

        if (pack.isEmpty())
        {
            return values;
        }

        OptionSet options = pack.get().getShaderPackOptions().getOptionSet();
        OptionValues applied = pack.get().getShaderPackOptions().getOptionValues();

        for (String optionId : options.getBooleanOptions().keySet())
        {
            values.put(optionId, Boolean.toString(applied.getBooleanValueOrDefault(optionId)));
        }

        for (String optionId : options.getStringOptions().keySet())
        {
            values.put(optionId, applied.getStringValueOrDefault(optionId));
        }

        return values;
    }

    /** The values an option of the loaded pack allows, empty when there's no such option */
    public static List<String> getAllowedValues(String optionId)
    {
        Optional<ShaderPack> pack = Iris.getCurrentPack();

        if (pack.isEmpty())
        {
            return Collections.emptyList();
        }

        OptionSet options = pack.get().getShaderPackOptions().getOptionSet();

        if (options.getBooleanOptions().containsKey(optionId))
        {
            return List.of("false", "true");
        }

        MergedStringOption option = options.getStringOptions().get(optionId);

        return option == null ? Collections.emptyList() : new ArrayList<>(option.getOption().getAllowedValues());
    }

    /** The loaded pack's profiles: each one's name and the option values it sets */
    public static Map<String, Map<String, String>> getProfiles()
    {
        Optional<ShaderPack> pack = Iris.getCurrentPack();
        Map<String, Map<String, String>> profiles = new LinkedHashMap<>();

        if (pack.isPresent())
        {
            pack.get().getMenuContainer().getProfiles().forEach((name, profile) -> profiles.put(name, new LinkedHashMap<>(profile.optionValues)));
        }

        return profiles;
    }

    /**
     * Set options the pack turned into uniforms (see {@link ShaderCurves}) without a reload: the
     * uniforms take the values at once, the loaded pack takes them as applied, and its settings
     * file has them for the next load.
     */
    public static void setOptionsLive(Map<String, String> values) throws IOException
    {
        Optional<ShaderPack> pack = Iris.getCurrentPack();

        if (pack.isEmpty())
        {
            return;
        }

        ShaderPackOptions options = pack.get().getShaderPackOptions();

        values.forEach(ShaderCurves::setDefault);

        if (options.getOptionValues() instanceof MutableOptionValues applied)
        {
            applied.addAll(values);
        }

        saveOptions(options.getOptionSet(), values);
    }

    /** Set the options and reload the pack to apply them */
    public static void applyOptions(Map<String, String> values) throws IOException
    {
        Iris.getShaderPackOptionQueue().putAll(values);
        Iris.reload();
    }

    /**
     * Write options' values into the pack's settings file the way Iris does after a load (a
     * value equal to the default is left out). Iris writes it only when it loads a pack, so a
     * value set without a reload would otherwise be gone with the game.
     */
    private static void saveOptions(OptionSet options, Map<String, String> values) throws IOException
    {
        Path path = Iris.getShaderpacksDirectory().resolve(Iris.getCurrentPackName() + ".txt");
        Properties properties = new Properties();

        if (Files.exists(path))
        {
            try (InputStream in = Files.newInputStream(path))
            {
                properties.load(in);
            }
        }

        for (Map.Entry<String, String> entry : values.entrySet())
        {
            if (entry.getValue().equals(getDefaultOption(options, entry.getKey())))
            {
                properties.remove(entry.getKey());
            }
            else
            {
                properties.setProperty(entry.getKey(), entry.getValue());
            }
        }

        if (properties.isEmpty())
        {
            Files.deleteIfExists(path);

            return;
        }

        try (OutputStream out = Files.newOutputStream(path))
        {
            properties.store(out, null);
        }
    }

    private static String getDefaultOption(OptionSet options, String optionId)
    {
        MergedBooleanOption booleanOption = options.getBooleanOptions().get(optionId);

        if (booleanOption != null)
        {
            return Boolean.toString(booleanOption.getOption().getDefaultValue());
        }

        MergedStringOption stringOption = options.getStringOptions().get(optionId);

        return stringOption == null ? null : stringOption.getOption().getDefaultValue();
    }

    public static void setup()
    {
        IrisTextureWrapperLoader loader = new IrisTextureWrapperLoader();

        PBRTextureLoaderRegistry.INSTANCE.register(IrisTextureWrapper.class, loader);
        PBRTextureLoaderRegistry.INSTANCE.register(IrisFramebufferTexture.class, loader);
    }

    public static int getSpecularTexture(int albedo)
    {
        return PBRTextureManager.INSTANCE.getOrLoadHolder(albedo).specularTexture().getGlId();
    }

    /**
     * Sets the specular texture that the shader pack gets with the given framebuffer colour
     * texture, or Iris' default specular when it is 0.
     */
    public static void setFramebufferSpecular(Texture albedo, int specular)
    {
        IrisFramebufferTexture texture = framebufferTextures.get(albedo);

        if (texture == null)
        {
            if (specular == 0)
            {
                return;
            }

            texture = new IrisFramebufferTexture(albedo.id);

            framebufferTextures.put(albedo, texture);
            TextureTracker.INSTANCE.trackTexture(albedo.id, texture);

            /* Iris caches a holder per texture id, the default one too when the id was bound
             * before it was tracked. Dropping it makes the next bind load ours. */
            PBRTextureManager.INSTANCE.onDeleteTexture(albedo.id);
        }

        texture.specular = specular;
    }

    public static void trackTexture(Texture texture)
    {
        TextureManager textures = BBSModClient.getTextures();
        Texture error = textures.getError();

        if (texture != error && !textureSet.contains(texture))
        {
            Link key = CollectionUtils.getKey(textures.textures, texture);

            if (key == null && texture.getParent() != null)
            {
                key = CollectionUtils.getKey(textures.animatedTextures, texture.getParent());
            }

            if (key != null)
            {
                int index = -1;

                if (texture.getParent() != null)
                {
                    index = texture.getParent().textures.indexOf(texture);
                }

                TextureTracker.INSTANCE.trackTexture(texture.id, new IrisTextureWrapper(key, index));
            }

            textureSet.add(texture);
        }
    }

    public static boolean isShaderPackEnabled()
    {
        return IrisApi.getInstance().isShaderPackInUse();
    }

    public static void toggleShaderPack()
    {
        IrisApi.getInstance().getConfig().setShadersEnabledAndApply(!Iris.getIrisConfig().areShadersEnabled());
    }

    public static List<String> getShaderPacks() throws IOException
    {
        return Iris.getShaderpacksDirectoryManager().enumerate();
    }

    public static String getShaderPackName()
    {
        return Iris.getIrisConfig().getShaderPackName().orElse("");
    }

    public static void selectShaderPack(String name)
    {
        if (!name.equals(getShaderPackName()))
        {
            Iris.clearShaderPackOptionQueue();
        }

        Iris.getIrisConfig().setShaderPackName(name);
        IrisApi.getInstance().getConfig().setShadersEnabledAndApply(true);
    }

    public static boolean isShadowPass()
    {
        return IrisApi.getInstance().isRenderingShadowPass();
    }

    public static float[] calculateTangents(float[] v, float[] n, float[] u)
    {
        int min = Math.min(v.length / 9, Math.min(u.length / 6, n.length / 9));
        int max = Math.max(v.length / 9, Math.max(u.length / 6, n.length / 9));

        if (min != max)
        {
            return v;
        }

        return calculateTangents(new float[v.length / 3 * 4], v, n, u);
    }

    public static float[] calculateTangents(float[] t, float[] v, float[] n, float[] u)
    {
        int min = Math.min(v.length / 9, Math.min(u.length / 6, n.length / 9));
        int max = Math.max(v.length / 9, Math.max(u.length / 6, n.length / 9));

        if (min != max)
        {
            return t;
        }

        SuperTriangle triangle = new SuperTriangle();

        for (int i = 0, c = v.length / 9; i < c; i++)
        {
            int ot = i * 12;
            int oi = i * 9;
            int ou = i * 6;
            float x0 = v[oi + 0], y0 = v[oi + 1], z0 = v[oi + 2], u0 = u[ou + 0], v0 = u[ou + 1],
                  x1 = v[oi + 3], y1 = v[oi + 4], z1 = v[oi + 5], u1 = u[ou + 2], v1 = u[ou + 3],
                  x2 = v[oi + 6], y2 = v[oi + 7], z2 = v[oi + 7], u2 = u[ou + 4], v2 = u[ou + 5];

            int t1 = NormalHelper.computeTangent(n[oi + 0], n[oi + 1], n[oi + 2], triangle.set(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2));
            int t2 = NormalHelper.computeTangent(n[oi + 3], n[oi + 4], n[oi + 5], triangle.set(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2));
            int t3 = NormalHelper.computeTangent(n[oi + 6], n[oi + 7], n[oi + 8], triangle.set(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2));

            t[ot + 0] = NormI8.unpackX(t1);
            t[ot + 1] = NormI8.unpackY(t1);
            t[ot + 2] = NormI8.unpackZ(t1);
            t[ot + 3] = NormI8.unpackW(t1);

            t[ot + 4] = NormI8.unpackX(t2);
            t[ot + 5] = NormI8.unpackY(t2);
            t[ot + 6] = NormI8.unpackZ(t2);
            t[ot + 7] = NormI8.unpackW(t2);

            t[ot + 8] = NormI8.unpackX(t3);
            t[ot + 9] = NormI8.unpackY(t3);
            t[ot + 10] = NormI8.unpackZ(t3);
            t[ot + 11] = NormI8.unpackW(t3);
        }

        return t;
    }

    public static void addUniforms(List<CachedUniform> list, Map<String, ShaderCurves.ShaderVariable> variableMap)
    {
        list.add(new FloatCachedUniform(ShaderSunRotation.UNIFORM, UniformUpdateFrequency.PER_FRAME, BBSRendering::getSunHorizontalRotation));

        for (ShaderCurves.ShaderVariable value : variableMap.values())
        {
            if (value.integer)
            {
                list.add(new IntCachedUniform(value.uniformName, UniformUpdateFrequency.PER_FRAME, () -> (int) value.getValue()));
            }
            else
            {
                list.add(new FloatCachedUniform(value.uniformName, UniformUpdateFrequency.PER_FRAME, value::getValue));
            }
        }
    }

    public static class SuperTriangle implements TriView
    {
        private float x0;
        private float y0;
        private float z0;
        private float u0;
        private float v0;

        private float x1;
        private float y1;
        private float z1;
        private float u1;
        private float v1;

        private float x2;
        private float y2;
        private float z2;
        private float u2;
        private float v2;

        public SuperTriangle set(float x0, float y0, float z0, float u0, float v0, float x1, float y1, float z1, float u1, float v1, float x2, float y2, float z2, float u2, float v2)
        {
            this.x0 = x0;
            this.y0 = y0;
            this.z0 = z0;
            this.u0 = u0;
            this.v0 = v0;

            this.x1 = x1;
            this.y1 = y1;
            this.z1 = z1;
            this.u1 = u1;
            this.v1 = v1;

            this.x2 = x2;
            this.y2 = y2;
            this.z2 = z2;
            this.u2 = u2;
            this.v2 = v2;

            return this;
        }

        @Override
        public float x(int i)
        {
            return i == 0 ? this.x0 : (i == 1 ? this.x1 : this.x2);
        }

        @Override
        public float y(int i)
        {
            return i == 0 ? this.y0 : (i == 1 ? this.y1 : this.y2);
        }

        @Override
        public float z(int i)
        {
            return i == 0 ? this.z0 : (i == 1 ? this.z1 : this.z2);
        }

        @Override
        public float u(int i)
        {
            return i == 0 ? this.u0 : (i == 1 ? this.u1 : this.u2);
        }

        @Override
        public float v(int i)
        {
            return i == 0 ? this.v0 : (i == 1 ? this.v1 : this.v2);
        }
    }
}
