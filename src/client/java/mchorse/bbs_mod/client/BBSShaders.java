package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceFactory;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.util.Optional;

public class BBSShaders
{
    private static ShaderProgram model;
    private static ShaderProgram multiLink;
    private static ShaderProgram subtitles;
    private static ShaderProgram sdfText;
    private static ShaderProgram selection;
    private static ShaderProgram filmColor;
    private static ShaderProgram filmDownsample;
    private static ShaderProgram filmBloom;

    private static ShaderProgram pickerPreview;
    private static ShaderProgram pickerBillboard;
    private static ShaderProgram pickerBillboardNoShading;
    private static ShaderProgram pickerParticles;
    private static ShaderProgram pickerModels;
    private static ShaderProgram pickerBlock;
    private static ShaderProgram textureModelPick;
    private static ShaderProgram textureModelBrush;

    static
    {
        setup();
    }

    public static void setup()
    {
        BBSRendering.closePostProcessing();

        if (model != null) model.close();
        if (subtitles != null) subtitles.close();
        if (sdfText != null) sdfText.close();
        if (selection != null) selection.close();
        if (filmColor != null) filmColor.close();
        filmColor = null;
        if (filmDownsample != null) filmDownsample.close();
        filmDownsample = null;
        if (filmBloom != null) filmBloom.close();
        filmBloom = null;

        if (pickerPreview != null) pickerPreview.close();
        if (pickerBillboard != null) pickerBillboard.close();
        if (pickerBillboardNoShading != null) pickerBillboardNoShading.close();
        if (pickerParticles != null) pickerParticles.close();
        if (pickerModels != null) pickerModels.close();
        if (pickerBlock != null) pickerBlock.close();
        if (textureModelPick != null) textureModelPick.close();
        if (textureModelBrush != null) textureModelBrush.close();
        textureModelPick = null;
        textureModelBrush = null;

        try
        {
            ResourceFactory factory = new ProxyResourceFactory(MinecraftClient.getInstance().getResourceManager());

            model = new ShaderProgram(factory, "model", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
            multiLink = new ShaderProgram(factory, "multilink", VertexFormats.POSITION_TEXTURE_COLOR);
            subtitles = new ShaderProgram(factory, "subtitles", VertexFormats.POSITION_TEXTURE_COLOR);
            sdfText = new ShaderProgram(factory, "sdf_text", VertexFormats.POSITION_TEXTURE_COLOR);
            selection = new ShaderProgram(factory, "selection", VertexFormats.POSITION_TEXTURE_COLOR);
            filmColor = new ShaderProgram(factory, "film_color", VertexFormats.POSITION_TEXTURE);
            filmDownsample = new ShaderProgram(factory, "film_downsample", VertexFormats.POSITION_TEXTURE);
            filmBloom = new ShaderProgram(factory, "film_bloom", VertexFormats.POSITION_TEXTURE);

            pickerPreview = new ShaderProgram(factory, "picker_preview", VertexFormats.POSITION_TEXTURE_COLOR);
            pickerBillboard = new ShaderProgram(factory, "picker_billboard", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
            pickerBillboardNoShading = new ShaderProgram(factory, "picker_billboard_no_shading", VertexFormats.POSITION_TEXTURE_LIGHT_COLOR);
            pickerParticles = new ShaderProgram(factory, "picker_particles", VertexFormats.POSITION_COLOR_TEXTURE_LIGHT);
            pickerModels = new ShaderProgram(factory, "picker_models", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
            pickerBlock = new ShaderProgram(factory, "picker_block", VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL);
            textureModelPick = new ShaderProgram(factory, "texture_model_pick", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
            textureModelBrush = new ShaderProgram(factory, "texture_model_brush", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
        }
        catch (IOException e)
        {
            e.printStackTrace();
        }
    }

    public static ShaderProgram getModel()
    {
        return model;
    }

    public static ShaderProgram getMultilinkProgram()
    {
        return multiLink;
    }

    public static ShaderProgram getSubtitlesProgram()
    {
        return subtitles;
    }

    public static ShaderProgram getSDFTextProgram()
    {
        return sdfText;
    }

    public static ShaderProgram getSelectionProgram()
    {
        return selection;
    }

    public static ShaderProgram getFilmColorProgram()
    {
        return filmColor;
    }

    public static ShaderProgram getFilmDownsampleProgram()
    {
        return filmDownsample;
    }

    public static ShaderProgram getFilmBloomProgram()
    {
        return filmBloom;
    }

    public static ShaderProgram getPickerPreviewProgram()
    {
        return pickerPreview;
    }

    public static ShaderProgram getPickerBillboardProgram()
    {
        return pickerBillboard;
    }

    public static ShaderProgram getPickerBillboardNoShadingProgram()
    {
        return pickerBillboardNoShading;
    }

    public static ShaderProgram getPickerParticlesProgram()
    {
        return pickerParticles;
    }

    public static ShaderProgram getPickerModelsProgram()
    {
        return pickerModels;
    }

    public static ShaderProgram getPickerBlockProgram()
    {
        return pickerBlock;
    }

    public static ShaderProgram getTextureModelPick()
    {
        return textureModelPick;
    }

    public static ShaderProgram getTextureModelBrush()
    {
        return textureModelBrush;
    }

    private static class ProxyResourceFactory implements ResourceFactory
    {
        private ResourceManager manager;

        public ProxyResourceFactory(ResourceManager manager)
        {
            this.manager = manager;
        }

        @Override
        public Optional<Resource> getResource(Identifier id)
        {
            if (id.getPath().contains("/core/"))
            {
                return this.manager.getResource(new Identifier(BBSMod.MOD_ID, id.getPath()));
            }

            return this.manager.getResource(id);
        }
    }
}
