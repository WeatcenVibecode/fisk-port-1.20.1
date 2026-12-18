#version 120

varying vec2 texCoord;
varying vec4 color;

uniform float time;
uniform float ar;
uniform float size;

const vec2 s = vec2(1, 1.7320508);
const float pi = 3.14159;

float hex(in vec2 p) {
    p = abs(p);
    return max(dot(p, s * .5), p.x); // Hexagon.
}

vec4 getHex(vec2 p) {
    vec4 hC = floor(vec4(p, p - vec2(.5, 1)) / s.xyxy) + .5;
    vec4 h = vec4(p - hC.xy * s, p - (hC.zw + .5) * s);
    return dot(h.xy, h.xy) < dot(h.zw, h.zw) ? vec4(h.xy, hC.xy) : vec4(h.zw, hC.zw + vec2(.5, 1));
}

void main(void) {
    vec2 uv0 = texCoord.xy - 0.5;
    vec2 uv = vec2(uv0.x * ar, uv0.y);
    
    uv0.x = -(cos(pi * uv0.x) - 1.) / 2.;
    float border = 1. * (sqrt(dot(uv0, uv0) * 4.));
    border = smoothstep(0.4, 1., border);
    
    uv *= size;
    //uv.x += smoothstep(0.3, 1.8, cos(2.0 * uv.y + time * 3.0)) * 0.08;
    uv.x += time / 4.0;
    uv.y += time / 8.0;
    
    vec4 hex_uv = getHex(uv);
    float iso = hex(hex_uv.xy);
    
    float a = 1.;
    float grid = smoothstep(.43, .53, iso);
    float grid2 = smoothstep(.49, .5, iso);
    float ripple = max(sin((uv.y + time) * 6.0), 0.0);
    
    a += grid + grid2;
    a -= smoothstep(.55, .1, iso) * 0.5;
    a += ripple * 0.075;
    a *= (1. - border) * color.a;

    gl_FragColor = vec4(color.rgb + grid2 * (1. - 0.6 * ripple) + grid * 0.8, a);
}
