#version 330

uniform sampler2D InSampler;

in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform OutlineConfig {
    float Thickness;
    float Glow;
    float Fill;
    float Reach;
    float Strength;
    float Softness;
};

out vec4 fragColor;

// Sucht in der Zeile den nächsten gefüllten Pixel. Alpha merkt sich den Abstand: 1 heißt genau hier.
void main() {
    float texel = 1.0 / InSize.x;
    vec4 center = texture(InSampler, texCoord);

    if (center.a > 0.0) {
        fragColor = vec4(center.rgb, 1.0);
        return;
    }

    for (float i = 1.0; i <= Reach; i += 1.0) {
        vec4 left = texture(InSampler, texCoord - vec2(texel * i, 0.0));
        vec4 right = texture(InSampler, texCoord + vec2(texel * i, 0.0));

        if (left.a > 0.0 || right.a > 0.0) {
            fragColor = vec4(left.a > 0.0 ? left.rgb : right.rgb, 1.0 - i / (Reach + 1.0));
            return;
        }
    }

    fragColor = vec4(0.0);
}
