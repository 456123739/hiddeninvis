#version 150

// Optical camouflage: the body is never drawn. Every fragment samples the already rendered scene
// (a GPU copy of the frame taken right before this player is drawn) at a slightly warped screen
// position, so the background behind the player ripples like hot air.
//
// Cost: one framebuffer copy per visible camo player per frame (a single GPU blit, no read-back),
// plus two texture taps and a few sines for the pixels the body actually covers.

uniform sampler2D ScreenSampler;

uniform vec2 ScreenSize;
uniform float CamoTime;
uniform float CamoStrength;
uniform float CamoOpacity;
uniform vec3 CamoTint;

in vec4 vertexColor;
in vec3 vertexNormal;

out vec4 fragColor;

// Two octaves, both travelling upwards: fine ripples (~15 px on a 720p frame) that read inside the
// silhouette, and a slow bend that moves the outline as a whole. Nothing is fetched from a noise
// texture - these are four phase-shifted sines.
vec2 shimmer(vec2 uv, float t) {
    float slowY = sin(uv.y * 34.0 - t * 1.4);
    float slowX = sin(uv.x * 21.0 - t * 0.9);
    float fastA = sin(uv.y * 132.0 - t * 2.4 + uv.x * 14.0);
    float fastB = sin(uv.y * 88.0 + t * 1.7 - uv.x * 11.0 + 1.7);
    return vec2(slowX * 0.30 + fastA * 0.60,
                slowY * 0.50 + fastB * 0.65);
}

void main() {
    vec2 screenUv = gl_FragCoord.xy / ScreenSize;

    // Grazing angles get a stronger bend, like a refractive shell; flat-on faces stay calm.
    float rim = smoothstep(0.25, 1.0, 1.0 - abs(normalize(vertexNormal).z));

    vec2 offset = shimmer(screenUv, CamoTime) * CamoStrength * (0.75 + 0.65 * rim);

    // A second, stronger tap softens the displacement so thin background edges do not tear.
    vec2 uv1 = clamp(screenUv + offset, vec2(0.001), vec2(0.999));
    vec2 uv2 = clamp(screenUv + offset * 1.85, vec2(0.001), vec2(0.999));
    vec3 behind = texture(ScreenSampler, uv1).rgb * 0.65
                + texture(ScreenSampler, uv2).rgb * 0.35;

    // A whisper of cool tint keeps the silhouette readable on flat backgrounds, plus a slow glint.
    vec3 tinted = mix(behind, behind * CamoTint, 0.22 + 0.18 * rim);
    tinted += (0.5 + 0.5 * sin(CamoTime * 2.6 + screenUv.y * 173.0)) * 0.010 * CamoTint;

    float alpha = CamoOpacity * vertexColor.a * (0.94 + 0.06 * rim);
    fragColor = vec4(tinted, alpha);
}
