#version 150

// 아지랑이: 화면 아래쪽일수록 세게 가로로 일렁인다 (깜빡임 없음).
// HazeTime 은 0~60초에서 되돌아가므로 물결 주기는 모두 60초를 나눠 떨어지게 한다 (TAU / 60 * 정수).

uniform sampler2D DiffuseSampler;

uniform float HazeTime;
uniform float Strength;

in vec2 texCoord;

out vec4 fragColor;

const float W = 6.28318530718 / 60.0;
// Strength 1 일 때 가장 큰 밀림 (화면 폭에 대한 비율)
const float MAX_OFFSET = 0.004;

void main() {
    // texCoord.y 0 = 화면 아래
    float weight = 0.3 + 0.7 * (1.0 - texCoord.y);
    float ox = 0.6 * sin(texCoord.y * 70.0 + HazeTime * W * 20.0)
             + 0.4 * sin(texCoord.y * 27.0 - HazeTime * W * 12.0);
    float oy = 0.3 * sin(texCoord.x * 40.0 + HazeTime * W * 16.0);
    vec2 coord = texCoord + vec2(ox, oy) * MAX_OFFSET * Strength * weight;
    coord = clamp(coord, vec2(0.001), vec2(0.999));
    fragColor = vec4(texture(DiffuseSampler, coord).rgb, 1.0);
}
