#version 150

// Final optical-camouflage composite.
//
// The horizontally pre-blurred silhouette is blurred vertically here. The resulting true,
// shape-aware coverage controls both opacity and displacement, so the effect follows the model and
// dissolves smoothly outside its outline. There is deliberately no tint, rim highlight or chromatic
// fringe: on a flat background the player disappears completely instead of becoming a coloured patch.

uniform sampler2D ScreenSampler;
uniform sampler2D MaskSampler;

uniform vec2 ScreenSize;
uniform float CamoTime;
uniform float CamoStrength;
uniform float CamoOpacity;
uniform float CamoSoftness;

in vec2 vUv;
out vec4 fragColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float valueNoise(vec2 p) {
    vec2 cell = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash12(cell);
    float b = hash12(cell + vec2(1.0, 0.0));
    float c = hash12(cell + vec2(0.0, 1.0));
    float d = hash12(cell + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

// Two independent, non-periodic fields, each with a broad and a fine octave. The coordinates move
// upwards over time; no sine-wave zigzag and no repeating "wavy cardboard" outline.
vec2 flowingNoise(vec2 pixel) {
    float flow = CamoTime * 18.0;
    float nx = 0.55 * valueNoise(vec2(pixel.x / 76.0 + 3.1, (pixel.y - flow) / 76.0 + 7.7))
             + 0.30 * valueNoise(vec2(pixel.x / 27.0 + 17.3, (pixel.y - flow * 1.55) / 27.0 + 1.9))
             + 0.15 * valueNoise(vec2(pixel.x / 11.0 + 41.7, (pixel.y - flow * 2.3) / 11.0 + 9.4));
    float ny = 0.55 * valueNoise(vec2(pixel.x / 76.0 + 31.4, (pixel.y - flow) / 76.0 + 19.2))
             + 0.30 * valueNoise(vec2(pixel.x / 27.0 + 5.6, (pixel.y - flow * 1.55) / 27.0 + 27.8))
             + 0.15 * valueNoise(vec2(pixel.x / 11.0 + 12.8, (pixel.y - flow * 2.3) / 11.0 + 33.1));
    // Value noise spends most of its range near 0.5. Normalising makes the server-side strength
    // setting correspond to an actually visible displacement.
    return (vec2(nx, ny) - 0.5) * 4.4;
}

float verticalMask(vec2 uv) {
    float step = CamoSoftness * 0.225 / ScreenSize.y;
    float alpha = texture(MaskSampler, uv).a * 0.227028;
    alpha += texture(MaskSampler, uv + vec2(0.0, step)).a * 0.194621;
    alpha += texture(MaskSampler, uv - vec2(0.0, step)).a * 0.194621;
    alpha += texture(MaskSampler, uv + vec2(0.0, step * 2.0)).a * 0.121621;
    alpha += texture(MaskSampler, uv - vec2(0.0, step * 2.0)).a * 0.121621;
    alpha += texture(MaskSampler, uv + vec2(0.0, step * 3.0)).a * 0.054054;
    alpha += texture(MaskSampler, uv - vec2(0.0, step * 3.0)).a * 0.054054;
    alpha += texture(MaskSampler, uv + vec2(0.0, step * 4.0)).a * 0.016216;
    alpha += texture(MaskSampler, uv - vec2(0.0, step * 4.0)).a * 0.016216;
    return alpha;
}

void main() {
    float mask = verticalMask(vUv);
    float coverage = smoothstep(0.03, 0.97, mask) * CamoOpacity;
    if (coverage < 0.002) {
        discard;
    }

    // The centre stays calm while the silhouette's rim refracts a little more strongly. Unlike a
    // rectangular fade this remains correct around arms, legs and animated poses.
    float rim = 1.0 - smoothstep(0.20, 0.90, mask);
    float profile = 0.55 + 0.45 * rim;

    vec2 noise = flowingNoise(gl_FragCoord.xy);
    vec2 displacement = noise * (CamoStrength * ScreenSize.y * profile);
    displacement.x *= 0.70;
    vec2 uv = clamp(vUv + displacement / ScreenSize, vec2(0.001), vec2(0.999));

    vec3 behind = texture(ScreenSampler, uv).rgb;
    fragColor = vec4(behind, coverage);
}
