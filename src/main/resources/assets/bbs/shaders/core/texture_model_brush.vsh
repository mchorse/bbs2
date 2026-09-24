#version 150

in vec3 Position;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 CameraProjection;

out vec2 texCoord;
out vec4 projected;

void main()
{
    projected = CameraProjection * ModelViewMat * vec4(Position, 1.0);
    gl_Position = projected;
    texCoord = UV0;
}
