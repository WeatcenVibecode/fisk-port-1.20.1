#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float GameTime;

in vec2 texCoord0;
in vec4 vertexColor;
in vec3 viewNormal;
in vec3 viewPos;

out vec4 fragColor;

vec2 rippleField(vec2 p, float time) {
    float d = time * 0.2;
    float x = 16.0 * (p.x + d);
    float y = 16.0 * (p.y + d);
    return vec2(cos(x - y) * cos(y), sin(x + y) * sin(y));
}

void main() {
    float time = GameTime * 1200.0;
    vec2 res = vec2(10.0, 10.0);
    vec2 r = texCoord0 / res;
    vec2 q = r + (8.0 / res.x) * (rippleField(r, time) - rippleField(r + res, time));
    q.y = 1.0 - q.y;

    vec4 tex = texture(Sampler0, q);
    float fresnel = pow(1.0 - abs(dot(normalize(viewNormal), normalize(-viewPos))), 1.5);
    vec4 color = tex * vertexColor * ColorModulator;
    color.a *= clamp(0.35 + 0.65 * fresnel, 0.0, 1.0);
    if (color.a < 0.004) {
        discard;
    }
    fragColor = color;
}
