#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:globals.glsl>

uniform sampler2D Sampler0;
uniform sampler2D DhDepth;
uniform sampler2D VoxyOpaqueDepth;
uniform sampler2D VoxyTranslucentDepth;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

bool hasTerrain(sampler2D depth, vec2 uv) {
    float z = texture(depth, uv).r;
    // LOD renderers can use either depth direction. The endpoints are clear or clipped.
    return z > 0.0 && z < 1.0;
}

void main() {
    vec2 uv = gl_FragCoord.xy / ScreenSize;
    if (hasTerrain(DhDepth, uv) || hasTerrain(VoxyOpaqueDepth, uv) || hasTerrain(VoxyTranslucentDepth, uv)) {
        discard;
    }

    vec4 color = texture(Sampler0, texCoord0) * vertexColor;
    if (color.a == 0.0) {
        discard;
    }
    fragColor = color * ColorModulator;
    // The depth test accepts only pixels at the scene's clear depth.
    gl_FragDepth = 1.0;
}
