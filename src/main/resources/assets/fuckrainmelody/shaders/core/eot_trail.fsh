#version 150

uniform float Time;
in vec2 bladeUV;
in float lifetime;
out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

void main() {
    float u = clamp(bladeUV.x, 0.0, 1.0);
    float edge = smoothstep(0.0, 0.07, u) * (1.0 - smoothstep(0.94, 1.0, u));
    // A stable chromatic core with subtle travelling filaments, not a flashing noise mask.
    float core = exp(-pow((u - 0.65) * 4.3, 2.0));
    float flow = 0.5 + 0.5 * sin(u * 42.0 - bladeUV.y * 27.0 + Time * 9.0);
    vec3 band = mix(vec3(0.12, 0.30, 0.95), vec3(0.70, 0.22, 1.0), smoothstep(0.05, 0.88, u));
    band = mix(band, vec3(0.57, 0.93, 1.0), core * 0.72);
    vec2 cell = vec2(u * 73.0, bladeUV.y * 89.0);
    float seed = hash(floor(cell));
    vec2 offset = fract(cell) - vec2(0.5);
    float star = (1.0 - smoothstep(0.0, 0.055, dot(offset, offset))) * step(0.966, seed);
    float mist = 0.025 * (0.7 + 0.3 * sin(u * 91.0 + bladeUV.y * 43.0));
    float alpha = lifetime * edge * (0.10 + core * 0.39 + flow * 0.035 + mist + star * 0.16);
    if (alpha < 0.002) discard;
    fragColor = vec4(band + vec3(star * 0.27), alpha);
}
