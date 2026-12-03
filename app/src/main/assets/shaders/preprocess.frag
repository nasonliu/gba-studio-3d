#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D uCurrentFrame;
uniform sampler2D uPrevFrame;
uniform float uInterframeBlend;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 curr = texture(uCurrentFrame, vTexCoord);
    vec4 prev = texture(uPrevFrame, vTexCoord);
    vec3 mixed = mix(curr.rgb, prev.rgb, clamp(uInterframeBlend, 0.0, 0.65));
    fragColor = vec4(mixed, 1.0);
}
