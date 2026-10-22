#version 450

#include <bbs:film_downsample_uniforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) out vec4 fragColor;

vec3 toLinear(vec3 color)
{
    return mix(pow((color + 0.055) / 1.055, vec3(2.4)), color / 12.92, lessThanEqual(color, vec3(0.04045)));
}

vec3 toSRGB(vec3 color)
{
    return mix(1.055 * pow(color, vec3(1.0 / 2.4)) - 0.055, color * 12.92, lessThanEqual(color, vec3(0.0031308)));
}

void main()
{
    ivec2 origin = ivec2(gl_FragCoord.xy) * Scale;
    vec3 color = vec3(0.0);
    float alpha = 0.0;

    for (int y = 0; y < Scale; y++)
    {
        for (int x = 0; x < Scale; x++)
        {
            vec4 texel = clamp(texelFetch(Sampler0, origin + ivec2(x, y), 0), 0.0, 1.0);

            color += toLinear(texel.rgb);
            alpha += texel.a;
        }
    }

    float count = float(Scale * Scale);

    fragColor = vec4(toSRGB(color / count), alpha / count);
}
