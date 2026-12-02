#version 150
#moj_import <fuckrainmelody:eot_noise.glsl>
uniform float Time;
uniform float Seed;
uniform float Age;
uniform float Opacity;
in vec2 texCoord;
in vec4 vertexColor;
out vec4 fragColor;
void main() {
    float crossSection = abs(texCoord.x * 2.0 - 1.0);
    float feather = 1.0 - smoothstep(0.48, 1.0, crossSection);
    float core = exp(-crossSection * crossSection * 100.0);
    vec2 p = vec2(texCoord.x * 3.5, texCoord.y * 55.0);
    p += vec2(Seed * 0.73, Seed * 1.19 - Time * 0.9);
    float cloud = eotFbm(p * 1.8 + vec2(Time * 0.13, 0.0));
    float stars = eotStar(p * 2.3, Seed, Time);
    vec3 nebula = mix(vec3(0.045, 0.025, 0.16), eotPalette(cloud * 0.8 + Seed * 0.017 + Time * 0.07), cloud * 0.85);
    vec3 chromaCore = eotPalette(texCoord.y * 0.35 + Seed * 0.001 + Time * 0.14);
    vec3 rgb = nebula + chromaCore * core * 0.8 + vec3(0.69, 0.86, 1.0) * stars * 1.4;
    float tremor = 0.88 + 0.12 * sin(Age * 76.0 + Seed + texCoord.y * 30.0 + vertexColor.r * 11.0);
    float alpha = feather * (0.35 + 0.52 * core + cloud * 0.28 + stars * 0.2) * Opacity * tremor;
    if (alpha < 0.003) discard;
    fragColor = vec4(rgb, clamp(alpha, 0.0, 0.95));
}
