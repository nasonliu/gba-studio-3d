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
    vec2 texelPos = vTexCoord * uSourceSize;
    vec2 cell = fract(texelPos);
    vec2 px = (floor(texelPos) + 0.5) / uSourceSize;
    vec3 col = applyGbaColor(texture(uTexture, px).rgb, uColorCorrection);

    // Tailored for 4x integer scale (e.g. KONKR Pocket Advance 960x640):
    // Horizontal 4 physical pixels -> [R subpixel, G subpixel, B subpixel, dark grid line]
    int subX = int(floor(cell.x * 4.0));
    vec3 subMask = vec3(0.76);
    if (subX == 0) {
        subMask = vec3(1.24, 0.84, 0.84);
    } else if (subX == 1) {
        subMask = vec3(0.84, 1.24, 0.84);
    } else if (subX == 2) {
        subMask = vec3(0.84, 0.84, 1.24);
    } else {
        subMask = vec3(0.70, 0.72, 0.74);
    }

    // Vertical 4 physical pixels -> 3 bright rows + 1 subtle row gap
    int subY = int(floor(cell.y * 4.0));
    float rowMask = (subY == 3) ? 0.74 : 1.05;

    // Preserve crisp pixel brightness when scale < 4 (e.g., 3x boxed mode on KPA)
    float scale = uOutputSize.x / uSourceSize.x;
    float effectWeight = clamp((scale - 2.0) * 0.5, 0.45, 1.0);
    vec3 kpaLcd = col * subMask * rowMask * 1.04;
    vec3 outCol = mix(col, kpaLcd, effectWeight);

    fragColor = vec4(clamp(outCol, 0.0, 1.0), 1.0);
}
