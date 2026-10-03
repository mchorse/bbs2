vec2 bbs_fog_distance(mat4 modelView, mat3 inverseViewRotation, vec3 position)
{
    vec3 offset = inverseViewRotation * (modelView * vec4(position, 1.0)).xyz;

    return vec2(length(offset), max(length(offset.xz), abs(offset.y)));
}

float bbs_linear_fog_value(float distance, float start, float end)
{
    if (distance <= start)
    {
        return 0.0;
    }
    else if (distance >= end)
    {
        return 1.0;
    }

    return (distance - start) / (end - start);
}

vec4 bbs_apply_fog(vec4 color, vec2 distance, float environmentalStart, float environmentalEnd, float renderDistanceStart, float renderDistanceEnd, vec4 fogColor)
{
    float environmental = bbs_linear_fog_value(distance.x, environmentalStart, environmentalEnd);
    float renderDistance = bbs_linear_fog_value(distance.y, renderDistanceStart, renderDistanceEnd);
    float factor = max(environmental, renderDistance);

    return vec4(mix(color.rgb, fogColor.rgb, factor * fogColor.a), color.a);
}
