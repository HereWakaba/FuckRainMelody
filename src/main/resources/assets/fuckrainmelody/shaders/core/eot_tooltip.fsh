#version 150
#moj_import <fuckrainmelody:eot_noise.glsl>
uniform float Time;
uniform vec2 PanelSize;
in vec2 texCoord;
in vec4 vertexColor;
out vec4 fragColor;
void main() {
    vec2 pixels = texCoord * PanelSize;
    float edge = min(min(pixels.x, PanelSize.x - pixels.x), min(pixels.y, PanelSize.y - pixels.y));
    float cut = min(pixels.x + pixels.y, PanelSize.x + PanelSize.y - pixels.x - pixels.y);
    if (cut < 2.0) discard;
    vec2 p = pixels / 43.0;
    float cloud = eotFbm(p + vec2(Time * 0.035, -Time * 0.025));
    float swirl = eotFbm(p * 1.7 + vec2(cloud, -cloud) * 2.5);
    float stars = eotStar(p * 4.0, 51.7, Time) * 0.32;
    vec3 nebula = mix(vec3(0.018, 0.010, 0.036), vec3(0.13, 0.045, 0.22), cloud * swirl);
    nebula += eotPalette(cloud + Time * 0.025) * swirl * 0.06 + stars * vec3(0.37, 0.51, 0.63);
    float border = 1.0 - smoothstep(0.6, 1.9, edge);
    vec3 color = mix(nebula, eotPalette((pixels.x + pixels.y) / 210.0 - Time * 0.09), border * 0.86);
    float alpha = mix(0.87, 0.94, border) * smoothstep(0.0, 0.7, edge);
    fragColor = vec4(color * vertexColor.rgb, alpha * vertexColor.a);
}
