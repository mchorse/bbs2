#version 150

uniform vec4 ColorModulator;
out vec4 fragColor;
in vec4 vertexColor;

void main()
{
    fragColor = ColorModulator * vertexColor;
}
