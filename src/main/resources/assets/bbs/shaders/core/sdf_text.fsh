#version 450

layout(location = 0) in vec4 vertexColor;
layout(location = 1) in vec2 texCoord;
uniform sampler2D Sampler0;
#include <bbs:transparency.glsl>

/* The distance field stores the glyph edge at 128 / 255 */
const float EDGE = 128.0 / 255.0;

void main()
{
    float field = texture(Sampler0, texCoord).r;
    float width = max(length(vec2(dFdx(field), dFdy(field))) * 0.7071, 0.0001);
    float coverage = smoothstep(EDGE - width, EDGE + width, field);
    float alpha = vertexColor.a * coverage;

    if (alpha <= 0.0)
    {
        discard;
    }

    bbs_write_color(vec4(vertexColor.rgb, alpha));
}
