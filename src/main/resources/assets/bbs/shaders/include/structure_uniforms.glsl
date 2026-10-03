layout(std140) uniform BBSShaderUniforms
{
    mat4 ModelViewMat;
    mat4 ProjMat;
    mat3 IViewRotMat;
    vec4 ColorModulator;
    float FogEnvironmentalStart;
    float FogEnvironmentalEnd;
    float FogRenderDistanceStart;
    float FogRenderDistanceEnd;
    vec4 FogColor;
    int Light;
    float AlphaCutoff;
};
