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
    vec2 scale = max(uOutputSize / uSourceSize, vec2(1.0));
    vec2 center = floor(texelPos) + 0.5;
    vec2 dist = texelPos - center;
    vec2 clamped = center + clamp(dist * scale, vec2(-0.5), vec2(0.5));
    vec2 sharpUV = clamped / uSourceSize;

    // 4-tap manual bilinear at sharpUV
    vec2 f = fract(sharpUV * uSourceSize - 0.5);
    vec2 base = (floor(sharpUV * uSourceSize - 0.5) + 0.5) / uSourceSize;
    vec2 texelStep = 1.0 / uSourceSize;
    vec3 c00 = texture(uTexture, clamp(base, 0.0, 1.0)).rgb;
    vec3 c10 = texture(uTexture, clamp(base + vec2(texelStep.x, 0.0), 0.0, 1.0)).rgb;
    vec3 c01 = texture(uTexture, clamp(base + vec2(0.0, texelStep.y), 0.0, 1.0)).rgb;
    vec3 c11 = texture(uTexture, clamp(base + texelStep, 0.0, 1.0)).rgb;
    vec3 col = mix(mix(c00, c10, f.x), mix(c01, c11, f.x), f.y);

    fragColor = vec4(applyGbaColor(col, uColorCorrection), 1.0);
}
