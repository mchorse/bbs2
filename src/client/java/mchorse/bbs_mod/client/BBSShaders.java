package mchorse.bbs_mod.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import mchorse.bbs_mod.film.filters.ColorFilterType;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import mchorse.bbs_mod.graphics.shader.BBSNativePicker;
import mchorse.bbs_mod.graphics.shader.BBSUniform;
import net.minecraft.client.renderer.RenderPipelines;

import java.util.List;
import java.util.ArrayList;
import java.util.Optional;

public class BBSShaders
{
    private static final BBSShader COLOR = new BBSShader("color", DefaultVertexFormat.POSITION_COLOR, List.of(), BBSUniform.matrix("ModelViewMat", 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F), BBSUniform.matrix("ProjMat", 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F), BBSUniform.floats("ColorModulator", 1F, 1F, 1F, 1F));
    private static final BBSShader TEXTURE = new BBSShader("texture", DefaultVertexFormat.POSITION_TEX_COLOR, List.of("Sampler0"), BBSUniform.matrix("ModelViewMat", 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F), BBSUniform.matrix("ProjMat", 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F), BBSUniform.floats("ColorModulator", 1F, 1F, 1F, 1F));
    private static final BBSShader UNPREMULTIPLY = new BBSShader("texture_unpremultiply", "texture", DefaultVertexFormat.POSITION_TEX_COLOR, List.of("Sampler0"), List.of("BBS_UNPREMULTIPLY"), BBSUniform.matrix("ModelViewMat", 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F), BBSUniform.matrix("ProjMat", 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F), BBSUniform.floats("ColorModulator", 1F, 1F, 1F, 1F));
    private static final BBSShader UNLIT = new BBSShader("unlit", DefaultVertexFormat.POSITION_TEX_LIGHTMAP_COLOR, List.of("Sampler0"), BBSUniform.matrix("ModelViewMat", 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F), BBSUniform.matrix("ProjMat", 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F), BBSUniform.floats("ColorModulator", 1F, 1F, 1F, 1F));
    private static final BBSShader PARTICLES = new BBSShader("particles", DefaultVertexFormat.PARTICLE, List.of("Sampler0", "Sampler2"), BBSUniform.matrix("ModelViewMat", 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F), BBSUniform.matrix("ProjMat", 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F), BBSUniform.matrix("IViewRotMat", 1F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 1F), BBSUniform.floats("ColorModulator", 1F, 1F, 1F, 1F), BBSUniform.floats("FogEnvironmentalStart", Float.MAX_VALUE), BBSUniform.floats("FogEnvironmentalEnd", Float.MAX_VALUE), BBSUniform.floats("FogRenderDistanceStart", Float.MAX_VALUE), BBSUniform.floats("FogRenderDistanceEnd", Float.MAX_VALUE), BBSUniform.floats("FogColor", 0F, 0F, 0F, 0F));
    private static final BBSShader STRUCTURE = new BBSShader("structure", DefaultVertexFormat.BLOCK, List.of("Sampler0", "Sampler2"), BBSUniform.matrix("ModelViewMat", 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F), BBSUniform.matrix("ProjMat", 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F), BBSUniform.matrix("IViewRotMat", 1F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 1F), BBSUniform.floats("ColorModulator", 1F, 1F, 1F, 1F), BBSUniform.floats("FogEnvironmentalStart", Float.MAX_VALUE), BBSUniform.floats("FogEnvironmentalEnd", Float.MAX_VALUE), BBSUniform.floats("FogRenderDistanceStart", Float.MAX_VALUE), BBSUniform.floats("FogRenderDistanceEnd", Float.MAX_VALUE), BBSUniform.floats("FogColor", 0F, 0F, 0F, 0F), BBSUniform.integer("Light", 15728880), BBSUniform.floats("AlphaCutoff", 0.1F));
    private static final BBSShader MODEL = new BBSShader("model", DefaultVertexFormat.ENTITY, List.of("Sampler0", "Sampler1", "Sampler2"), BBSUniform.matrix("ModelViewMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("ProjMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("IViewRotMat", 1.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.floats("ColorModulator", 1.0F, 1.0F, 1.0F, 1.0F), BBSUniform.floats("Light0_Direction", 0.0F, 0.0F, 0.0F), BBSUniform.floats("Light1_Direction", 0.0F, 0.0F, 0.0F), BBSUniform.floats("FogEnvironmentalStart", Float.MAX_VALUE), BBSUniform.floats("FogEnvironmentalEnd", Float.MAX_VALUE), BBSUniform.floats("FogRenderDistanceStart", Float.MAX_VALUE), BBSUniform.floats("FogRenderDistanceEnd", Float.MAX_VALUE), BBSUniform.floats("FogColor", 0.0F, 0.0F, 0.0F, 0.0F), BBSUniform.matrix("NormalMat", 1.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 1.0F));
    private static final BBSShader FRAMEBUFFER = new BBSShader("framebuffer", "model", DefaultVertexFormat.ENTITY, List.of("Sampler0", "Sampler1", "Sampler2"), List.of("BBS_PREMULTIPLIED"), BBSUniform.matrix("ModelViewMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("ProjMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("IViewRotMat", 1.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.floats("ColorModulator", 1.0F, 1.0F, 1.0F, 1.0F), BBSUniform.floats("Light0_Direction", 0.0F, 0.0F, 0.0F), BBSUniform.floats("Light1_Direction", 0.0F, 0.0F, 0.0F), BBSUniform.floats("FogEnvironmentalStart", Float.MAX_VALUE), BBSUniform.floats("FogEnvironmentalEnd", Float.MAX_VALUE), BBSUniform.floats("FogRenderDistanceStart", Float.MAX_VALUE), BBSUniform.floats("FogRenderDistanceEnd", Float.MAX_VALUE), BBSUniform.floats("FogColor", 0.0F, 0.0F, 0.0F, 0.0F), BBSUniform.matrix("NormalMat", 1.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 1.0F));
    private static final BBSShader MULTILINK = new BBSShader("multilink", DefaultVertexFormat.POSITION_TEX_COLOR, List.of("Sampler0", "Sampler3"), BBSUniform.matrix("ModelViewMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("ProjMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.floats("ColorModulator", 1.0F, 1.0F, 1.0F, 1.0F), BBSUniform.floats("Size", 0.0F, 0.0F), BBSUniform.floats("Filters", 0.0F, 0.0F, 0.0F, 0.0F));
    private static final BBSShader SUBTITLES = new BBSShader("subtitles", DefaultVertexFormat.POSITION_TEX_COLOR, List.of("Sampler0"), BBSUniform.matrix("ModelViewMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("ProjMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.floats("Blur", 0.0F, 0.0F), BBSUniform.floats("TextureSize", 0.0F, 0.0F));
    private static final BBSShader SDF_TEXT = new BBSShader("sdf_text", DefaultVertexFormat.POSITION_TEX_COLOR, List.of("Sampler0"), BBSUniform.matrix("ModelViewMat", 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F), BBSUniform.matrix("ProjMat", 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F, 0F, 0F, 0F, 0F, 1F), BBSUniform.floats("ColorModulator", 1F, 1F, 1F, 1F));
    private static final BBSShader SELECTION = new BBSShader("selection", DefaultVertexFormat.POSITION_TEX_COLOR, List.of("Sampler0"), BBSUniform.matrix("ModelViewMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("ProjMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.floats("Phase", 0.0F), BBSUniform.floats("Scale", 1.0F));
    private static final BBSShader FILM_COLOR = new BBSShader("film_color", DefaultVertexFormat.POSITION_TEX, List.of("Sampler0"), BBSUniform.integer("FilterType", 0), BBSUniform.floatArray("Parameters", ColorFilterType.SLOTS), BBSUniform.floats("Strength", 1.0F), BBSUniform.floats("TanHalfFov", 0.7002075F));
    private static final BBSShader FILM_DOWNSAMPLE = new BBSShader("film_downsample", DefaultVertexFormat.POSITION_TEX, List.of("Sampler0"), BBSUniform.integer("Scale", 1));
    private static final BBSShader FILM_BLOOM = new BBSShader("film_bloom", DefaultVertexFormat.POSITION_TEX, List.of("Sampler0", "Sampler1"), BBSUniform.integer("Mode", 0), BBSUniform.floats("Parameters", 0.0F, 0.0F, 0.0F), BBSUniform.floats("Strength", 1.0F));
    private static final BBSShader PICKER_PREVIEW = new BBSShader("picker_preview", DefaultVertexFormat.POSITION_TEX_COLOR, List.of("Sampler0"), BBSUniform.matrix("ModelViewMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("ProjMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.floats("ColorModulator", 1.0F, 1.0F, 1.0F, 1.0F), BBSUniform.integer("Target", 0), BBSUniform.floats("HighlightColor", 0.0F, 0.5F, 1.0F, 0.5F));
    private static final BBSShader PICKER_BILLBOARD = new BBSShader("picker_billboard", DefaultVertexFormat.ENTITY, List.of("Sampler0", "Sampler2"), BBSUniform.matrix("ModelViewMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("ProjMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("IViewRotMat", 1.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.integer("Target", 0));
    private static final BBSShader PICKER_BILLBOARD_NO_SHADING = new BBSShader("picker_billboard_no_shading", DefaultVertexFormat.POSITION_TEX_LIGHTMAP_COLOR, List.of("Sampler0", "Sampler2"), BBSUniform.matrix("ModelViewMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("ProjMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("IViewRotMat", 1.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.integer("Target", 0));
    private static final BBSShader PICKER_PARTICLES = new BBSShader("picker_particles", DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, List.of("Sampler0"), BBSUniform.matrix("ModelViewMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("ProjMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.floats("ColorModulator", 1.0F, 1.0F, 1.0F, 1.0F), BBSUniform.integer("Target", 0));
    private static final BBSShader PICKER_MODELS = new BBSShader("picker_models", DefaultVertexFormat.ENTITY, List.of("Sampler0", "Sampler2"), BBSUniform.matrix("ModelViewMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("ProjMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("IViewRotMat", 1.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.integer("Target", 0));
    private static final BBSShader PICKER_BLOCK = new BBSShader("picker_block", DefaultVertexFormat.BLOCK, List.of("Sampler0", "Sampler2"), BBSUniform.matrix("ModelViewMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("ProjMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("IViewRotMat", 1.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.integer("Target", 0));
    private static final BBSShader TEXTURE_MODEL_PICK = new BBSShader("texture_model_pick", DefaultVertexFormat.ENTITY, List.of("Sampler0"), BBSUniform.matrix("ModelViewMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("CameraProjection", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.integer("AlphaLock", 0), BBSUniform.floats("Material", 0.0F), BBSUniform.floats("DrawId", 1.0F));
    private static final BBSShader TEXTURE_MODEL_BRUSH = new BBSShader("texture_model_brush", DefaultVertexFormat.ENTITY, List.of("BrushMask", "SurfaceDepth"), BBSUniform.matrix("ModelViewMat", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.matrix("CameraProjection", 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F), BBSUniform.floats("TextureSize", 1.0F, 1.0F), BBSUniform.floats("BrushOrigin", 0.0F, 0.0F), BBSUniform.floats("BrushColor", 1.0F, 1.0F, 1.0F, 1.0F));

    public static void initialize()
    {
        BBSShader.DrawState state = new BBSShader.DrawState(PrimitiveTopology.TRIANGLES, false, Optional.empty(), Optional.empty(), GpuFormat.RGBA8_UNORM, 15);

        for (BBSShader shader : all())
        {
            RenderPipelines.register(shader.pipeline(state));
        }
    }

    public static List<BBSShader> all()
    {
        List<BBSShader> shaders = new ArrayList<>(List.of(COLOR, TEXTURE, UNPREMULTIPLY, UNLIT, PARTICLES, STRUCTURE, MODEL, FRAMEBUFFER, MULTILINK, SUBTITLES, SDF_TEXT, SELECTION, FILM_COLOR, FILM_DOWNSAMPLE, FILM_BLOOM, PICKER_PREVIEW, PICKER_BILLBOARD, PICKER_BILLBOARD_NO_SHADING, PICKER_PARTICLES, PICKER_MODELS, PICKER_BLOCK, TEXTURE_MODEL_PICK, TEXTURE_MODEL_BRUSH));

        shaders.addAll(BBSNativePicker.all());

        return List.copyOf(shaders);
    }

    public static BBSShader getColor()
    {
        return COLOR;
    }

    public static BBSShader getTexture()
    {
        return TEXTURE;
    }

    public static BBSShader getUnpremultiply()
    {
        return UNPREMULTIPLY;
    }

    public static BBSShader getUnlit()
    {
        return UNLIT;
    }

    public static BBSShader getParticles()
    {
        return PARTICLES;
    }

    public static BBSShader getStructure()
    {
        return STRUCTURE;
    }

    public static BBSShader getFramebuffer()
    {
        return FRAMEBUFFER;
    }

    public static BBSShader getModel()
    {
        return MODEL;
    }

    public static BBSShader getMultilinkProgram()
    {
        return MULTILINK;
    }

    public static BBSShader getSubtitlesProgram()
    {
        return SUBTITLES;
    }

    public static BBSShader getSDFTextProgram()
    {
        return SDF_TEXT;
    }

    public static BBSShader getSelectionProgram()
    {
        return SELECTION;
    }

    public static BBSShader getFilmColorProgram()
    {
        return FILM_COLOR;
    }

    public static BBSShader getFilmDownsampleProgram()
    {
        return FILM_DOWNSAMPLE;
    }

    public static BBSShader getFilmBloomProgram()
    {
        return FILM_BLOOM;
    }

    public static BBSShader getPickerPreviewProgram()
    {
        return PICKER_PREVIEW;
    }

    public static BBSShader getPickerBillboardProgram()
    {
        return PICKER_BILLBOARD;
    }

    public static BBSShader getPickerBillboardNoShadingProgram()
    {
        return PICKER_BILLBOARD_NO_SHADING;
    }

    public static BBSShader getPickerParticlesProgram()
    {
        return PICKER_PARTICLES;
    }

    public static BBSShader getPickerModelsProgram()
    {
        return PICKER_MODELS;
    }

    public static BBSShader getPickerBlockProgram()
    {
        return PICKER_BLOCK;
    }

    public static BBSShader getTextureModelPick()
    {
        return TEXTURE_MODEL_PICK;
    }

    public static BBSShader getTextureModelBrush()
    {
        return TEXTURE_MODEL_BRUSH;
    }
}
