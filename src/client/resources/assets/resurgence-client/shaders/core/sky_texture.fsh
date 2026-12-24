#version 330

// One layer of a sky from a resource pack.

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec4 c = texture(Sampler0, texCoord);
    float a = ModelOffset.x * 6.2831853;
    const vec3 K = vec3(0.57735);
    c.rgb = c.rgb * cos(a) + cross(K, c.rgb) * sin(a) + K * dot(K, c.rgb) * (1.0 - cos(a));
    c.rgb = mix(vec3(dot(c.rgb, vec3(0.299, 0.587, 0.114))), c.rgb, ModelOffset.y) * ModelOffset.z;
    fragColor = clamp(c, 0.0, 1.0) * ColorModulator;
}
