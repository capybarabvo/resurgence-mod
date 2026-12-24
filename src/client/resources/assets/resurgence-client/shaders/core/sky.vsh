#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
#ifdef PREVIEW
in vec2 UV0;       // where in the little picture, -1..1
in vec4 Color;     // hue, saturation / 2, brightness / 2
in float LineWidth; // seconds
#endif

out vec3 dir;
flat out vec4 look;  // hue 0..1, saturation, brightness, opacity
flat out vec2 clock; // seconds, shooting stars

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
#ifdef PREVIEW
    dir = vec3(UV0.x * 1.15, 0.42 - UV0.y * 0.5, -1.0);
    look = vec4(Color.r, Color.g * 2.0, Color.b * 2.0, Color.a);
    clock = vec2(LineWidth, 0.0);
#else
    dir = Position;
    look = ColorModulator;
    clock = ModelOffset.xy;
#endif
}
