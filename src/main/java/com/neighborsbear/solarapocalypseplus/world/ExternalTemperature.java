package com.neighborsbear.solarapocalypseplus.world;

import net.minecraft.world.entity.player.Player;

/**
 * 플레이어 체온을 맡는 다른 모드(TaN)와의 연결점. world/ 가 그 모드를 직접 모르도록 platform 쪽이 구현을 넣어 준다.
 * 이것을 쓰는 동안 플레이어는 이 모드의 열기 값을 쓰지 않는다: 쌓이던 열기만큼 목마름이 줄고,
 * 목마름이 0 칸이면 더위 상태이상이 생겨 일정 간격으로 오른다.
 */
public interface ExternalTemperature {
    ExternalTemperature NONE = new ExternalTemperature() {
        @Override
        public boolean drainThirst(Player player, double heatGain, double protection) {
            return true;
        }

        @Override
        public boolean thirstEmpty(Player player) {
            return true;
        }

        @Override
        public int heatStepSeconds() {
            return 10;
        }

        @Override
        public void update(Player player, int amplifier, int seconds, boolean fireExposed, boolean fullHeatArmor) {
        }
    };

    /**
     * 이 모드에서 쌓였을 열기 heatGain 만큼 목마름을 줄인다.
     * @param protection 장비 보호 정도 (0 = 장비 없음, 1 = 감소율 상한, HeatGear.protection). 보호가 클수록 열기당 목마름이 적다.
     * @return 줄인 뒤 목마름이 0 칸인가 (목마름 기능이 꺼져 있으면 true)
     */
    boolean drainThirst(Player player, double heatGain, double protection);

    /** 목마름이 0 칸인가 (목마름 기능이 꺼져 있으면 true) */
    boolean thirstEmpty(Player player);

    /** 목마름이 0 칸일 때 더위 상태이상이 한 단계 오르내리는 간격 (초) */
    int heatStepSeconds();

    /**
     * @param amplifier     더위 상태이상 증폭값 (0 = Ⅰ … 3 = Ⅳ, 없으면 -1)
     * @param seconds       지난 계산부터 흐른 초
     * @param fireExposed   이 모드가 불을 붙이는 조건에 있는가 (하늘 아래 발화, 발화선 위, 종말 END)
     * @param fullHeatArmor 내열 장비 4부위를 다 입었는가 (장비 칸 + 착용 칸)
     */
    void update(Player player, int amplifier, int seconds, boolean fireExposed, boolean fullHeatArmor);
}
