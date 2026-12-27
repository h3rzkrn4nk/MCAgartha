package dev.agartha.client.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ShaderPackCloudsTest {
    @Test
    void complementarysCloudFunctionReturnsNothingWhileHidden() {
        String head = "vec4 GetClouds(inout float cloudLinearDepth, float skyFade, vec3 cameraPos, vec3 playerPos,\n"
                + "               float lViewPos, float VdotS, float VdotU, float dither, vec3 auroraBorealis, vec3 nightNebula) {";
        String body = "\n    vec4 clouds = vec4(0.0);\n    return clouds;\n}\n";
        assertEquals("uniform float agarthaHideClouds;\n" + head + " if (agarthaHideClouds > 0.5) return vec4(0.0);" + body,
                ShaderPackClouds.hideable(head + body));
    }

    @Test
    void callsAndOtherFunctionsStay() {
        String program = "vec4 GetCloudShadow(vec3 pos) { return vec4(1.0); }\n"
                + "void main() { vec4 clouds = GetClouds(depth, fade); if (clouds.a > 0.0) { discard; } }";
        assertEquals(program, ShaderPackClouds.hideable(program));
    }
}
