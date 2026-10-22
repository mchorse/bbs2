#version 450

#include <bbs:film_downsample_uniforms.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;

void main()
{
    gl_Position = vec4(Position, 1.0);
}
