#version 150
#moj_import <fuckrainmelody:eot_noise.glsl>
uniform sampler2D Sampler0;
uniform float Time;
uniform float TileSize;
uniform float FrameSize;
uniform vec2 AtlasSize;
in vec2 texCoord;
in vec4 vertexColor;
out vec4 fragColor;
void main() {
    vec2 tilePixel = mod(texCoord * AtlasSize, TileSize);
    float padding = (TileSize - FrameSize) * 0.5;
    vec2 local = (tilePixel - padding) / FrameSize;
    bool gui = vertexColor.g > 0.5;
    bool side = vertexColor.b > 0.5;
    // GUI keeps the halo inside the original item footprint; adjacent slots stay unobscured.
    if (gui && (local.x < 0.0 || local.x > 1.0 || local.y < 0.0 || local.y > 1.0)) discard;
    float distance = (texture(Sampler0, texCoord).r * 2.0 - 1.0) * padding;
    vec2 model = vec2(local.x, 1.0 - local.y);
    // Increasing coordinates in the noise lookup move the pattern toward lower-left: the hilt.
    vec2 flow = model * 27.0 + vec2(Time * 2.0);
    float turbulence = eotFbm(flow + vec2(eotFbm(flow * 0.7), eotFbm(flow * 0.7 + 9.0)) * 3.5);
    float screenFootprint = length(fwidth(local) * FrameSize);
    float radius = gui ? min(padding - 2.0, max(8.0, screenFootprint * 0.7))
                       : 7.0 + turbulence * 14.0;
    float aa = max(0.55, fwidth(distance));
    float outside = (1.0 - smoothstep(0.2, radius, max(distance, 0.0)))
                  * smoothstep(-1.5 - aa, -0.3, distance);
    float rim = exp(-abs(distance - 0.4) * 1.3);
    float curl = pow(clamp(turbulence * 1.5, 0.0, 1.0), 2.0);
    vec3 rgb = eotPalette(model.x * 0.12 + model.y * 0.12 - Time * 0.10 + turbulence * 0.55);
    rgb = mix(rgb, vec3(0.78, 0.90, 1.0), rim * 0.38);
    float alpha = outside * (0.28 + 0.65 * curl + rim * 0.35);
    if (side) alpha = 0.48 + 0.36 * curl;
    if (alpha < 0.004) discard;
    fragColor = vec4(rgb, min(alpha, gui ? 0.76 : 0.9));
}
