#version 450

#include <bbs:structure_uniforms.glsl>
#include <bbs:fog.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec2 vertexDistance;
layout(location = 1) in vec2 texCoord0;
layout(location = 2) in vec4 vertexColor;
#include <bbs:transparency.glsl>

void main()
{
    vec4 color = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;

    if (color.a < AlphaCutoff)
    {
        discard;
    }

    bbs_write_color(bbs_apply_fog(color, vertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor));
}
