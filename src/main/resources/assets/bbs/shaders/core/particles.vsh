#version 450

#include <bbs:particles_uniforms.glsl>
#include <bbs:fog.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;
layout(location = 3) in ivec2 UV2;

uniform sampler2D Sampler2;

layout(location = 0) out vec2 vertexDistance;
layout(location = 1) out vec2 texCoord0;
layout(location = 2) out vec4 vertexColor;

void main()
{
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexDistance = bbs_fog_distance(ModelViewMat, IViewRotMat, Position);
    texCoord0 = UV0;
    vertexColor = Color * texelFetch(Sampler2, clamp(UV2 / 16, ivec2(0), textureSize(Sampler2, 0) - 1), 0);
}
