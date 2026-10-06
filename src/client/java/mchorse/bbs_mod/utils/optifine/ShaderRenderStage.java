package mchorse.bbs_mod.utils.optifine;

public enum ShaderRenderStage
{
    NONE,
    SKY,
    SUNSET,
    CUSTOM_SKY,
    SUN,
    MOON,
    STARS,
    VOID,
    TERRAIN_SOLID,
    TERRAIN_CUTOUT_MIPPED,
    TERRAIN_CUTOUT,
    ENTITIES,
    BLOCK_ENTITIES,
    DESTROY,
    OUTLINE,
    DEBUG,
    HAND_SOLID,
    TERRAIN_TRANSLUCENT,
    TRIPWIRE,
    PARTICLES,
    CLOUDS,
    RAIN_SNOW,
    WORLD_BORDER,
    HAND_TRANSLUCENT;

    public static String processSource(String source)
    {
        if (!source.contains("renderStage") && !source.contains("MC_RENDER_STAGE_"))
        {
            return source;
        }

        StringBuilder header = new StringBuilder();

        for (ShaderRenderStage stage : values())
        {
            String name = "MC_RENDER_STAGE_" + stage.name();

            header.append("#ifndef ").append(name).append('\n');
            header.append("#define ").append(name).append(' ').append(stage.ordinal()).append('\n');
            header.append("#endif\n");
        }

        return ShaderSource.insertHeader(source, header.toString());
    }
}
