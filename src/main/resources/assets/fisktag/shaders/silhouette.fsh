#version 120

varying vec2 texCoord;
varying vec4 color;

uniform sampler2D textureSampler;

void main(void) {
    gl_FragColor = color * vec4(1, 1, 1, texture2D(textureSampler, texCoord).a);
}
