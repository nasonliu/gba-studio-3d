#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D uTexture;
uniform vec2 uSourceSize;
uniform vec2 uOutputSize;
uniform int uColorCorrection;

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 texelPos = vTexCoord * uSourceSize;
    vec2 cell = fract(texelPos);
    vec2 px = (floor(texelPos) + 0.5) / uSourceSize;
    vec3 raw = texture(uTexture, px).rgb;

    // AGB-001 authentic non-backlit reflective screen color matrix
    vec3 lin = pow(clamp(raw, 0.0, 1.0), vec3(2.85));
    mat3 agbMatrix = mat3(
        0.84, 0.09, 0.03,
        0.10, 0.76, 0.14,
        0.06, 0.15, 0.83
    );
    vec3 col = pow(clamp(agbMatrix * lin, 0.0, 1.0), vec3(1.0 / 2.2));
    // Warm slight reflective ambient tint
    col = mix(col, col * vec3(1.02, 1.01, 0.96), 0.5);

    // Strong crisp pixel grid characteristic of reflective AGB-001 TFT
    float gx = smoothstep(0.0, 0.14, cell.x) * (1.0 - smoothstep(0.86, 1.0, cell.x));
    float gy = smoothstep(0.0, 0.14, cell.y) * (1.0 - smoothstep(0.86, 1.0, cell.y));
    float grid = mix(0.62, 1.05, gx * gy);

    fragColor = vec4(clamp(col * grid, 0.0, 1.0), 1.0);
}
