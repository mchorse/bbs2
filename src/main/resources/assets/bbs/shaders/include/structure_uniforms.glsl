layout(std140) uniform BBSShaderUniforms
{
    mat4 ModelViewMat;
    mat4 ProjMat;
    vec4 ColorModulator;
    float FogStart;
    float FogEnd;
    vec4 FogColor;
    int FogShape;
    int Light;
    float AlphaCutoff;
};
