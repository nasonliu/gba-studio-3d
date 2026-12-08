#version 300 es
precision highp float;

in vec2 vTexCoord;
in vec2 vScreenUv;

uniform sampler2D uTexture;
uniform vec2 uTexSize;
uniform int uColorCorrection;
uniform float uPlaneDepth01;
uniform float uPlaneCoc;
uniform float uIsHud;
uniform float uLightStrength;
uniform vec2 uCameraTilt;

layout(location = 0) out vec4 fragColor;
layout(location = 1) out vec4 fragDepthMeta;

vec3 applyGbaColor(vec3 c, int mode) {
    if (mode == 1) {
        vec3 lin = pow(clamp(c, 0.0, 1.0), vec3(2.75));
        mat3 m = mat3(0.85, 0.08, 0.03, 0.09, 0.78, 0.14, 0.06, 0.14, 0.83);
        return pow(clamp(m * lin, 0.0, 1.0), vec3(1.0 / 2.2));
    } else if (mode == 2) {
        vec3 lin = pow(clamp(c, 0.0, 1.0), vec3(2.3));
        mat3 m = mat3(0.95, 0.03, 0.01, 0.03, 0.94, 0.03, 0.02, 0.03, 0.96);
        return pow(clamp(m * lin, 0.0, 1.0), vec3(1.0 / 2.2));
    }
    return c;
}

void main() {
    vec2 snappedUv = (floor(vTexCoord * uTexSize) + 0.5) / uTexSize;
    vec4 texel = texture(uTexture, snappedUv);
    if (texel.a < 0.01) {
        discard;
    }

    vec3 col = applyGbaColor(texel.rgb, uColorCorrection);

    // Subtle aerial perspective haze on deep background layers + warm rim lift on focal plane
    float nonHud = 1.0 - smoothstep(0.35, 0.75, uIsHud);
    float farFactor = clamp(1.0 - uPlaneDepth01, 0.0, 1.0) * nonHud;
    float mistMix = farFactor * clamp(uLightStrength, 0.0, 1.0) * 0.14;
    vec3 skyMist = mix(vec3(0.54, 0.67, 0.90), vec3(0.72, 0.78, 0.92), clamp(vScreenUv.y, 0.0, 1.0));
    col = mix(col, skyMist, mistMix);

    // Subtle directional rim highlight across tilted mid/focal layers
    float directionalBias = clamp(0.5 + 0.35 * (vScreenUv.x - 0.5 - uCameraTilt.x * 0.4) + 0.25 * (vScreenUv.y - 0.5), 0.0, 1.0);
    float rimLift = (1.0 - farFactor * 0.5) * nonHud * clamp(uLightStrength, 0.0, 1.0) * 0.045 * directionalBias;
    col = clamp(col + vec3(rimLift, rimLift * 0.92, rimLift * 0.75), 0.0, 1.0);

    fragColor = vec4(col, texel.a);
    fragDepthMeta = vec4(clamp(uPlaneCoc, 0.0, 1.0), clamp(uPlaneDepth01, 0.0, 1.0), uIsHud, texel.a);
}
