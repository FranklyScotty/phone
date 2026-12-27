attribute vec2 p;
uniform vec2 crop;      // the part of the photo that fits the screen, centred
varying highp vec2 q;
void main() { q = vec2(p.x, -p.y) * 0.5 * crop + 0.5; gl_Position = vec4(p, 0.0, 1.0); }
