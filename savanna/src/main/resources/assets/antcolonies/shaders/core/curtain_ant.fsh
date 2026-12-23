#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec3 vertexColor;
in vec4 lightMapColor;
in float shine;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0);
    if (color.a < 0.1) {
        discard;
    }
    color.rgb = mix(color.rgb * vertexColor, vec3(0.86, 0.88, 0.93), shine) * lightMapColor.rgb;
    fragColor = linear_fog(vec4(color.rgb, 1.0), vertexDistance, FogStart, FogEnd, FogColor);
}
