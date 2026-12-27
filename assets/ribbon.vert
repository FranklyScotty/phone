// A sheet of cloth across the screen. p.x runs along it, p.y (-1..1) across it.
// Every speed is a whole multiple of the phase t, so the loop has no seam.
attribute vec2 p;
uniform float t, layer, span;   // span: how much of the sheet a narrow screen shows
varying float light, edge;
vec3 sheet(vec2 s) {
    float x = s.x * 6.2832 * span, o = layer * 1.7;
    float mid = 0.20 * sin(x * 0.62 + t * 14.0 + o) + 0.09 * sin(x * 1.35 - t * 23.0 + o * 2.0)
              + 0.03 * sin(x * 2.9 + t * 41.0);
    float wide = 0.15 + 0.09 * sin(x * 0.8 - t * 17.0 + o) + 0.03 * layer;
    float z = 0.30 * sin(x * 0.9 + s.y * 1.9 + t * 19.0 + o) + 0.10 * sin(x * 2.1 - s.y * 2.6 - t * 31.0);
    return vec3(s.x * 2.0 - 1.0, mid - 0.12 + s.y * wide, z);
}
void main() {
    vec3 c = sheet(p);
    vec3 n = normalize(cross(sheet(p + vec2(0.004, 0.0)) - c, sheet(p + vec2(0.0, 0.02)) - c));
    light = pow(1.0 - abs(n.z), 2.0);
    edge = 1.0 - p.y * p.y;
    gl_Position = vec4(c.xy, 0.0, 1.0);
}
