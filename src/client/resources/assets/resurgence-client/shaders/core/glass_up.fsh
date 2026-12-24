#version 330

// The other half: every step doubles the size again and keeps it smooth.

uniform sampler2D InSampler;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 px = 0.5 / vec2(textureSize(InSampler, 0));
    vec3 c = texture(InSampler, texCoord + vec2(-px.x * 2.0, 0.0)).rgb;
    c += texture(InSampler, texCoord + vec2(px.x * 2.0, 0.0)).rgb;
    c += texture(InSampler, texCoord + vec2(0.0, -px.y * 2.0)).rgb;
    c += texture(InSampler, texCoord + vec2(0.0, px.y * 2.0)).rgb;
    c += texture(InSampler, texCoord + vec2(-px.x, px.y)).rgb * 2.0;
    c += texture(InSampler, texCoord + vec2(px.x, px.y)).rgb * 2.0;
    c += texture(InSampler, texCoord + vec2(px.x, -px.y)).rgb * 2.0;
    c += texture(InSampler, texCoord + vec2(-px.x, -px.y)).rgb * 2.0;
    fragColor = vec4(c / 12.0, 1.0);
}
