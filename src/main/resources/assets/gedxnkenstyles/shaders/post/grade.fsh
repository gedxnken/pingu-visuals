#version 330

uniform sampler2D InSampler;

in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform GradeConfig {
    float Saturation;
    float Vibrance;
    float Contrast;
    float Gamma;
    float Warmth;
};

out vec4 fragColor;

void main() {
    vec3 color = texture(InSampler, texCoord).rgb;
    float strongest = max(color.r, max(color.g, color.b));
    float weakest = min(color.r, min(color.g, color.b));
    float luma = dot(color, vec3(0.299, 0.587, 0.114));
    // Vibrance hebt vor allem blasse Farben an, kräftige bleiben fast gleich.
    color = mix(vec3(luma), color, Saturation * (1.0 + Vibrance * (1.0 - (strongest - weakest))));
    color = (color - 0.5) * Contrast + 0.5;
    color *= vec3(1.0 + 0.10 * Warmth, 1.0 + 0.02 * Warmth, 1.0 - 0.10 * Warmth);
    fragColor = vec4(pow(clamp(color, 0.0, 1.0), vec3(1.0 / Gamma)), 1.0);
}
