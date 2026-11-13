package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSMod;
import net.minecraft.client.Minecraft;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;
import mchorse.bbs_mod.graphics.vertex.VertexFormats;

import java.io.IOException;

public class BBSShaders
{
    private static ShaderProgram positionColor;
    private static ShaderProgram positionTexture;
    private static ShaderProgram positionTextureColor;
    private static ShaderProgram unshaded;
    private static ShaderProgram particles;
    private static ShaderProgram model;
    private static ShaderProgram block;
    private static ShaderProgram multiLink;
    private static ShaderProgram subtitles;
    private static ShaderProgram selection;
    private static ShaderProgram filmColor;
    private static ShaderProgram filmDownsample;
    private static ShaderProgram filmBloom;

    private static ShaderProgram pickerPreview;
    private static ShaderProgram pickerBillboard;
    private static ShaderProgram pickerBillboardNoShading;
    private static ShaderProgram pickerParticles;
    private static ShaderProgram pickerModels;
    private static ShaderProgram legacyPicker;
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

        if (positionColor != null) positionColor.close();
        if (positionTexture != null) positionTexture.close();
        if (positionTextureColor != null) positionTextureColor.close();
        if (unshaded != null) unshaded.close();
        if (particles != null) particles.close();
        if (multiLink != null) multiLink.close();
        if (model != null) model.close();
        if (block != null) block.close();
        if (subtitles != null) subtitles.close();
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
        if (legacyPicker != null) legacyPicker.close();
        if (pickerBlock != null) pickerBlock.close();
        if (textureModelPick != null) textureModelPick.close();
        if (textureModelBrush != null) textureModelBrush.close();
        textureModelPick = null;
        textureModelBrush = null;

        try
        {

            positionColor = new ShaderProgram("position_color", VertexFormats.POSITION_COLOR);
            positionTexture = new ShaderProgram("position_texture", VertexFormats.POSITION_TEXTURE);
            positionTextureColor = new ShaderProgram("position_texture_color", VertexFormats.POSITION_TEXTURE_COLOR);
            unshaded = new ShaderProgram("unshaded", VertexFormats.POSITION_TEXTURE_LIGHT_COLOR);
            particles = new ShaderProgram("particles", VertexFormats.POSITION_TEXTURE_COLOR_LIGHT);
            model = new ShaderProgram("model", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
            block = new ShaderProgram("block", VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL);
            multiLink = new ShaderProgram("multilink", VertexFormats.POSITION_TEXTURE_COLOR);
            subtitles = new ShaderProgram("subtitles", VertexFormats.POSITION_TEXTURE_COLOR);
            selection = new ShaderProgram("selection", VertexFormats.POSITION_TEXTURE_COLOR);
            filmColor = new ShaderProgram("film_color", VertexFormats.POSITION_TEXTURE);
            filmDownsample = new ShaderProgram("film_downsample", VertexFormats.POSITION_TEXTURE);
            filmBloom = new ShaderProgram("film_bloom", VertexFormats.POSITION_TEXTURE);

            pickerPreview = new ShaderProgram("picker_preview", VertexFormats.POSITION_TEXTURE_COLOR);
            pickerBillboard = new ShaderProgram("picker_billboard", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
            pickerBillboardNoShading = new ShaderProgram("picker_billboard_no_shading", VertexFormats.POSITION_TEXTURE_LIGHT_COLOR);
            pickerParticles = new ShaderProgram("picker_particles", VertexFormats.POSITION_COLOR_TEXTURE_LIGHT);
            legacyPicker = new ShaderProgram("legacy_picker", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
            pickerModels = new ShaderProgram("picker_models", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
            pickerBlock = new ShaderProgram("picker_block", VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL);
            textureModelPick = new ShaderProgram("texture_model_pick", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
            textureModelBrush = new ShaderProgram("texture_model_brush", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
        }
        catch (IOException e)
        {
            e.printStackTrace();
        }
    }

    public static ShaderProgram getPositionColorProgram()
    {
        return positionColor;
    }

    public static ShaderProgram getPositionTexProgram()
    {
        return positionTexture;
    }

    public static ShaderProgram getPositionTexColorProgram()
    {
        return positionTextureColor;
    }

    public static ShaderProgram getPositionTexLightmapColorProgram()
    {
        return unshaded;
    }

    public static ShaderProgram getParticleProgram()
    {
        return particles;
    }

    public static ShaderProgram getRenderTypeEntityTranslucentProgram()
    {
        return model;
    }

    public static ShaderProgram getRenderTypeEntityTranslucentCullProgram()
    {
        return model;
    }

    public static ShaderProgram getBlockProgram()
    {
        return block;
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

    public static ShaderProgram getLegacyPickerProgram()
    {
        return legacyPicker;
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

}
