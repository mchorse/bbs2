float bbs_fog_distance(mat4 modelView, vec3 position, int shape)
{
    if (shape == 0)
    {
        return length((modelView * vec4(position, 1.0)).xyz);
    }

    float horizontal = length((modelView * vec4(position.x, 0.0, position.z, 1.0)).xyz);
    float vertical = length((modelView * vec4(0.0, position.y, 0.0, 1.0)).xyz);

    return max(horizontal, vertical);
}

vec4 bbs_linear_fog(vec4 color, float distance, float start, float end, vec4 fogColor)
{
    if (distance <= start)
    {
        return color;
    }

    float factor = distance < end ? smoothstep(start, end, distance) : 1.0;

    return vec4(mix(color.rgb, fogColor.rgb, factor * fogColor.a), color.a);
}
