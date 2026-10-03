layout(std140) uniform BBSShaderUniforms
{
    mat4 ModelViewMat;
    mat4 ProjMat;
    vec4 ColorModulator;
    int Target;
    vec4 HighlightColor;
};
