attribute vec3 p;
uniform float t, size;
varying float a;
void main() {
    float turn = t / 6.2832;
    float x = fract(p.x + turn * floor(1.0 + p.z * 4.0));
    float y = 0.45 * (p.y - 0.5) + 0.20 * sin(x * 3.9 + t * 14.0) - 0.12 + 0.04 * sin(t * floor(20.0 + p.z * 30.0) + p.x * 40.0);
    a = (0.5 + 0.5 * sin(t * floor(60.0 + p.y * 120.0) + p.x * 90.0)) * smoothstep(0.0, 0.06, x) * smoothstep(1.0, 0.94, x);
    gl_Position = vec4(x * 2.0 - 1.0, y, 0.0, 1.0);
    gl_PointSize = size * (0.5 + p.z);
}
