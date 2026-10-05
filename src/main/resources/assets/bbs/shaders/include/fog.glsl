vec4 linear_fog(vec4 color, float distance, float start, float end, vec4 fog)
{
    float amount = smoothstep(start, end, distance) * fog.a;
    return vec4(mix(color.rgb, fog.rgb, amount), color.a);
}

float fog_distance(mat4 view, vec3 position, int shape)
{
    vec3 eye = (view * vec4(position, 1.0)).xyz;
    return shape == 0 ? length(eye) : max(length(eye.xz), abs(eye.y));
}
