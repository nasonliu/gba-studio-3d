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
    vec2 texelPos = vTexCoord * uSourceSize;
    vec2 cell = fract(texelPos);
    vec2 px = (floor(texelPos) + 0.5) / uSourceSize;
    vec3 col = applyGbaColor(texture(uTexture, px).rgb, uColorCorrection);

    // Rounded pixel dot capsule inside each native GBA pixel cell
    vec2 d = abs(cell - 0.5) * 2.0;
    float cornerDist = length(max(d - vec2(0.45), 0.0));
    float dotShape = 1.0 - smoothstep(0.28, 0.52, cornerDist);

    // Slight top-left specular highlight on each pixel dot
    float bevel = 1.05 - 0.14 * ((cell.x + (1.0 - cell.y)) * 0.5);
    vec3 shadowGap = col * 0.32;
    vec3 result = mix(shadowGap, col * bevel, dotShape);

    fragColor = vec4(clamp(result, 0.0, 1.0), 1.0);
}
