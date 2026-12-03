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

    // AGS-101 vibrant TFT color response (or AGB-001 if explicitly overridden)
    vec3 col = raw;
    if (uColorCorrection == 1) {
        vec3 lin = pow(clamp(raw, 0.0, 1.0), vec3(2.7));
        mat3 m = mat3(0.85, 0.08, 0.03, 0.09, 0.78, 0.14, 0.06, 0.14, 0.83);
        col = pow(clamp(m * lin, 0.0, 1.0), vec3(1.0 / 2.2));
    } else {
        // Default AGS-101 punchy gamma & contrast
        col = pow(clamp(raw, 0.0, 1.0), vec3(1.08));
    }

    // Crisp bright-backlight LCD grid
    float edgeX = smoothstep(0.0, 0.09, cell.x) * (1.0 - smoothstep(0.91, 1.0, cell.x));
    float edgeY = smoothstep(0.0, 0.09, cell.y) * (1.0 - smoothstep(0.91, 1.0, cell.y));
    float grid = mix(0.78, 1.04, edgeX * edgeY);

    // Subtle backlight glow falloff near corners
    vec2 center = vTexCoord - 0.5;
    float backlight = 1.0 - 0.08 * dot(center, center);

    fragColor = vec4(clamp(col * grid * backlight, 0.0, 1.0), 1.0);
}
