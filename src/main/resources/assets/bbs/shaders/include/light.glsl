vec4 minecraft_mix_light(vec3 first, vec3 second, vec3 normal, vec4 color)
{
    float amount = min(1.0, 0.4 + 0.6 * (max(0.0, dot(first, normal)) + max(0.0, dot(second, normal))));
    return vec4(color.rgb * amount, color.a);
}
