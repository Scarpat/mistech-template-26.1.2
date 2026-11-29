#version 330

#moj_import <minecraft:globals.glsl>

// Visão (Mistech): cores girando em ondas pela tela, separação leve de vermelho/azul e a imagem ondulando devagar.

uniform sampler2D InSampler;

in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform VisionConfig {
    float Intensity;
};

out vec4 fragColor;

vec3 hueShift(vec3 c, float a) {
    const vec3 k = vec3(0.57735);
    float ca = cos(a);
    return c * ca + cross(k, c) * sin(a) + k * dot(k, c) * (1.0 - ca);
}

void main() {
    float t = GameTime * 1200.0; // GameTime é a fração do dia; 1200 = segundos
    vec2 uv = texCoord;
    uv.x += sin(uv.y * 11.0 + t * 1.3) * 0.0045 * Intensity;
    uv.y += cos(uv.x * 9.0 + t * 1.1) * 0.0045 * Intensity;

    vec2 split = vec2(0.0035 * Intensity * (1.0 + 0.5 * sin(t * 0.9)), 0.0);
    vec3 c = vec3(texture(InSampler, uv + split).r, texture(InSampler, uv).g, texture(InSampler, uv - split).b);

    vec3 shifted = hueShift(c, t * 0.7 + (uv.x + uv.y) * 3.0);
    float luma = dot(shifted, vec3(0.299, 0.587, 0.114));
    shifted = mix(vec3(luma), shifted, 1.7);
    fragColor = vec4(clamp(mix(c, shifted, 0.55 * Intensity), 0.0, 1.0), 1.0);
}
