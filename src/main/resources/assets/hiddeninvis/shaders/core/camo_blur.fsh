#version 150

// Horizontal half of a separable Gaussian. The composite applies the vertical half while it samples
// the scene, so the soft silhouette costs two small draws rather than a full multi-pass blur chain.

uniform sampler2D MaskSampler;
uniform vec2 ScreenSize;
uniform float CamoSoftness;

in vec2 vUv;
out vec4 fragColor;

void main() {
    float step = CamoSoftness * 0.225 / ScreenSize.x;
    float alpha = texture(MaskSampler, vUv).a * 0.227028;
    alpha += texture(MaskSampler, vUv + vec2(step, 0.0)).a * 0.194621;
    alpha += texture(MaskSampler, vUv - vec2(step, 0.0)).a * 0.194621;
    alpha += texture(MaskSampler, vUv + vec2(step * 2.0, 0.0)).a * 0.121621;
    alpha += texture(MaskSampler, vUv - vec2(step * 2.0, 0.0)).a * 0.121621;
    alpha += texture(MaskSampler, vUv + vec2(step * 3.0, 0.0)).a * 0.054054;
    alpha += texture(MaskSampler, vUv - vec2(step * 3.0, 0.0)).a * 0.054054;
    alpha += texture(MaskSampler, vUv + vec2(step * 4.0, 0.0)).a * 0.016216;
    alpha += texture(MaskSampler, vUv - vec2(step * 4.0, 0.0)).a * 0.016216;
    fragColor = vec4(alpha, alpha, alpha, alpha);
}
