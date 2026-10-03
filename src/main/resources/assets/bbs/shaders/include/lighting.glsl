vec4 bbs_mix_light(vec3 light0, vec3 light1, vec3 normal, vec4 color)
{
    float light = min(1.0, (max(0.0, dot(light0, normal)) + max(0.0, dot(light1, normal))) * 0.6 + 0.4);

    return vec4(color.rgb * light, color.a);
}
