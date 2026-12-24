#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;       // position from the middle of the shape, in screen pixels
in ivec2 UV1;      // half size, in quarters of a pixel
in ivec2 UV2;      // corner radius in quarters of a pixel, and the packed tone and shadow
in vec3 Normal;    // frost, refraction, rim
in float LineWidth; // pixels per GUI pixel (in sixteenths) + opacity

out vec2 local;
out vec4 clip;
flat out vec4 tint;
flat out vec2 halfSize;
flat out float radius;
flat out vec3 tone; // darkest, brightest, shadow
flat out vec3 look;
flat out float unit;
flat out float fade;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    clip = gl_Position;
    local = UV0;
    tint = Color;
    halfSize = vec2(UV1) / 4.0;
    radius = float(UV2.x) / 4.0;
    tone = vec3(UV2.y & 31, (UV2.y >> 5) & 31, (UV2.y >> 10) & 31) / 31.0;
    look = max(Normal, 0.0);
    unit = floor(LineWidth) / 16.0;
    fade = fract(LineWidth) / 0.99;
}
