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
    vec2 iPos = floor(texelPos);

    // Sharp Lanczos-like horizontal 2-tap + nearest vertical for crisp scanlines
    float fx = smoothstep(0.15, 0.85, cell.x);
    vec2 uv0 = (vec2(iPos.x - 0.5, iPos.y) + 0.5) / uSourceSize;
    vec2 uv1 = (vec2(iPos.x + 0.5, iPos.y) + 0.5) / uSourceSize;
    vec3 c0 = texture(uTexture, clamp(uv0, 0.0, 1.0)).rgb;
    vec3 c1 = texture(uTexture, clamp(uv1, 0.0, 1.0)).rgb;
    vec3 col = mix(c0, c1, fx);

    float luma = dot(col, vec3(0.299, 0.587, 0.114));
    float scanStrength = mix(0.45, 0.18, luma);
    float scan = 1.0 - scanStrength * pow(abs(cell.y - 0.5) * 2.0, 2.0);

    // Subtle RGB phosphor subpixel mask
    float sub = mod(vTexCoord.x * uOutputSize.x, 3.0);
    vec3 mask = sub < 1.0 ? vec3(1.06, 0.94, 0.94)
              : (sub < 2.0 ? vec3(0.94, 1.06, 0.94) : vec3(0.94, 0.94, 1.06));

    fragColor = vec4(clamp(col * scan * mask * 1.06, 0.0, 1.0), 1.0);
}
