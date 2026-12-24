#version 330

// Half of a dual Kawase blur: every step halves the size.

uniform sampler2D InSampler;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 px = 0.5 / vec2(textureSize(InSampler, 0)) * 2.0;
    vec3 c = texture(InSampler, texCoord).rgb * 4.0;
    c += texture(InSampler, texCoord + vec2(-px.x, -px.y)).rgb;
    c += texture(InSampler, texCoord + vec2(px.x, -px.y)).rgb;
    c += texture(InSampler, texCoord + vec2(-px.x, px.y)).rgb;
    c += texture(InSampler, texCoord + vec2(px.x, px.y)).rgb;
    fragColor = vec4(c / 8.0, 1.0);
}
