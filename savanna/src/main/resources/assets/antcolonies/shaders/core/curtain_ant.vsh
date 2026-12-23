#version 150
#extension GL_ARB_explicit_attrib_location : require

// One ant of the driver ants' living curtain: her ready pose put in her place in the room, lit as Minecraft lights a creature,
// and the shine of her armour (docs/plans/driver-ants-game/curtain.md, "the shine": at the corners, in twentieths).

#moj_import <light.glsl>
#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;      // the way a round body looks at this corner, and how much it shines
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;
layout(location = 6) in vec3 Next;          // the same corner one frame on
layout(location = 7) in vec3 NextNormal;

uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;  // the room
uniform mat4 ProjMat;
uniform int FogShape;
uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;
uniform vec3 Eye;           // all in the room's own directions
uniform vec3 Lamp;
uniform vec4 AntPlace;      // her place, and how much light gets in to her with her own tone worked in
uniform vec4 AntTurn;
uniform float AntStep;      // how far on to the next frame

out float vertexDistance;
out vec3 vertexColor;
out vec4 lightMapColor;
out float shine;
out vec2 texCoord0;

vec3 turned(vec3 v) {
    return v + 2.0 * cross(AntTurn.xyz, cross(AntTurn.xyz, v) + AntTurn.w * v);
}

void main() {
    vec3 at = AntPlace.xyz + turned(mix(Position, Next, AntStep));
    gl_Position = ProjMat * ModelViewMat * vec4(at, 1.0);
    vertexDistance = fog_distance(at - Eye, FogShape);
    vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, turned(normalize(mix(Normal, NextNormal, AntStep))), vec4(1.0)).rgb * AntPlace.w;
    lightMapColor = texelFetch(Sampler2, UV2 / 16, 0);

    vec3 round = turned(normalize(Color.xyz - 0.50196)), eye = normalize(Eye - at), lamp = normalize(Lamp - at), up = normalize(vec3(0.0, 1.0, 0.35));
    float s = pow(max(0.0, dot(round, normalize(lamp + eye))), 22.0) + 0.6 * pow(max(0.0, dot(round, normalize(up + eye))), 14.0)
            + 0.16 * pow(1.0 - abs(dot(round, eye)), 3.0);
    shine = floor(clamp(s * 0.62 * Color.a * mix(0.05, 1.0, clamp((AntPlace.w - 0.2) / 0.8, 0.0, 1.0)), 0.0, 0.62) * 20.0 + 0.5) / 20.0;
    texCoord0 = UV0;
}
