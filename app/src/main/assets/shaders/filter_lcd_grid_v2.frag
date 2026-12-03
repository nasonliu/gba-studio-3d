#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D uTexture;
uniform vec2 uSourceSize;
uniform vec2 uOutputSize;
uniform int uColorCorrection;

layout(location = 0) out vec4 fragColor;

vec3 applyGbaColor(vec3 c, int mode) {
    if (mode == 1) {
        vec3 lin = pow(clamp(c, 0.0, 1.0), vec3(2.8));
        mat3 m = mat3(
            0.85, 0.08, 0.03,
            0.09, 0.78, 0.14,
            0.06, 0.14, 0.83
        );
        return pow(clamp(m * lin, 0.0, 1.0), vec3(1.0 / 2.2));
    } else if (mode == 2) {
        vec3 lin = pow(clamp(c, 0.0, 1.0), vec3(2.35));
        mat3 m = mat3(
            0.94, 0.03, 0.01,
            0.03, 0.93, 0.04,
            0.03, 0.04, 0.95
        );
        return pow(clamp(m * lin, 0.0, 1.0), vec3(1.0 / 2.2));
    }
    return c;
}

void main() {
    vec2 texelPos = vTexCoord * uSourceSize;
    vec2 cell = fract(texelPos);
    vec2 px = (floor(texelPos) + 0.5) / uSourceSize;
    vec3 col = applyGbaColor(texture(uTexture, px).rgb, uColorCorrection);

    // Subtle horizontal & vertical LCD pixel gap
    float gapX = smoothstep(0.0, 0.12, cell.x) * (1.0 - smoothstep(0.88, 1.0, cell.x));
    float gapY = smoothstep(0.0, 0.12, cell.y) * (1.0 - smoothstep(0.88, 1.0, cell.y));
    float gridMask = mix(0.68, 1.04, gapX * gapY);

    // RGB vertical subpixel triad tint
    float sub = cell.x * 3.0;
    vec3 triad = vec3(
        mix(0.82, 1.18, smoothstep(0.0, 0.4, 1.0 - abs(sub - 0.5))),
        mix(0.82, 1.18, smoothstep(0.0, 0.4, 1.0 - abs(sub - 1.5))),
        mix(0.82, 1.18, smoothstep(0.0, 0.4, 1.0 - abs(sub - 2.5)))
    );

    float scale = uOutputSize.x / uSourceSize.x;
    float strength = clamp((scale - 1.5) / 2.5, 0.25, 1.0);
    vec3 finalCol = mix(col, col * triad * gridMask, strength * 0.85);
    fragColor = vec4(clamp(finalCol, 0.0, 1.0), 1.0);
}
