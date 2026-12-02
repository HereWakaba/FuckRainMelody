float eotHash(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}
float eotNoise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(eotHash(i), eotHash(i + vec2(1.0, 0.0)), f.x),
               mix(eotHash(i + vec2(0.0, 1.0)), eotHash(i + vec2(1.0)), f.x), f.y);
}
float eotFbm(vec2 p) {
    float value = 0.0, weight = 0.5;
    mat2 turn = mat2(0.8, -0.6, 0.6, 0.8);
    for (int i = 0; i < 4; ++i) {
        value += weight * eotNoise(p);
        p = turn * p * 2.03 + vec2(7.31, 3.17);
        weight *= 0.5;
    }
    return value;
}
vec3 eotPalette(float phase) {
    return 0.58 + 0.42 * cos(6.2831853 * (vec3(0.02, 0.35, 0.68) + phase));
}
float eotStar(vec2 p, float seed, float time) {
    vec2 cell = floor(p), local = fract(p) - 0.5;
    float h = eotHash(cell + seed);
    vec2 offset = vec2(eotHash(cell + seed + 13.0), eotHash(cell + seed + 27.0)) - 0.5;
    local -= offset * 0.7;
    float core = exp(-dot(local, local) * 1600.0);
    float crossGlow = exp(-abs(local.x) * 110.0 - abs(local.y) * 18.0)
                    + exp(-abs(local.y) * 110.0 - abs(local.x) * 18.0);
    float blink = 0.45 + 0.55 * pow(0.5 + 0.5 * sin(time * (2.0 + h * 5.0) + h * 90.0), 3.0);
    return (core + crossGlow * 0.15) * step(0.73, h) * blink;
}
