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
        // AGB-001 authentic desaturated warm matrix
        vec3 lin = pow(clamp(c, 0.0, 1.0), vec3(2.8));
        mat3 m = mat3(
            0.85, 0.08, 0.03,
            0.09, 0.78, 0.14,
            0.06, 0.14, 0.83
        );
        vec3 outLin = clamp(m * lin, 0.0, 1.0);
        return pow(outLin, vec3(1.0 / 2.2));
    } else if (mode == 2) {
        // AGS-101 vibrant backlight tuning
        vec3 lin = pow(clamp(c, 0.0, 1.0), vec3(2.35));
        mat3 m = mat3(
            0.94, 0.03, 0.01,
            0.03, 0.93, 0.04,
            0.03, 0.04, 0.95
        );
        vec3 outLin = clamp(m * lin, 0.0, 1.0);
        return pow(outLin, vec3(1.0 / 2.2));
    }
    return c;
}

void main() {
    vec2 px = (floor(vTexCoord * uSourceSize) + 0.5) / uSourceSize;
    vec3 col = texture(uTexture, px).rgb;
    fragColor = vec4(applyGbaColor(col, uColorCorrection), 1.0);
}
