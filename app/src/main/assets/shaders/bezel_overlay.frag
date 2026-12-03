#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform vec4 uViewportRect;      // (viewX, viewY, viewW, viewH) in GL bottom-left coords
uniform vec2 uSurfaceSize;       // (surfaceW, surfaceH)
uniform int uBezelStyle;         // 0=OLED Black, 1=GBA Indigo, 2=Glacier, 3=White, 4=SP Silver, 5=Famicom, 6=Micro Black, 7=CRT Frame, 8=Ambient Glow, 9=Custom PNG
uniform float uTime;
uniform vec3 uAmbientTL;
uniform vec3 uAmbientTR;
uniform vec3 uAmbientBL;
uniform vec3 uAmbientBR;
uniform int uHasCustomBezel;
uniform sampler2D uCustomBezelTex;

layout(location = 0) out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float sdRoundBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

vec3 drawHandheldShell(vec2 fragPx, vec2 vpCenter, vec2 vpHalf, float distOutside, vec3 bodyPrimary, vec3 bodySecondary, vec3 bezelGlass, vec3 ledColor, bool brushedMetal, bool famicomAccent) {
    vec2 uv = fragPx / uSurfaceSize;

    // Subtle metallic or matte molded plastic shading
    vec3 shell = mix(bodySecondary, bodyPrimary, clamp(0.25 + 0.75 * uv.y, 0.0, 1.0));
    float vignette = 1.0 - 0.18 * length((uv - 0.5) * vec2(1.2, 1.0));
    shell *= vignette;

    if (brushedMetal) {
        float streak = (hash21(vec2(floor(fragPx.y * 0.8), 1.0)) - 0.5) * 0.045;
        shell += vec3(streak);
    } else {
        float grain = (hash21(floor(fragPx * 0.75)) - 0.5) * 0.018;
        shell += vec3(grain);
    }

    // Famicom crimson-gold trim band
    if (famicomAccent) {
        float band = smoothstep(0.0, 0.02, abs(uv.x - 0.5) - 0.34);
        shell = mix(vec3(0.56, 0.09, 0.12), shell, band);
    }

    // Inner dark glass lens frame surrounding exact integer-scaled screen
    float glassThickness = max(14.0, min(uSurfaceSize.x, uSurfaceSize.y) * 0.032);
    vec2 rel = fragPx - vpCenter;
    float dGlass = sdRoundBox(rel, vpHalf + vec2(glassThickness), 10.0);
    float dInner = sdRoundBox(rel, vpHalf + vec2(2.0), 2.0);

    // Outer recessed lip around glass lens
    float lipHighlight = exp(-abs(dGlass) * 0.35) * 0.16;
    if (dGlass < 0.0) {
        vec3 glassCol = bezelGlass;
        // Subtle glossy diagonal sheen on glass border
        float sheen = smoothstep(0.18, -0.18, (uv.x - uv.y) * 0.5) * 0.045;
        glassCol += vec3(sheen);
        // Bottom-centered decorative nameplate strip inside glass bezel
        if (rel.y < -vpHalf.y && abs(rel.x) < vpHalf.x * 0.42 && abs(rel.y + vpHalf.y + glassThickness * 0.52) < glassThickness * 0.18) {
            glassCol = mix(glassCol, vec3(0.45, 0.48, 0.56), 0.35);
        }
        shell = glassCol;
    } else {
        shell += vec3(lipHighlight);
    }

    // Subtle crisp 1px inner border separating bezel from pixel-perfect screen
    float innerRim = smoothstep(2.5, 0.0, abs(dInner));
    shell = mix(shell, vec3(0.04, 0.045, 0.055), innerRim);

    // Power LED indicator on left side of bezel if margin permits
    float leftMargin = uViewportRect.x;
    if (leftMargin > 36.0) {
        vec2 ledPos = vec2(uViewportRect.x - glassThickness * 0.62, vpCenter.y + vpHalf.y * 0.48);
        float dLed = length(fragPx - ledPos);
        float pulse = 0.88 + 0.12 * sin(uTime * 2.5);
        float ledCore = smoothstep(4.5, 1.5, dLed);
        float ledHalo = exp(-dLed * 0.16) * 0.45;
        shell += ledColor * (ledCore * 1.15 + ledHalo) * pulse;
    }

    // Decorative speaker grille dots on bottom-right shell area if margin permits
    if (uSurfaceSize.x - (uViewportRect.x + uViewportRect.z) > 48.0) {
        vec2 spkOrigin = vec2(uViewportRect.x + uViewportRect.z + glassThickness + 18.0, vpCenter.y - vpHalf.y * 0.65);
        vec2 dp = fragPx - spkOrigin;
        if (dp.x >= -14.0 && dp.x <= 24.0 && dp.y >= -14.0 && dp.y <= 24.0) {
            vec2 cell = mod(dp + 5.0, 10.0) - 5.0;
            float hole = smoothstep(2.4, 1.4, length(cell));
            shell = mix(shell, shell * 0.25, hole * 0.8);
        }
    }

    // Soft ambient shadow cast onto inner edge of glass
    float innerShadow = smoothstep(10.0, 0.0, distOutside) * 0.35;
    shell *= (1.0 - innerShadow * 0.35);
    return clamp(shell, 0.0, 1.0);
}

void main() {
    vec2 fragPx = gl_FragCoord.xy;
    vec2 vpMin = uViewportRect.xy;
    vec2 vpMax = uViewportRect.xy + uViewportRect.zw;

    // STRICT PIXEL-PERFECT GUARD: Never touch any pixel inside the integer-scaled game viewport
    if (fragPx.x >= vpMin.x && fragPx.x < vpMax.x && fragPx.y >= vpMin.y && fragPx.y < vpMax.y) {
        discard;
    }

    if (uBezelStyle == 0) {
        // Pure OLED black
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }

    if (uBezelStyle == 9 && uHasCustomBezel == 1) {
        vec2 customUv = vec2(fragPx.x / uSurfaceSize.x, 1.0 - (fragPx.y / uSurfaceSize.y));
        vec4 texCol = texture(uCustomBezelTex, customUv);
        fragColor = vec4(texCol.rgb, 1.0);
        return;
    }

    vec2 vpCenter = vpMin + uViewportRect.zw * 0.5;
    vec2 vpHalf = uViewportRect.zw * 0.5;
    vec2 outsideVec = max(max(vpMin - fragPx, fragPx - vpMax), vec2(0.0));
    float distOutside = length(outsideVec);

    if (uBezelStyle == 8) {
        // Real-time Ambilight / edge-sampled glow bezel
        vec2 uv = fragPx / uSurfaceSize;
        vec3 topMix = mix(uAmbientTL, uAmbientTR, uv.x);
        vec3 botMix = mix(uAmbientBL, uAmbientBR, uv.x);
        vec3 amb = mix(botMix, topMix, uv.y);
        float glowFalloff = exp(-distOutside / max(60.0, min(uSurfaceSize.x, uSurfaceSize.y) * 0.28));
        float breath = 0.88 + 0.12 * sin(uTime * 1.4);
        vec3 col = amb * (0.25 + 0.85 * glowFalloff) * breath;
        float rim = exp(-distOutside * 0.3) * 0.08;
        fragColor = vec4(clamp(col + vec3(rim), 0.0, 1.0), 1.0);
        return;
    }

    if (uBezelStyle == 7) {
        // CRT dark cabinet frame
        vec3 col = drawHandheldShell(
            fragPx, vpCenter, vpHalf, distOutside,
            vec3(0.11, 0.115, 0.13),
            vec3(0.06, 0.065, 0.075),
            vec3(0.03, 0.032, 0.038),
            vec3(1.0, 0.25, 0.15),
            false, false
        );
        fragColor = vec4(col, 1.0);
        return;
    }

    // Handheld Styles 1..6
    vec3 p1 = vec3(0.28, 0.24, 0.62);
    vec3 p2 = vec3(0.18, 0.15, 0.45);
    vec3 glass = vec3(0.06, 0.065, 0.085);
    vec3 led = vec3(0.18, 1.0, 0.42);
    bool brushed = false;
    bool famicom = false;

    if (uBezelStyle == 2) {
        // Glacier Translucent Ice Blue
        p1 = vec3(0.46, 0.62, 0.78);
        p2 = vec3(0.28, 0.42, 0.58);
        glass = vec3(0.09, 0.12, 0.16);
    } else if (uBezelStyle == 3) {
        // GBA Classic Arctic White
        p1 = vec3(0.84, 0.85, 0.87);
        p2 = vec3(0.68, 0.70, 0.74);
        glass = vec3(0.11, 0.115, 0.13);
    } else if (uBezelStyle == 4) {
        // GBA SP Platinum Silver
        p1 = vec3(0.62, 0.64, 0.68);
        p2 = vec3(0.40, 0.42, 0.46);
        glass = vec3(0.05, 0.055, 0.065);
        brushed = true;
    } else if (uBezelStyle == 5) {
        // GBA SP Famicom Edition
        p1 = vec3(0.86, 0.82, 0.72);
        p2 = vec3(0.65, 0.60, 0.50);
        glass = vec3(0.12, 0.06, 0.06);
        brushed = true;
        famicom = true;
    } else if (uBezelStyle == 6) {
        // GB Micro Classic Black Aluminum
        p1 = vec3(0.18, 0.19, 0.21);
        p2 = vec3(0.09, 0.095, 0.11);
        glass = vec3(0.03, 0.03, 0.035);
        brushed = true;
        led = vec3(0.25, 0.72, 1.0);
    } else if (uBezelStyle == 10) {
        // KONKR Pocket Advance - Navy Blue
        p1 = vec3(0.14, 0.22, 0.44);
        p2 = vec3(0.07, 0.12, 0.27);
        glass = vec3(0.045, 0.05, 0.07);
    } else if (uBezelStyle == 11) {
        // KONKR Pocket Advance - Coral Orange
        p1 = vec3(0.92, 0.42, 0.26);
        p2 = vec3(0.72, 0.26, 0.14);
        glass = vec3(0.08, 0.06, 0.065);
    } else if (uBezelStyle == 12) {
        // KONKR Pocket Advance - Retro Gray
        p1 = vec3(0.72, 0.71, 0.68);
        p2 = vec3(0.56, 0.55, 0.52);
        glass = vec3(0.14, 0.14, 0.155);
        famicom = true;
    } else if (uBezelStyle == 13) {
        // KONKR Pocket Advance - Peach Pink
        p1 = vec3(0.94, 0.66, 0.72);
        p2 = vec3(0.78, 0.46, 0.54);
        glass = vec3(0.10, 0.07, 0.08);
    } else if (uBezelStyle == 14) {
        // KONKR Pocket Advance - Clear Translucent Black
        p1 = vec3(0.16, 0.17, 0.20);
        p2 = vec3(0.07, 0.075, 0.09);
        glass = vec3(0.025, 0.028, 0.035);
        led = vec3(0.15, 0.85, 0.95);
    }

    vec3 shell = drawHandheldShell(fragPx, vpCenter, vpHalf, distOutside, p1, p2, glass, led, brushed, famicom);
    fragColor = vec4(shell, 1.0);
}
