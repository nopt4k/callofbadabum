#version 150

uniform sampler2D DiffuseSampler;
uniform float Time;
uniform float Distortion;
uniform float Chromatic;
uniform float GrainAmount;
uniform float Vignette;

in vec2 texCoord;
out vec4 fragColor;

vec2 fisheyeUV(vec2 uv, float k) {
    vec2 centered = uv * 2.0 - 1.0;
    float r2 = dot(centered, centered);
    centered *= (1.0 + k * r2);
    // Zoom slightly to crop black barrel edges
    centered *= 0.88;
    return centered * 0.5 + 0.5;
}

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
}

void main() {
    vec2 uv = fisheyeUV(texCoord, Distortion);

    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) {
        fragColor = vec4(0.02, 0.02, 0.02, 1.0);
        return;
    }

    // Radial chromatic aberration (stronger near lens edges)
    vec2 dir = uv - 0.5;
    float dist = length(dir);
    vec2 caOffset = dir * Chromatic * dist * 2.5;

    float r = texture(DiffuseSampler, uv + caOffset).r;
    float g = texture(DiffuseSampler, uv).g;
    float b = texture(DiffuseSampler, uv - caOffset).b;
    vec3 col = vec3(r, g, b);

    // Bodycam gritty color grading: slight desaturation + cool shadows + crisp contrast
    float luma = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(vec3(luma), col, 0.84);
    col = (col - 0.5) * 1.12 + 0.5;
    col *= vec3(0.97, 0.99, 1.03);

    // Digital CMOS sensor grain
    float grain = (hash(uv * 512.0 + fract(Time * 17.3)) - 0.5) * GrainAmount;
    col += grain;

    // Subtle scanline micro-texture
    col -= sin(uv.y * 720.0) * 0.008;

    // Lens vignette
    float vig = smoothstep(0.95, 0.25, dist * (1.0 + Vignette));
    col *= mix(1.0 - Vignette, 1.0, vig);

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
