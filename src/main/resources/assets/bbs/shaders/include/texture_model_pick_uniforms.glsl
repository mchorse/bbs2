layout(std140) uniform BBSShaderUniforms
{
    mat4 ModelViewMat;
    mat4 CameraProjection;
    int AlphaLock;
    float Material;
    float DrawId;
};
