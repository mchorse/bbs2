layout(std140) uniform BBSShaderUniforms
{
    mat4 ModelViewMat;
    mat4 CameraProjection;
    vec2 TextureSize;
    vec2 BrushOrigin;
    vec4 BrushColor;
};
