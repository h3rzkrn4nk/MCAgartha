#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:fog.glsl>

// Day and night panoramas of the far side's sky (vanilla title-screen face layout).
uniform samplerCube Sampler0;
uniform samplerCube Sampler1;
// The block atlas: the far shaft's walls.
uniform sampler2D Sampler2;
// The lightmap, as for terrain.
uniform sampler2D Sampler3;
// The return platform texture, composited over the mirrored shaft.
uniform sampler2D Sampler4;

in vec3 viewRay;
flat in vec2 shaftCentre;
flat in vec2 shaftRadii;

out vec4 fragColor;

// TextureMat carries the far shaft (SeamPortalRenderer.shaftParameters):
// [0] = (depth in layers, view height, glass flag, light 0), [1] = wall sprite (u0, v0, u1, v1),
// [2] = (shaft layers shown, layers they fade over, sky spread, -), [3] = light 1-4. The light is SeamLight's: the near shaft's light at these
// heights above the seam, block * 16 + sky, three 8-bit samples to a float.
const int MAX_LAYERS = 256;
const int LIGHT_SAMPLES = 15;
const float LIGHT_LAYERS[LIGHT_SAMPLES] = float[LIGHT_SAMPLES](
        2.0, 3.0, 5.0, 8.0, 12.0, 16.0, 24.0, 32.0, 40.0, 52.0, 64.0, 80.0, 96.0, 112.0, 128.0);

int lightSample(int index) {
    int word = index / 3;
    float bits = word == 0 ? TextureMat[0].w : TextureMat[3][word - 1];
    return (int(bits) >> (8 * (index - 3 * word))) & 255;
}

// The far shaft's light at a layer, as the lightmap colour (SeamLight.at, then the lookup
// of vanilla's sample_lightmap with fractional light levels).
vec3 farLight(float layer) {
    int upper = 0;
    while (upper < LIGHT_SAMPLES && LIGHT_LAYERS[upper] <= layer) upper++;
    int lower = max(upper - 1, 0);
    upper = min(upper, LIGHT_SAMPLES - 1);
    float t = upper == lower ? 0.0
            : clamp((layer - LIGHT_LAYERS[lower]) / (LIGHT_LAYERS[upper] - LIGHT_LAYERS[lower]), 0.0, 1.0);
    int a = lightSample(lower);
    int b = lightSample(upper);
    vec2 levels = mix(vec2(a >> 4, a & 15), vec2(b >> 4, b & 15), t);
    return texture(Sampler3, clamp(levels / 16.0 + 0.5 / 16.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0))).rgb;
}

const int HIT_SKY = 0;
const int HIT_WALL_X = 1;   // a wall facing along x
const int HIT_WALL_Z = 2;   // a wall facing along z
const int HIT_LEDGE = 3;    // the underside of a layer where the shaft narrows

// Distance along a ray from p (direction d) to where |p.axis| reaches w, leaving the square.
float exitDistance(float p, float d, float w) {
    if (d > 0.0) return (w - p) / d;
    if (d < 0.0) return (-w - p) / d;
    return 1.0e30;
}

// The far sky along a far-side direction. The window works as a wide-angle lens: the
// direction's horizontal part is scaled by the sky lens to map the low return pad's view
// onto the far panorama.
vec3 farSky(vec3 farSide) {
    float spread = TextureMat[2].z;
    vec3 lensed = normalize(vec3(farSide.x * spread, farSide.y, farSide.z * spread));
    // Vanilla's cubemap layout (CubeMapTexture face order, rows flipped) wants (x, -y, -z).
    vec3 lookup = vec3(lensed.x, -lensed.y, -lensed.z);
    vec3 day = texture(Sampler0, lookup).rgb;
    vec3 night = texture(Sampler1, lookup).rgb;
    // ColorModulator: rgb tints (the far side's light), alpha is the night panorama's share.
    return mix(day, night, ColorModulator.a) * ColorModulator.rgb;
}

void main() {
    // Seen from below the seam plane: the painted tile is one-sided, so is the window.
    if (viewRay.y >= 0.0) {
        discard;
    }
    vec3 dir = normalize(viewRay);
    // Crossing the seam keeps the heading and flips up and down: the ray goes on upward,
    // up the far Maw, as seen from its return pad, where a crossing arrives. Traced here
    // unfolded, as if the far shaft hung below the seam: the seam plane is the top of the
    // far return pad, and depth below it is height above that.
    float rise = -dir.y;
    vec2 start = viewRay.xz - shaftCentre;
    float depthLayers = TextureMat[0].x;
    float viewHeight = TextureMat[0].y;
    float bottomRadius = shaftRadii.x;
    float topRadius = shaftRadii.y;
    // Only the shaft's lowest layers are drawn, fading into the sky above them, so that
    // the walls do not close the view of the sky down to a speck.
    float shownLayers = TextureMat[2].x;
    float fadeLayers = TextureMat[2].y;

    int hit = HIT_SKY;
    float hitDistance = 0.0;
    for (int step = 0; step < MAX_LAYERS; step++) {
        // Far block layer minY + layer, spanning depths step to step + 1.
        float layer = viewHeight + float(step);
        if (layer > depthLayers || float(step) >= shownLayers) break;
        float enter = float(step) / rise;
        float leave = float(step + 1) / rise;
        vec2 p = start + dir.xz * enter;
        // PolarMawFeature.openingRadius: linear from bottom to top, rounded per layer.
        float halfWidth = floor(mix(bottomRadius, topRadius, layer / depthLayers) + 0.5) + 0.5;
        // Outside the shaft as the layer begins: the underside of its wall. At the first
        // layer that is where the window is wider than the far shaft at the pad's height.
        if (abs(p.x) > halfWidth || abs(p.y) > halfWidth) {
            hit = HIT_LEDGE;
            hitDistance = enter;
            break;
        }
        float wallX = enter + exitDistance(p.x, dir.x, halfWidth);
        float wallZ = enter + exitDistance(p.y, dir.z, halfWidth);
        float wall = min(wallX, wallZ);
        if (wall < leave) {
            hit = wallX < wallZ ? HIT_WALL_X : HIT_WALL_Z;
            hitDistance = wall;
            break;
        }
    }

    // Texture coordinates of the hit, unwrapped (whole blocks) so that their screen-space
    // derivatives pick the right mip level; the centre column's middle is a block's middle.
    vec3 local = vec3(start.x, 0.0, start.y) + dir * hitDistance;
    float height = viewHeight - local.y; // far height above the far seam block's base
    vec2 coord;
    if (hit == HIT_WALL_X) {
        coord = vec2(local.z + 0.5, -height);
    } else if (hit == HIT_WALL_Z) {
        coord = vec2(local.x + 0.5, -height);
    } else {
        coord = vec2(local.x + 0.5, local.z + 0.5);
    }
    // Bounded only against the jumps where one surface meets another.
    vec2 gradX = clamp(dFdx(coord), vec2(-64.0), vec2(64.0));
    vec2 gradY = clamp(dFdy(coord), vec2(-64.0), vec2(64.0));

    vec4 color;
    float distanceAlong;
    vec3 farSide = vec3(dir.x, -dir.y, dir.z);
    if (hit == HIT_SKY) {
        color = vec4(farSky(farSide), 1.0);
        // The sky is not terrain: fog it as the opening itself.
        distanceAlong = 0.0;
    } else {
        vec4 sprite = TextureMat[1];
        vec2 size = sprite.zw - sprite.xy;
        vec2 uv = sprite.xy + fract(coord) * size;
        vec3 texel = textureGrad(Sampler2, uv, gradX * size, gradY * size).rgb;
        // Vanilla's directional face shading: down faces 0.5, x faces 0.6, z faces 0.8.
        float shade = hit == HIT_WALL_X ? 0.6 : hit == HIT_WALL_Z ? 0.8 : 0.5;
        vec3 wallColor = texel * shade * farLight(height);
        // Walls fade into the sky over the top fadeLayers of the shaft that is shown.
        float fade = clamp((hitDistance * rise - (shownLayers - fadeLayers)) / max(fadeLayers, 1.0), 0.0, 1.0);
        color = vec4(mix(wallColor, farSky(farSide), fade), 1.0);
        distanceAlong = hitDistance * (1.0 - fade);
    }
    // Fog by the whole path: camera to seam, then up the far shaft from the pad.
    vec3 travelled = viewRay + dir * distanceAlong;
    fragColor = apply_fog(color, fog_spherical_distance(travelled), fog_cylindrical_distance(travelled),
            FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
    if (TextureMat[0].z > 0.5) {
        // The texture and tile edges follow the actual glass surface, not the distant shaft.
        vec2 tile = fract(start + 0.5);
        vec4 glass = texture(Sampler4, tile);
        vec2 edge = min(tile, 1.0 - tile);
        float border = 1.0 - smoothstep(0.025, 0.075, min(edge.x, edge.y));
        vec3 surface = mix(glass.rgb * vec3(0.62, 0.79, 0.88), vec3(0.53, 0.75, 0.84), border);
        float opacity = mix(glass.a * 0.75, 0.84, border);
        fragColor.rgb = mix(fragColor.rgb, surface, opacity);
    }
}
