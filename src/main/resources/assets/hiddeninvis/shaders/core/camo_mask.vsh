#version 150

in vec3 Position;

void main() {
    // Captured positions are already in clip space.
    gl_Position = vec4(Position, 1.0);
}
