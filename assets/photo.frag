precision mediump float;
varying highp vec2 q;
uniform sampler2D photo;
uniform float bright;
void main() { gl_FragColor = vec4(texture2D(photo, q).rgb * bright, 1.0); }
