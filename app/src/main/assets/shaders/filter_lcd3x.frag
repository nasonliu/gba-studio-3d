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

    // Classic LCD3x: crisp 3-stripe RGB subpixels + strong horizontal darken line
    float bright = 1.0;
    int subIdx = int(floor(cell.x * 3.0));
    vec3 mask = vec3(0.75);
    if (subIdx == 0) {
        mask = vec3(1.28, 0.72, 0.72);
    } else if (subIdx == 1) {
        mask = vec3(0.72, 1.28, 0.72);
    } else {
        mask = vec3(0.72, 0.72, 1.28);
    }

    float yLine = 1.0 - 0.30 * pow(abs(cell.y - 0.5) * 2.0, 3.0);
    float xLine = 1.0 - 0.18 * pow(abs(cell.x - 0.5) * 2.0, 4.0);
    vec3 lcd3x = col * mask * yLine * xLine * bright;

    fragColor = vec4(clamp(lcd3x, 0.0, 1.0), 1.0);
}
