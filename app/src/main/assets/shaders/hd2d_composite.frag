#version 300 es
precision highp float;

in vec2 vTexCoord;

uniform sampler2D uSceneTex;
uniform sampler2D uMetaTex;
uniform sampler2D uBloomTex;
uniform vec2 uTexelSize;
uniform float uBlurStrength;
uniform float uBloomStrength;
uniform float uLightStrength;
uniform float uDynamicLightStrength;
uniform float uMultiLayer;
uniform vec2 uCameraTilt;
uniform float uTime;
uniform int uLightCount;
uniform vec4 uLightPosRad[6];
uniform vec4 uLightColInt[6];

layout(location = 0) out vec4 fragColor;

// 12-sample Vogel golden-angle disc pattern
vec2 bokehOffset(int idx) {
    float fi = float(idx) + 0.5;
    float r = sqrt(fi / 12.0);
    float a = fi * 2.39996323;
    return vec2(cos(a), sin(a)) * r;
}

void main() {
    vec4 centerCol = texture(uSceneTex, vTexCoord);
    vec4 centerMeta = texture(uMetaTex, vTexCoord);

    float layerCoc = centerMeta.r;
    float centerDepth = centerMeta.g;
    float isHud = centerMeta.b;

    // Classic tilt-shift top/bottom shallow depth band (focal center remains razor sharp)
    float tiltShiftBand = smoothstep(0.17, 0.50, abs(vTexCoord.y - 0.51));
    float rawCoc = (uMultiLayer > 0.5)
        ? max(layerCoc * 0.85, tiltShiftBand * 0.58 * (1.0 - step(0.45, centerDepth) * 0.50))
        : (tiltShiftBand * 0.92);
    float hudProtect = 1.0 - smoothstep(0.35, 0.75, isHud);
    float finalCoc = clamp(rawCoc * hudProtect * uBlurStrength, 0.0, 1.0);

    vec3 col = centerCol.rgb;
    if (finalCoc > 0.025) {
        vec3 acc = centerCol.rgb * 1.2;
        float weightSum = 1.2;
        float maxRadius = finalCoc * 8.5;

        for (int i = 0; i < 12; ++i) {
            vec2 off = bokehOffset(i) * maxRadius * uTexelSize;
            vec2 sampleUv = clamp(vTexCoord + off, vec2(0.002), vec2(0.998));
            vec4 sCol = texture(uSceneTex, sampleUv);
            vec4 sMeta = texture(uMetaTex, sampleUv);

            // Prevent distant sharp foreground / HUD from bleeding unfairly or background smearing over crisp sprites
            float depthGuard = (sMeta.g <= centerDepth + 0.16) ? 1.0 : 0.22;
            float sHudProtect = 1.0 - smoothstep(0.4, 0.8, sMeta.b);
            float w = depthGuard * mix(0.35, 1.0, sHudProtect);
            acc += sCol.rgb * w;
            weightSum += w;
        }
        vec3 bokehCol = acc / max(weightSum, 0.001);
        col = mix(col, bokehCol, smoothstep(0.025, 0.25, finalCoc));
    }

    // HDR Screen-Blended Bloom
    vec3 bloom = texture(uBloomTex, vTexCoord).rgb;
    float bloomAmt = clamp(uBloomStrength, 0.0, 1.2) * 0.78;
    col = 1.0 - (1.0 - col) * (1.0 - clamp(bloom * bloomAmt, 0.0, 0.95));

    // Soft atmospheric air scattering halo around active PPU point lights
    if (uDynamicLightStrength > 0.01 && uLightCount > 0 && hudProtect > 0.01) {
        vec3 halo = vec3(0.0);
        for (int i = 0; i < 6; ++i) {
            if (i >= uLightCount) break;
            vec4 posRad = uLightPosRad[i];
            vec4 colInt = uLightColInt[i];
            vec2 dxy = (vTexCoord - posRad.xy) * vec2(1.5, 1.0);
            float dist = length(dxy);
            float haloRad = max(posRad.w * 0.95, 0.08);
            if (dist < haloRad) {
                float k = pow(1.0 - dist / haloRad, 2.2) * colInt.w;
                halo += colInt.rgb * k;
            }
        }
        col += halo * hudProtect * clamp(uDynamicLightStrength, 0.0, 1.2) * 0.16;
    }

    // Gyro-reactive soft atmospheric directional volumetric sunlight (zero harsh starburst spokes)
    if (uLightStrength > 0.01) {
        vec2 sunCenter = vec2(0.84 - uCameraTilt.x * 0.22, 1.10 - uCameraTilt.y * 0.14);
        vec2 fromSun = vTexCoord - sunCenter;
        vec2 rayDir = normalize(vec2(-0.42 - uCameraTilt.x * 0.18, -0.91));
        float along = dot(fromSun, rayDir);
        float perp = dot(fromSun, vec2(-rayDir.y, rayDir.x));

        float shaftWide = exp(-pow(perp * 2.1, 2.0));
        float shaftSoftA = exp(-pow((perp + 0.19) * 5.2, 2.0));
        float shaftSoftB = exp(-pow((perp - 0.16) * 5.8, 2.0));
        float beamWash = smoothstep(-0.10, 0.38, along) * smoothstep(1.42, 0.12, length(fromSun));
        float sunProfile = (shaftWide * 0.52 + shaftSoftA * 0.26 + shaftSoftB * 0.22) * beamWash;

        float sceneLuma = dot(col, vec3(0.299, 0.587, 0.114));
        float litMod = mix(0.42, 1.0, smoothstep(0.05, 0.52, sceneLuma));
        float depthFactor = mix(1.0, 0.72, centerDepth);
        float rayIntensity = sunProfile * litMod * depthFactor * hudProtect * uLightStrength * 0.20;

        vec3 sunColor = vec3(1.0, 0.91, 0.68);
        col += sunColor * rayIntensity;

        // Subtle warm-highlight / cool-shadow HD-2D cinematic curve
        vec3 warmLift = col + vec3(0.025, 0.012, -0.012) * (sceneLuma * uLightStrength);
        vec3 coolShadow = mix(warmLift, warmLift * vec3(0.95, 0.98, 1.04), (1.0 - smoothstep(0.0, 0.35, sceneLuma)) * uLightStrength * 0.45);
        col = clamp(coolShadow, 0.0, 1.0);

        // Soft optical vignette around outer frame corners
        vec2 d = vTexCoord - vec2(0.5);
        float vignette = 1.0 - clamp(uLightStrength, 0.0, 1.0) * 0.16 * dot(d, d) * 2.1;
        col *= mix(vignette, 1.0, isHud * 0.75);
    }

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
