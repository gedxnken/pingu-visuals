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

// Verbindet die Zeilen zum echten Abstand und zeichnet daraus Linie, Schein und Füllung.
void main() {
    float texel = 1.0 / InSize.y;
    float nearest = 1000.0;
    vec3 color = vec3(0.0);

    for (float i = -Reach; i <= Reach; i += 1.0) {
        vec4 line = texture(InSampler, texCoord + vec2(0.0, texel * i));

        if (line.a > 0.0) {
            float across = floor((1.0 - line.a) * (Reach + 1.0) + 0.5);
            float away = sqrt(across * across + i * i);

            if (away < nearest) {
                nearest = away;
                color = line.rgb;
            }
        }
    }

    // Kennung aus Aim.java: dieses Wesen ist anvisiert und wird gefüllt.
    ivec3 bits = ivec3(color * 255.0 + 0.5) & 7;
    bool aimed = nearest < 999.0 && bits.r == 5 && (bits.b & 6) == 2;
    float fill = aimed ? float(bits.g + 1) / 8.0 : Fill;
    bool edges = !aimed || (bits.b & 1) == 1;

    if (nearest < 0.5) {
        fragColor = vec4(color, fill);
        return;
    }

    if (!edges) {
        fragColor = vec4(0.0);
        return;
    }

    float edge = clamp((Thickness - nearest) / Softness + 0.5, 0.0, 1.0);
    float fade = clamp(1.0 - nearest / (Reach + 1.0), 0.0, 1.0);
    fragColor = vec4(color, Strength * max(edge, Glow * fade * fade));
}
