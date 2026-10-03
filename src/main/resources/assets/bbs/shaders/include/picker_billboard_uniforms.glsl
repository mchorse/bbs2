layout(std140) uniform BBSShaderUniforms
{
    mat4 ModelViewMat;
    mat4 ProjMat;
    mat3 IViewRotMat;
    int Target;
};
