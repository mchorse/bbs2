#version 450

#include <bbs:model_uniforms.glsl>

#include <bbs:fog.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec2 vertexDistance;
layout(location = 1) in vec4 vertexColor;
layout(location = 2) in vec4 lightMapColor;
layout(location = 3) in vec4 overlayColor;
layout(location = 4) in vec2 texCoord0;
layout(location = 5) in vec4 normal;

#include <bbs:transparency.glsl>

void main()
{
    vec4 color = texture(Sampler0, texCoord0);

    if (color.a < 0.1)
    {
        discard;
    }

#ifdef BBS_PREMULTIPLIED
    color.rgb /= color.a;
#endif

    color *= vertexColor * ColorModulator;
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    color *= lightMapColor;

    bbs_write_color(bbs_apply_fog(color, vertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor));
}