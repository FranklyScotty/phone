precision mediump float;
varying vec2 q;
uniform vec3 top, low;
void main() {
    vec3 c = mix(low * 0.8, top, smoothstep(0.0, 1.0, q.y));
    c += low * 0.15 * (1.0 - smoothstep(0.0, 0.9, distance(q, vec2(0.75, 0.25))));
    // A little noise, so the gradient shows no bands.
    c += (fract(sin(dot(gl_FragCoord.xy, vec2(0.129898, 0.78233))) * 437.585) - 0.5) / 160.0;
    gl_FragColor = vec4(c, 1.0);
}
