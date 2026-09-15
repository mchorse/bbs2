#version 150

uniform sampler2D Sampler0;
uniform int AlphaLock;
uniform float Material;
uniform float DrawId;
in vec2 texCoord;
out vec4 fragColor;

void main()
{
    if (AlphaLock != 0 && texture(Sampler0, texCoord).a < 0.1)
    {
        discard;
    }

    float primitive = float(gl_PrimitiveID + 1);
    fragColor = vec4(texCoord, Material > 0.5 ? primitive : -primitive, DrawId);
}
