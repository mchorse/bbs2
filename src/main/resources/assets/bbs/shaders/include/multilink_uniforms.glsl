layout(std140) uniform BBSShaderUniforms
{
    mat4 ModelViewMat;
    mat4 ProjMat;
    vec4 ColorModulator;
    vec2 Size;
    vec4 Filters;
};
