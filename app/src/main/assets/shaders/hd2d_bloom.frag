#version 300 es
precision highp float;

in vec2 vTexCoord;

uniform sampler2D uTexture;
uniform vec2 uTexelSize;
uniform int uPass;
uniform float uThreshold;

layout(location = 0) out vec4 fragColor;

vec3 extractBright(vec3 c, float thresh) {
    float lum = max(max(c.r, c.g), c.b);
    float knee = 0.28;
    float soft = clamp(lum - thresh + knee, 0.0, 2.0 * knee);
    float softTerm = (soft * soft) / max(4.0 * knee, 0.0001);
    float contrib = max(lum - thresh, softTerm) / max(lum, 0.0001);
    return c * clamp(contrib, 0.0, 2.0);
}

void main() {
    if (uPass == 0) {
        vec3 c0 = texture(uTexture, vTexCoord).rgb;
        vec3 c1 = texture(uTexture, vTexCoord + vec2(-uTexelSize.x, -uTexelSize.y)).rgb;
        vec3 c2 = texture(uTexture, vTexCoord + vec2( uTexelSize.x, -uTexelSize.y)).rgb;
        vec3 c3 = texture(uTexture, vTexCoord + vec2(-uTexelSize.x,  uTexelSize.y)).rgb;
        vec3 c4 = texture(uTexture, vTexCoord + vec2( uTexelSize.x,  uTexelSize.y)).rgb;
        vec3 avg = c0 * 0.36 + (c1 + c2 + c3 + c4) * 0.16;
        fragColor = vec4(extractBright(avg, uThreshold), 1.0);
        return;
    }

    vec2 dir = (uPass == 1) ? vec2(uTexelSize.x, 0.0) : vec2(0.0, uTexelSize.y);
    vec3 sum = texture(uTexture, vTexCoord).rgb * 0.227027;
    sum += (texture(uTexture, vTexCoord + dir * 1.85).rgb +
            texture(uTexture, vTexCoord - dir * 1.85).rgb) * 0.316216;
    sum += (texture(uTexture, vTexCoord + dir * 3.85).rgb +
            texture(uTexture, vTexCoord - dir * 3.85).rgb) * 0.070270;

    fragColor = vec4(sum, 1.0);
}
