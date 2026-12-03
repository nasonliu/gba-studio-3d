#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D uTexture;
uniform vec2 uSourceSize;
uniform vec2 uOutputSize;
uniform int uColorCorrection;

layout(location = 0) out vec4 fragColor;

vec2 warpUV(vec2 uv) {
    vec2 c = uv * 2.0 - 1.0;
    vec2 offset = abs(c.yx) / vec2(6.5, 5.5);
    c = c + c * offset * offset;
    return c * 0.5 + 0.5;
}

void main() {
    vec2 uv = warpUV(vTexCoord);
    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) {
        fragColor = vec4(0.01, 0.01, 0.015, 1.0);
        return;
    }

    vec2 texelPos = uv * uSourceSize;
    vec2 px = (floor(texelPos) + 0.5) / uSourceSize;
    // Slight horizontal phosphor blur
    vec2 dx = vec2(0.35 / uSourceSize.x, 0.0);
    vec3 col = texture(uTexture, px).rgb * 0.72
             + texture(uTexture, clamp(px - dx, 0.0, 1.0)).rgb * 0.14
             + texture(uTexture, clamp(px + dx, 0.0, 1.0)).rgb * 0.14;

    float scan = 0.72 + 0.28 * cos((fract(texelPos.y) - 0.5) * 6.2831853);
    float grille = 0.90 + 0.10 * sin(vTexCoord.x * uOutputSize.x * 2.094);

    // CRT corner vignette
    vec2 edge = uv * (1.0 - uv);
    float vig = clamp(pow(edge.x * edge.y * 22.0, 0.25), 0.35, 1.0);

    vec3 outCol = pow(clamp(col, 0.0, 1.0), vec3(1.15)) * scan * grille * vig * 1.15;
    fragColor = vec4(clamp(outCol, 0.0, 1.0), 1.0);
}
