#version 150

// The hidden player's geometry, drawn after the world with the finished frame sampled at a warped
// position. The warp is strong in the middle of the silhouette and fades to nothing over the last
// few pixels at its outline, so the effect dissolves into the background instead of ending on a hard
// edge. Red and blue are sampled with slightly different offsets, which reads as a real lens.

uniform sampler2D ScreenSampler;

uniform vec2 ScreenSize;
uniform vec4 CamoRect;      // x0, y0, x1, y1 in framebuffer pixels, y up
uniform float CamoTime;
uniform float CamoStrength;
uniform float CamoOpacity;
uniform float CamoSoftness;

out vec4 fragColor;

// Three sines per axis: a slow bend that moves the whole patch, plus two fine ripples (~15 px on a
// 720p frame) that read as rising air. No texture lookups, no noise texture.
vec2 shimmer(vec2 uv, float t) {
    float slowY = sin(uv.y * 34.0 - t * 1.4);
    float slowX = sin(uv.x * 21.0 - t * 0.9);
    float fastA = sin(uv.y * 132.0 - t * 2.4 + uv.x * 14.0);
    float fastB = sin(uv.y * 88.0 + t * 1.7 - uv.x * 11.0 + 1.7);
    return vec2(slowX * 0.35 + fastA * 0.75,
                slowY * 0.55 + fastB * 0.80);
}

void main() {
    // Screen position in pixels (y up, same space as CamoRect) and in [0,1] for the lookups.
    vec2 pixel = gl_FragCoord.xy;
    vec2 uv = pixel / ScreenSize;

    // Soft border: 1 in the middle of the silhouette, 0 at its screen-space outline.
    float dx = min(pixel.x - CamoRect.x, CamoRect.z - pixel.x);
    float dy = min(pixel.y - CamoRect.y, CamoRect.w - pixel.y);
    float fade = smoothstep(0.0, CamoSoftness, min(dx, dy));
    if (fade <= 0.002) {
        discard;
    }

    vec2 offset = shimmer(uv, CamoTime) * CamoStrength * fade;

    // Chromatic split: red bends a little more than green, blue a little less. Just enough to read
    // as a lens without turning the silhouette into a rainbow.
    vec3 behind = vec3(
            texture(ScreenSampler, clamp(uv + offset * 1.07, vec2(0.001), vec2(0.999))).r,
            texture(ScreenSampler, clamp(uv + offset, vec2(0.001), vec2(0.999))).g,
            texture(ScreenSampler, clamp(uv + offset * 0.93, vec2(0.001), vec2(0.999))).b);

    // A faint cool sheen plus a slow glint keeps the patch readable on flat backgrounds.
    vec3 tinted = mix(behind, behind * vec3(0.97, 1.0, 1.06), 0.35);
    tinted += (0.5 + 0.5 * sin(CamoTime * 2.6 + uv.y * 173.0)) * 0.012 * vec3(0.6, 0.85, 1.0);

    fragColor = vec4(tinted, CamoOpacity * fade);
}
