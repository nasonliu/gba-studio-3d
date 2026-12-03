#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D uTexture;
uniform vec2 uSourceSize;
uniform vec2 uOutputSize;
uniform int uColorCorrection;

layout(location = 0) out vec4 fragColor;

float df(vec3 a, vec3 b) {
    vec3 d = abs(a - b);
    return dot(d, vec3(0.299, 0.587, 0.114));
}

bool eq(vec3 a, vec3 b) {
    return df(a, b) < 0.09;
}

vec3 applyGbaColor(vec3 c, int mode) {
    if (mode == 1) {
        vec3 lin = pow(clamp(c, 0.0, 1.0), vec3(2.8));
        mat3 m = mat3(0.85, 0.08, 0.03, 0.09, 0.78, 0.14, 0.06, 0.14, 0.83);
        return pow(clamp(m * lin, 0.0, 1.0), vec3(1.0 / 2.2));
    } else if (mode == 2) {
        vec3 lin = pow(clamp(c, 0.0, 1.0), vec3(2.35));
        mat3 m = mat3(0.94, 0.03, 0.01, 0.03, 0.93, 0.04, 0.03, 0.04, 0.95);
        return pow(clamp(m * lin, 0.0, 1.0), vec3(1.0 / 2.2));
    }
    return c;
}

void main() {
    vec2 pos = vTexCoord * uSourceSize;
    vec2 fp = fract(pos);
    vec2 px = (floor(pos) + 0.5) / uSourceSize;
    vec2 dx = vec2(1.0 / uSourceSize.x, 0.0);
    vec2 dy = vec2(0.0, 1.0 / uSourceSize.y);

    vec3 E = texture(uTexture, px).rgb;
    vec3 B = texture(uTexture, clamp(px - dy, 0.0, 1.0)).rgb;
    vec3 D = texture(uTexture, clamp(px - dx, 0.0, 1.0)).rgb;
    vec3 F = texture(uTexture, clamp(px + dx, 0.0, 1.0)).rgb;
    vec3 H = texture(uTexture, clamp(px + dy, 0.0, 1.0)).rgb;

    vec3 outCol = E;
    // Quadrant-aware diagonal smoothing (xBR-Lite)
    if (fp.x < 0.5 && fp.y < 0.5) {
        if (eq(B, D) && !eq(B, F) && !eq(D, H) && (fp.x + fp.y) < 0.5) {
            outCol = mix(E, 0.5 * (B + D), smoothstep(0.5, 0.35, fp.x + fp.y));
        }
    } else if (fp.x >= 0.5 && fp.y < 0.5) {
        if (eq(B, F) && !eq(B, D) && !eq(F, H) && ((1.0 - fp.x) + fp.y) < 0.5) {
            outCol = mix(E, 0.5 * (B + F), smoothstep(0.5, 0.35, (1.0 - fp.x) + fp.y));
        }
    } else if (fp.x < 0.5 && fp.y >= 0.5) {
        if (eq(H, D) && !eq(H, F) && !eq(D, B) && (fp.x + (1.0 - fp.y)) < 0.5) {
            outCol = mix(E, 0.5 * (H + D), smoothstep(0.5, 0.35, fp.x + (1.0 - fp.y)));
        }
    } else {
        if (eq(H, F) && !eq(H, D) && !eq(F, B) && ((1.0 - fp.x) + (1.0 - fp.y)) < 0.5) {
            outCol = mix(E, 0.5 * (H + F), smoothstep(0.5, 0.35, (1.0 - fp.x) + (1.0 - fp.y)));
        }
    }

    fragColor = vec4(applyGbaColor(outCol, uColorCorrection), 1.0);
}
