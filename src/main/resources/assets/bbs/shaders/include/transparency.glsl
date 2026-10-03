#define ProjMat BBSOitProjection
#include <minecraft:oit.glsl>
#undef ProjMat

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

void bbs_write_color(vec4 color)
{
#ifdef OIT_ADDITIVE
    color.a = min(color.a, 0.99);
#endif

#ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
#else
#ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
#endif
    fragColor = color;
#endif
}
