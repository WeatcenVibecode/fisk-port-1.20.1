#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float GameTime;

in vec2 texCoord0;
in vec4 vertexColor;
in vec3 viewNormal;

out vec4 fragColor;

void main() {
    float time = GameTime * 1200.0;
    vec2 phase = vec2(sin(time * 24.0 + texCoord0.y * 30.0) * 0.008, 0.0);
    vec4 tex = texture(Sampler0, texCoord0 + phase);
    vec4 color = tex * vertexColor * ColorModulator;
    if (color.a < 0.004) {
        discard;
    }
    fragColor = color;
}
