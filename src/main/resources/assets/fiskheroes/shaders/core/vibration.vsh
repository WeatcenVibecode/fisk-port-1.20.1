#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform float GameTime;

out vec2 texCoord0;
out vec4 vertexColor;
out vec3 viewNormal;

void main() {
    float jitter = sin(GameTime * 24000.0 + Position.y * 18.0) * 0.015;
    vec3 displaced = Position + Normal * jitter;
    gl_Position = ProjMat * ModelViewMat * vec4(displaced, 1.0);
    texCoord0 = UV0;
    vertexColor = Color;
    viewNormal = normalize(mat3(ModelViewMat) * Normal);
}
