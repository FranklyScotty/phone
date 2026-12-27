attribute vec2 p;
varying vec2 q;
void main() { q = p * 0.5 + 0.5; gl_Position = vec4(p, 0.0, 1.0); }
