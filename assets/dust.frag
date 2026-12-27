precision mediump float;
varying float a;
void main() {
    float d = length(gl_PointCoord - 0.5) * 2.0;
    gl_FragColor = vec4(vec3(a * 0.55 * smoothstep(1.0, 0.0, d)), 1.0);
}
