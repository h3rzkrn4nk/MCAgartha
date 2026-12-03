#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec2 UV0;
in vec4 Color;

out vec2 texCoord0;
out vec4 vertexColor;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    // The depth test accepts only pixels at the scene's clear depth.
    gl_Position.z = gl_Position.w;
    texCoord0 = UV0;
    vertexColor = Color;
}
