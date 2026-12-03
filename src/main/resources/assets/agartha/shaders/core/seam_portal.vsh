#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// Seam tile top faces, relative to their chunk's corner; ModelOffset moves them
// camera-relative, so the position is also the ray from the camera.
in vec3 Position;
// The far Maw shaft this tile opens into: its centre column's middle (relative to the
// chunk's corner) and the radii of its bottom and top openings in blocks (colour red and
// green, 0-255 / 255).
in vec2 UV0;
in vec4 Color;

out vec3 viewRay;
flat out vec2 shaftCentre;
flat out vec2 shaftRadii;

void main() {
    vec3 pos = Position + ModelOffset;
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);
    viewRay = pos;
    shaftCentre = UV0 + ModelOffset.xz;
    shaftRadii = floor(Color.rg * 255.0 + 0.5);
}
