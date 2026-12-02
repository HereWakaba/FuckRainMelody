#version 150
uniform sampler2D Scene;
uniform float Charge;
uniform float ReleaseAge;
uniform float Time;
uniform vec2 Resolution;
in vec2 texCoord;
out vec4 fragColor;
void main() {
    vec2 uv = texCoord;
    float shear = 0.0;
    if (ReleaseAge >= 0.0 && ReleaseAge < 0.28) {
        float envelope = sin(clamp(ReleaseAge / 0.28, 0.0, 1.0) * 3.14159265);
        float strip = floor(uv.x * 23.0);
        shear = sin(strip * 13.19 + Time * 43.0) * envelope * 0.010;
        uv.y = clamp(uv.y + shear, 0.0, 1.0);
    }
    vec4 scene = texture(Scene, uv);
    float luminance = dot(scene.rgb, vec3(0.2126, 0.7152, 0.0722));
    float desaturation = smoothstep(0.0, 1.0, clamp(Charge, 0.0, 1.0));
    vec3 rgb = mix(scene.rgb, vec3(luminance), desaturation);
    if (abs(shear) > 0.00001) {
        float aberration = shear * 0.15 + 0.5 / max(Resolution.x, 1.0);
        rgb.r = mix(rgb.r, texture(Scene, clamp(uv + vec2(aberration, 0.0), 0.0, 1.0)).r, 0.24);
        rgb.b = mix(rgb.b, texture(Scene, clamp(uv - vec2(aberration, 0.0), 0.0, 1.0)).b, 0.24);
    }
    fragColor = vec4(rgb, scene.a);
}
