#version 150

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

/* The distance field stores the glyph edge at 128 / 255 */
const float EDGE = 128.0 / 255.0;

void main()
{
    float field = texture(Sampler0, texCoord0).r;
    float width = max(length(vec2(dFdx(field), dFdy(field))) * 0.7071, 0.0001);
    float coverage = smoothstep(EDGE - width, EDGE + width, field);
    float alpha = vertexColor.a * coverage;

    if (alpha <= 0.0)
    {
        discard;
    }

    /* Premultiplied, so the offscreen subtitle buffer keeps correct edges */
    fragColor = vec4(vertexColor.rgb * alpha, alpha);
}
