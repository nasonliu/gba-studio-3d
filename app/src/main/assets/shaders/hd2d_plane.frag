#version 300 es
precision highp float;

in vec2 vTexCoord;
in vec2 vScreenUv;

uniform sampler2D uTexture;
uniform sampler2D uSurfaceMask;
uniform vec2 uTexSize;
uniform int uColorCorrection;
uniform float uPlaneDepth01;
uniform float uPlaneCoc;
uniform float uIsHud;
uniform float uLightStrength;
uniform float uDynamicLightStrength;
uniform float uWaterStrength;
uniform float uTime;
uniform vec2 uCameraTilt;
uniform int uLightCount;
uniform vec4 uLightPosRad[6];
uniform vec4 uLightColInt[6];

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

float lumaOf(vec3 c) {
    return dot(c, vec3(0.299, 0.587, 0.114));
}

void main() {
    vec2 invTex = 1.0 / max(uTexSize, vec2(1.0));
    vec2 snappedUv = (floor(vTexCoord * uTexSize) + 0.5) / uTexSize;
    vec4 texel = texture(uTexture, snappedUv);
    if (texel.a < 0.01) {
        discard;
    }

    float nonHud = 1.0 - smoothstep(0.35, 0.75, uIsHud);
    float maskVal = texture(uSurfaceMask, snappedUv).r;
    float isWater = smoothstep(0.49, 0.56, maskVal) * nonHud;
    float isEmissive = (1.0 - isWater) * smoothstep(0.05, 0.32, maskVal) * nonHud;

    // Automatic animated water refraction & ripple (safely clamped within water mask pixels)
    vec3 waterNormal = vec3(0.0, 0.0, 1.0);
    float waterSparkle = 0.0;
    if (isWater > 0.02 && uWaterStrength > 0.01) {
        vec2 pxPos = vTexCoord * uTexSize;
        float waveA = sin(pxPos.y * 0.42 + uTime * 2.5 + pxPos.x * 0.14);
        float waveB = cos(pxPos.x * 0.36 - uTime * 1.9 + pxPos.y * 0.11);
        vec2 waveOff = vec2(waveA, waveB) * 1.05 * uWaterStrength * invTex;
        vec2 candUv = clamp(snappedUv + waveOff, vec2(0.002), vec2(0.998));
        float candMask = texture(uSurfaceMask, candUv).r;
        if (candMask > 0.49) {
            texel = mix(texel, texture(uTexture, candUv), isWater * 0.75);
        }

        float dWaveX = cos(pxPos.y * 0.42 + uTime * 2.5 + pxPos.x * 0.14) * 0.14 -
                       sin(pxPos.x * 0.36 - uTime * 1.9 + pxPos.y * 0.11) * 0.36;
        float dWaveY = cos(pxPos.y * 0.42 + uTime * 2.5 + pxPos.x * 0.14) * 0.42 -
                       sin(pxPos.x * 0.36 - uTime * 1.9 + pxPos.y * 0.11) * 0.11;
        waterNormal = normalize(vec3(-dWaveX * 0.55 * uWaterStrength, -dWaveY * 0.55 * uWaterStrength, 1.0));

        // Gyro-tilt Fresnel glint & animated surface caustics
        vec3 viewDir = normalize(vec3(-uCameraTilt.x * 0.45, -uCameraTilt.y * 0.35, 1.0));
        float fresnel = pow(clamp(1.0 - max(dot(waterNormal, viewDir), 0.0), 0.0, 1.0), 2.2);
        vec3 sunHalf = normalize(normalize(vec3(0.42 - uCameraTilt.x * 0.35, 0.78 - uCameraTilt.y * 0.25, 0.72)) + viewDir);
        float glint = pow(max(dot(waterNormal, sunHalf), 0.0), 22.0);
        waterSparkle = (glint * 0.46 + fresnel * 0.22) * uWaterStrength * isWater;
    }

    vec3 col = applyGbaColor(texel.rgb, uColorCorrection);

    // Procedural 2.5D pseudo-normal bump map from local luminance gradient (alpha-aware at sprite borders)
    float centerL = lumaOf(texel.rgb);
    vec4 sL = texture(uTexture, clamp(snappedUv + vec2(-invTex.x, 0.0), vec2(0.0), vec2(1.0)));
    vec4 sR = texture(uTexture, clamp(snappedUv + vec2( invTex.x, 0.0), vec2(0.0), vec2(1.0)));
    vec4 sD = texture(uTexture, clamp(snappedUv + vec2(0.0,  invTex.y), vec2(0.0), vec2(1.0)));
    vec4 sU = texture(uTexture, clamp(snappedUv + vec2(0.0, -invTex.y), vec2(0.0), vec2(1.0)));
    float lL = mix(centerL, lumaOf(sL.rgb), smoothstep(0.1, 0.5, sL.a));
    float lR = mix(centerL, lumaOf(sR.rgb), smoothstep(0.1, 0.5, sR.a));
    float lD = mix(centerL, lumaOf(sD.rgb), smoothstep(0.1, 0.5, sD.a));
    float lU = mix(centerL, lumaOf(sU.rgb), smoothstep(0.1, 0.5, sU.a));

    float bumpScale = mix(2.3, 0.5, isWater);
    vec3 surfN = normalize(vec3((lL - lR) * bumpScale, (lD - lU) * bumpScale, 1.0));
    vec3 N = normalize(mix(surfN, waterNormal, isWater * 0.85));

    // Directional key-light relief so stone/wood/sprite surfaces catch tactile normal bevels
    float lightAmt = clamp(uLightStrength, 0.0, 1.0);
    float dynAmt = clamp(uDynamicLightStrength, 0.0, 1.2);
    if ((lightAmt > 0.01 || dynAmt > 0.01) && nonHud > 0.01) {
        vec3 keyDir = normalize(vec3(0.45 - uCameraTilt.x * 0.45, 0.72 - uCameraTilt.y * 0.35, 0.85));
        float keyNdotL = clamp(dot(N, keyDir), 0.35, 1.25);
        float reliefGain = mix(1.0, 0.86 + 0.24 * keyNdotL, max(lightAmt * 0.55, dynAmt * 0.85) * nonHud);
        col *= reliefGain;
    }

    // Real-time PPU-driven 2.5D point lights + Blinn-Phong specular reflections
    if (dynAmt > 0.01 && uLightCount > 0 && nonHud > 0.01) {
        vec3 viewDir = normalize(vec3(-uCameraTilt.x * 0.35, -uCameraTilt.y * 0.30, 1.0));
        vec3 litAccum = vec3(0.0);
        for (int i = 0; i < 6; ++i) {
            if (i >= uLightCount) break;
            vec4 posRad = uLightPosRad[i];
            vec4 colInt = uLightColInt[i];
            vec2 dxy = posRad.xy - vScreenUv;
            dxy.x *= 1.5; // GBA 3:2 aspect normalization so pools stay circular
            float dz = (posRad.z - uPlaneDepth01) * 0.28;
            float dist = sqrt(dot(dxy, dxy) + dz * dz);
            float rad = max(posRad.w * 1.25, 0.08);
            if (dist < rad) {
                float normD = dist / rad;
                float atten = pow(1.0 - normD, 1.75) * colInt.w;
                vec3 L = normalize(vec3(dxy.x, dxy.y, max(0.18, 0.28 - dz)));
                float ndotl = max(dot(N, L), 0.16);
                vec3 H = normalize(L + viewDir);
                float specPow = mix(12.0, 26.0, isWater);
                float specMul = mix(0.16, 0.45, isWater);
                float spec = pow(max(dot(N, H), 0.0), specPow) * specMul;
                litAccum += colInt.rgb * atten * (ndotl * 0.44 + spec);
            }
        }
        col = col + col * litAccum * dynAmt * 1.15 + litAccum * dynAmt * 0.08 * nonHud;
    }

    // Apply water Fresnel reflection and animated lava thermal pulse
    if (waterSparkle > 0.001) {
        vec3 skyTint = vec3(0.76, 0.90, 1.0);
        col += skyTint * waterSparkle;
    }
    if (isEmissive > 0.02) {
        float pulse = 0.85 + 0.15 * sin(uTime * 3.8 + vScreenUv.x * 12.0 + vScreenUv.y * 9.0);
        col += col * (0.28 * pulse * max(uWaterStrength, dynAmt) * isEmissive);
    }

    // Subtle aerial perspective haze on deep background layers + warm rim lift on focal plane
    float farFactor = clamp(1.0 - uPlaneDepth01, 0.0, 1.0) * nonHud;
    float mistMix = farFactor * lightAmt * 0.14;
    vec3 skyMist = mix(vec3(0.54, 0.67, 0.90), vec3(0.72, 0.78, 0.92), clamp(vScreenUv.y, 0.0, 1.0));
    col = mix(col, skyMist, mistMix);

    float directionalBias = clamp(0.5 + 0.35 * (vScreenUv.x - 0.5 - uCameraTilt.x * 0.4) + 0.25 * (vScreenUv.y - 0.5), 0.0, 1.0);
    float rimLift = (1.0 - farFactor * 0.5) * nonHud * lightAmt * 0.045 * directionalBias;
    col = clamp(col + vec3(rimLift, rimLift * 0.92, rimLift * 0.75), 0.0, 1.0);

    fragColor = vec4(col, texel.a);
    fragDepthMeta = vec4(clamp(uPlaneCoc, 0.0, 1.0), clamp(uPlaneDepth01, 0.0, 1.0), uIsHud, texel.a);
}
