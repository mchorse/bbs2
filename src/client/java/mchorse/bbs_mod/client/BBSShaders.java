package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceProvider;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.io.IOException;
import java.util.Optional;

public class BBSShaders
{
    private static ShaderInstance model;
    private static ShaderInstance multiLink;
    private static ShaderInstance subtitles;
    private static ShaderInstance selection;
    private static ShaderInstance filmColor;

    private static ShaderInstance pickerPreview;
    private static ShaderInstance pickerBillboard;
    private static ShaderInstance pickerBillboardNoShading;
    private static ShaderInstance pickerParticles;
    private static ShaderInstance pickerModels;
    private static ShaderInstance pickerBlock;
    private static ShaderInstance textureModelPick;
    private static ShaderInstance textureModelBrush;

    static
    {
        setup();
    }

    public static void setup()
    {
        BBSRendering.closePostProcessing();

        if (model != null) model.close();
        if (subtitles != null) subtitles.close();
        if (selection != null) selection.close();
        if (filmColor != null) filmColor.close();
        filmColor = null;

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
            ResourceProvider factory = new ProxyResourceFactory(Minecraft.getInstance().getResourceManager());

            model = new ShaderInstance(factory, "model", DefaultVertexFormat.NEW_ENTITY);
            multiLink = new ShaderInstance(factory, "multilink", DefaultVertexFormat.POSITION_TEX_COLOR);
            subtitles = new ShaderInstance(factory, "subtitles", DefaultVertexFormat.POSITION_TEX_COLOR);
            selection = new ShaderInstance(factory, "selection", DefaultVertexFormat.POSITION_TEX_COLOR);
            filmColor = new ShaderInstance(factory, "film_color", DefaultVertexFormat.POSITION_TEX);

            pickerPreview = new ShaderInstance(factory, "picker_preview", DefaultVertexFormat.POSITION_TEX_COLOR);
            pickerBillboard = new ShaderInstance(factory, "picker_billboard", DefaultVertexFormat.NEW_ENTITY);
            pickerBillboardNoShading = new ShaderInstance(factory, "picker_billboard_no_shading", DefaultVertexFormat.POSITION_TEX_LIGHTMAP_COLOR);
            pickerParticles = new ShaderInstance(factory, "picker_particles", DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP);
            pickerModels = new ShaderInstance(factory, "picker_models", DefaultVertexFormat.NEW_ENTITY);
            pickerBlock = new ShaderInstance(factory, "picker_block", DefaultVertexFormat.BLOCK);
            textureModelPick = new ShaderInstance(factory, "texture_model_pick", DefaultVertexFormat.NEW_ENTITY);
            textureModelBrush = new ShaderInstance(factory, "texture_model_brush", DefaultVertexFormat.NEW_ENTITY);
        }
        catch (IOException e)
        {
            e.printStackTrace();
        }
    }

    public static ShaderInstance getModel()
    {
        return model;
    }

    public static ShaderInstance getMultilinkProgram()
    {
        return multiLink;
    }

    public static ShaderInstance getSubtitlesProgram()
    {
        return subtitles;
    }

    public static ShaderInstance getSelectionProgram()
    {
        return selection;
    }

    public static ShaderInstance getFilmColorProgram()
    {
        return filmColor;
    }

    public static ShaderInstance getPickerPreviewProgram()
    {
        return pickerPreview;
    }

    public static ShaderInstance getPickerBillboardProgram()
    {
        return pickerBillboard;
    }

    public static ShaderInstance getPickerBillboardNoShadingProgram()
    {
        return pickerBillboardNoShading;
    }

    public static ShaderInstance getPickerParticlesProgram()
    {
        return pickerParticles;
    }

    public static ShaderInstance getPickerModelsProgram()
    {
        return pickerModels;
    }

    public static ShaderInstance getPickerBlockProgram()
    {
        return pickerBlock;
    }

    public static ShaderInstance getTextureModelPick()
    {
        return textureModelPick;
    }

    public static ShaderInstance getTextureModelBrush()
    {
        return textureModelBrush;
    }

    private static class ProxyResourceFactory implements ResourceProvider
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
                return this.manager.getResource(Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, id.getPath()));
            }

            return this.manager.getResource(id);
        }
    }
}
