# Erzeugt Shader und Post-Effekte. Die Werte müssen zu PostEffects.java passen, der Test vergleicht sie.
import json,os,shutil
A='gs/src/main/resources/assets/gedxnkenstyles/'
for d in ('post_effect','shaders/post'):
    shutil.rmtree(A+d,ignore_errors=True); os.makedirs(A+d)
HEAD='''#version 330

uniform sampler2D InSampler;

in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

'''
OUT='''layout(std140) uniform OutlineConfig {
    float Thickness;
    float Glow;
    float Fill;
    float Reach;
    float Strength;
    float Softness;
};

out vec4 fragColor;

'''
open(A+'shaders/post/outline_across.fsh','w').write(HEAD+OUT+'''// Sucht in der Zeile den nächsten gefüllten Pixel. Alpha merkt sich den Abstand: 1 heißt genau hier.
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
''')
open(A+'shaders/post/outline_down.fsh','w').write(HEAD+OUT+'''// Verbindet die Zeilen zum echten Abstand und zeichnet daraus Linie, Schein und Füllung.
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
''')
open(A+'shaders/post/grade.fsh','w').write(HEAD+'''layout(std140) uniform GradeConfig {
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
''')
f=lambda n,v:{"name":n,"type":"float","value":float(v)}
def p(frag,i,o,u): return {"vertex_shader":"minecraft:core/screenquad","fragment_shader":frag,"inputs":[{"sampler_name":"In","target":i}],"output":o,"uniforms":u}
def w(name,passes): json.dump({"targets":{"swap":{}},"passes":passes},open(A+'post_effect/'+name+'.json','w'),indent=1)
def outline(style,t,calm=False):
    thick=t if style!=1 else t*0.5+0.5; glow=0.8 if style==1 else 0; fill=0.3 if style==2 else 0; reach=t+1 if style!=1 else t*2+5
    strength,soft=(0.8,1.8) if calm else (1,1)
    if calm: glow*=0.3; fill*=0.6; reach=t+3
    u={"OutlineConfig":[f("Thickness",thick),f("Glow",glow),f("Fill",fill),f("Reach",reach),f("Strength",strength),f("Softness",soft)]}
    w(f'outline_{"calm_" if calm else ""}{style}_{t}',[p("gedxnkenstyles:post/outline_across","minecraft:entity_outline","swap",u),p("gedxnkenstyles:post/outline_down","swap","minecraft:entity_outline",u)])
for s in range(3):
    for t in range(1,9): outline(s,t); outline(s,t,True)
def grade(name,*v):
    w(name,[p("gedxnkenstyles:post/grade","minecraft:main","swap",{"GradeConfig":[f(n,x) for n,x in zip(("Saturation","Vibrance","Contrast","Gamma","Warmth"),v)]}),
     p("minecraft:post/blit","swap","minecraft:main",{"BlitConfig":[{"name":"ColorModulate","type":"vec4","value":[1.0,1.0,1.0,1.0]}]})])
for i,v in enumerate([(1.06,.25,1.06,1,0),(1.25,.3,1.12,1,0),(1.05,.2,1.04,1.02,.6),(1.03,.2,1.06,1,-.6),(.82,.1,1.18,.97,.15)]): grade(f'filter_{i+1}',*v)
for s in range(0,201,10): grade(f'saturation_{s}',s/100,0,1,1,0)
for c in range(80,141,5): grade(f'contrast_{c}',1,0,c/100,1,0)
