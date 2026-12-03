#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D uTexture;
uniform vec2 uSourceSize;
uniform vec2 uOutputSize;
uniform int uColorCorrection;

layout(location = 0) out vec4 fragColor;

vec3 toLinear(vec3 c) {
    return pow(clamp(c, 0.0, 1.0), vec3(2.4));
}

vec3 toSrgb(vec3 c) {
    return pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2));
}

float gauss(float x, float scale) {
    return exp2(scale * x * x);
}

vec3 fetchRow(vec2 pos, float offY) {
    vec2 uv = (floor(pos) + vec2(0.5, 0.5 + offY)) / uSourceSize;
    float fx = fract(pos.x) - 0.5;
    vec2 p0 = vec2((floor(pos.x) - 0.5) / uSourceSize.x, uv.y);
    vec2 p1 = vec2((floor(pos.x) + 0.5) / uSourceSize.x, uv.y);
    vec2 p2 = vec2((floor(pos.x) + 1.5) / uSourceSize.x, uv.y);
    vec3 c0 = toLinear(texture(uTexture, clamp(p0, 0.0, 1.0)).rgb);
    vec3 c1 = toLinear(texture(uTexture, clamp(p1, 0.0, 1.0)).rgb);
    vec3 c2 = toLinear(texture(uTexture, clamp(p2, 0.0, 1.0)).rgb);
    float w0 = gauss(fx + 1.0, -3.2);
    float w1 = gauss(fx, -3.2);
    float w2 = gauss(fx - 1.0, -3.2);
    return (c0 * w0 + c1 * w1 + c2 * w2) / (w0 + w1 + w2);
}

void main() {
    vec2 pos = vTexCoord * uSourceSize;
    float dy = fract(pos.y) - 0.5;

    vec3 rowPrev = fetchRow(pos, -1.0);
    vec3 rowCurr = fetchRow(pos, 0.0);
    vec3 rowNext = fetchRow(pos, 1.0);

    float wPrev = gauss(dy + 1.0, -8.0);
    float wCurr = gauss(dy, -8.0);
    float wNext = gauss(dy - 1.0, -8.0);
    vec3 scan = rowPrev * wPrev + rowCurr * wCurr + rowNext * wNext;

    // Aperture grille / shadow mask using output screen pixels
    vec2 outPx = vTexCoord * uOutputSize;
    float maskX = mod(outPx.x, 3.0);
    vec3 mask = vec3(0.84);
    if (maskX < 1.0) {
        mask = vec3(1.16, 0.84, 0.84);
    } else if (maskX < 2.0) {
        mask = vec3(0.84, 1.16, 0.84);
    } else {
        mask = vec3(0.84, 0.84, 1.16);
    }

    vec3 outCol = scan * mask * 1.12;
    fragColor = vec4(toSrgb(outCol), 1.0);
}
