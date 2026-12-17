#version 150

// Tinkers' Cataclysm optional resource pack: keep Cataclysm's glowing sigil vivid by removing distance fog.
uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0);
    fragColor = color * vertexColor * ColorModulator;
}
