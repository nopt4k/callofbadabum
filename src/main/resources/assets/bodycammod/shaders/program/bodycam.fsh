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
    centered *= 0.90;
    return centered * 0.5 + 0.5;
}

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
}

void main() {
    vec2 uv = fisheyeUV(texCoord, Distortion);

    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) {
        fragColor = vec4(0.015, 0.015, 0.018, 1.0);
        return;
    }

    vec2 dir = uv - 0.5;
    float dist = length(dir);
    vec2 caOffset = dir * Chromatic * dist * 2.4;

    float r = texture(DiffuseSampler, uv + caOffset).r;
    float g = texture(DiffuseSampler, uv).g;
    float b = texture(DiffuseSampler, uv - caOffset).b;
    vec3 col = vec3(r, g, b);

    // Authentic Bodycam optical contrast & cool police-cam color grade
    float luma = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(vec3(luma), col, 0.86);
    col = (col - 0.5) * 1.11 + 0.5;
    col *= vec3(0.97, 0.99, 1.03);

    // Digital CMOS sensor grain
    float grain = (hash(uv * 512.0 + fract(Time * 23.7)) - 0.5) * GrainAmount;
    col += grain;

    // Subtle micro-scanlines
    col -= sin(uv.y * 680.0) * 0.006;

    // Lens corner vignette
    float vig = smoothstep(0.96, 0.28, dist * (1.0 + Vignette));
    col *= mix(1.0 - Vignette, 1.0, vig);

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
