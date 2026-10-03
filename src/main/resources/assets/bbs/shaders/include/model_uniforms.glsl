layout(std140) uniform BBSShaderUniforms
{
    mat4 ModelViewMat;
    mat4 ProjMat;
    mat3 IViewRotMat;
    vec4 ColorModulator;
    vec3 Light0_Direction;
    vec3 Light1_Direction;
    float FogEnvironmentalStart;
    float FogEnvironmentalEnd;
    float FogRenderDistanceStart;
    float FogRenderDistanceEnd;
    vec4 FogColor;
    mat3 NormalMat;
};
