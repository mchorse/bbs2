#version 150

in vec3 Position;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
in vec4 Color;
out vec4 vertexColor;
in vec2 UV0;
out vec2 texCoord;
in ivec2 UV2;
uniform sampler2D Sampler2;

void main()
{
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color * texelFetch(Sampler2, UV2 / 16, 0);
    texCoord = UV0;
}
