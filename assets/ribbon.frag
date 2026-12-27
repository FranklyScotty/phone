precision mediump float;
varying float light, edge;
uniform float power;
void main() {
    float a = (0.05 + 0.40 * light) * smoothstep(0.0, 0.25, edge) * power;
    gl_FragColor = vec4(vec3(a), 1.0);
}
