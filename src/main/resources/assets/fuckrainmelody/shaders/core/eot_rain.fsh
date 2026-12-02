#version 150
#moj_import <fuckrainmelody:eot_noise.glsl>
uniform float Time;
uniform float Amount;
in vec2 texCoord;
in vec4 vertexColor;
out vec4 fragColor;
void main() {
    float across = abs(texCoord.x * 2.0 - 1.0);
    float feather = 1.0 - smoothstep(0.18, 1.0, across);
    float tail = (1.0 - smoothstep(0.12, 1.0, texCoord.y)) * smoothstep(0.0, 0.08, texCoord.y);
    float pulse = 0.65 + 0.35 * sin(Time * 5.0 + vertexColor.r * 51.0 + texCoord.y * 8.0);
    vec3 hue = eotPalette(vertexColor.r + Time * 0.06 - texCoord.y * 0.17);
    hue = mix(hue, vec3(0.78, 0.91, 1.0), exp(-across * 14.0) * 0.42);
    float alpha = feather * tail * pulse * vertexColor.a * clamp(Amount, 0.0, 1.0) * 0.64;
    if (alpha < 0.003) discard;
    fragColor = vec4(hue, alpha);
}
