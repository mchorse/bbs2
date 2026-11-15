#version 450

#include <bbs:film_bloom_uniforms.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);
const float KNEE = 0.5;

vec3 toLinear(vec3 color)
{
    vec3 magnitude = abs(color);
    vec3 linear = mix(pow((magnitude + 0.055) / 1.055, vec3(2.4)), magnitude / 12.92, lessThanEqual(magnitude, vec3(0.04045)));

    return sign(color) * linear;
}

vec3 toSRGB(vec3 color)
{
    vec3 magnitude = abs(color);
    vec3 srgb = mix(1.055 * pow(magnitude, vec3(1.0 / 2.4)) - 0.055, magnitude * 12.92, lessThanEqual(magnitude, vec3(0.0031308)));

    return sign(color) * srgb;
}

/* Soft knee threshold: a quadratic ramp around the threshold instead of a hard cut, so bloom does not pop */
vec3 bright(vec3 srgb)
{
    vec3 color = max(toLinear(srgb), 0.0);
    float threshold = toLinear(vec3(max(Parameters.y, 0.0))).x;
    float knee = threshold * KNEE + 0.00001;
    float brightness = max(color.r, max(color.g, color.b));
    float soft = clamp(brightness - threshold + knee, 0.0, 2.0 * knee);

    soft = soft * soft / (4.0 * knee);

    return color * max(soft, brightness - threshold) / max(brightness, 0.00001);
}

vec3 tap(vec2 uv, bool prefilter)
{
    vec3 color = texture(Sampler0, uv).rgb;

    return prefilter ? bright(color) : color;
}

/* Karis average: weighs groups by inverse luminance, so single bright pixels do not flicker */
vec3 karis(vec3 a, vec3 b, vec3 c, vec3 d, float weight, inout float total)
{
    vec3 average = (a + b + c + d) * 0.25;
    float scaled = weight / (1.0 + dot(average, LUMA));

    total += scaled;

    return average * scaled;
}

/* The 13-tap downsample from "Next Generation Post Processing in Call of Duty: Advanced Warfare" */
vec3 downsample(vec2 uv, bool prefilter)
{
    vec2 texel = 1.0 / vec2(textureSize(Sampler0, 0));

    vec3 a = tap(uv + texel * vec2(-2.0, 2.0), prefilter);
    vec3 b = tap(uv + texel * vec2(0.0, 2.0), prefilter);
    vec3 c = tap(uv + texel * vec2(2.0, 2.0), prefilter);
    vec3 d = tap(uv + texel * vec2(-2.0, 0.0), prefilter);
    vec3 e = tap(uv, prefilter);
    vec3 f = tap(uv + texel * vec2(2.0, 0.0), prefilter);
    vec3 g = tap(uv + texel * vec2(-2.0, -2.0), prefilter);
    vec3 h = tap(uv + texel * vec2(0.0, -2.0), prefilter);
    vec3 i = tap(uv + texel * vec2(2.0, -2.0), prefilter);
    vec3 j = tap(uv + texel * vec2(-1.0, 1.0), prefilter);
    vec3 k = tap(uv + texel * vec2(1.0, 1.0), prefilter);
    vec3 l = tap(uv + texel * vec2(-1.0, -1.0), prefilter);
    vec3 m = tap(uv + texel * vec2(1.0, -1.0), prefilter);

    if (prefilter)
    {
        float total = 0.0;
        vec3 color = karis(j, k, l, m, 0.5, total);

        color += karis(a, b, d, e, 0.125, total);
        color += karis(b, c, e, f, 0.125, total);
        color += karis(d, e, g, h, 0.125, total);
        color += karis(e, f, h, i, 0.125, total);

        return color / total;
    }

    return e * 0.125 + (a + c + g + i) * 0.03125 + (b + d + f + h) * 0.0625 + (j + k + l + m) * 0.125;
}

vec3 tent(sampler2D mip, vec2 uv)
{
    vec2 texel = 1.0 / vec2(textureSize(mip, 0));
    vec3 color = texture(mip, uv).rgb * 4.0;

    color += (texture(mip, uv + vec2(-texel.x, 0.0)).rgb + texture(mip, uv + vec2(texel.x, 0.0)).rgb) * 2.0;
    color += (texture(mip, uv + vec2(0.0, -texel.y)).rgb + texture(mip, uv + vec2(0.0, texel.y)).rgb) * 2.0;
    color += texture(mip, uv - texel).rgb + texture(mip, uv + texel).rgb;
    color += texture(mip, uv + vec2(-texel.x, texel.y)).rgb + texture(mip, uv + vec2(texel.x, -texel.y)).rgb;

    return color / 16.0;
}

void main()
{
    if (Mode == 0 || Mode == 1)
    {
        fragColor = vec4(downsample(texCoord, Mode == 0), 1.0);
    }
    else if (Mode == 2)
    {
        fragColor = vec4(mix(texture(Sampler1, texCoord).rgb, tent(Sampler0, texCoord), clamp(Parameters.z, 0.0, 1.0)), 1.0);
    }
    else
    {
        vec4 source = texture(Sampler0, texCoord);
        vec3 result = toSRGB(toLinear(source.rgb) + tent(Sampler1, texCoord) * max(Parameters.x, 0.0) * Strength);

        fragColor = vec4(clamp(mix(result, source.rgb, isnan(result)), -65504.0, 65504.0), source.a);
    }
}
