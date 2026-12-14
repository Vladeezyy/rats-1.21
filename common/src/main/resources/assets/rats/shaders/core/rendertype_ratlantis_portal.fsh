#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>
#include <minecraft:oit.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

layout(location = 0) in vec4 texProj0;
layout(location = 1) in vec4 vertexColor;

const mat4 SCALE_TRANSLATE = mat4(
    0.5, 0.0, 0.0, 0.5,
    0.0, 0.5, 0.0, 0.5,
    0.0, 0.0, 1.0, 0.0,
    0.0, 0.0, 0.0, 1.0
);

mat4 portal_layer(float layer) {
    mat4 translate = mat4(
        1.0, 0.0, 0.0, sin(12.0 / layer * (GameTime * 20.0)),
        0.0, 1.0, 0.0, -(2.0 + layer / 0.5) * (GameTime * 75.0),
        0.0, 0.0, 1.0, 0.0,
        0.0, 0.0, 0.0, 1.0
    );

    return mat4(mat2((4.5 - layer / 4.0))) * translate * SCALE_TRANSLATE;
}

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

void main() {
    vec4 color = textureProj(Sampler0, texProj0) * vec4(vertexColor[0], vertexColor[1], vertexColor[2], 0.5);
    for (int i = 0; i < PORTAL_LAYERS; i++) {
        // integer division as the original's 1/(i+1): full alpha for the first layer, none for the others
        color += textureProj(Sampler1, texProj0 * portal_layer(float(i + 1))) * vec4(vertexColor[0], vertexColor[1], vertexColor[2], float(1 / (i + 1)));
    }
    // the layers can add up past 1 (a plain blend clamps it; improved transparency does not)
    color = clamp(color, 0.0, 1.0);
    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    #endif
    fragColor = color;
    #endif
}
