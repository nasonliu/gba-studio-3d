#version 300 es
precision highp float;

layout(location = 0) in vec2 aPosition;
layout(location = 1) in vec2 aTexCoord;

uniform mat4 uMvp;

out vec2 vTexCoord;
out vec2 vScreenUv;

void main() {
    vec4 clip = uMvp * vec4(aPosition, 0.0, 1.0);
    gl_Position = clip;
    vTexCoord = aTexCoord;
    vScreenUv = (clip.xy / max(clip.w, 0.0001)) * 0.5 + 0.5;
}
