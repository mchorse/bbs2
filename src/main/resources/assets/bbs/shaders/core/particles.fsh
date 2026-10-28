#version 150

uniform vec4 ColorModulator;
out vec4 fragColor;
in vec4 vertexColor;
uniform sampler2D Sampler0;
in vec2 texCoord;

void main()
{
    vec4 color = ColorModulator * vertexColor * texture(Sampler0, texCoord);

    if (color.a < 0.1)
    {
        discard;
    }

    fragColor = color;
}
