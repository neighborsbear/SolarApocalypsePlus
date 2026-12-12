package com.neighborsbear.solarapocalypseplus.world.block.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** 엔딩 장치 블록 엔티티(좌표 장치·태양 집열기)가 블록(EndingDeviceBlock)에 내주는 동작. */
public interface EndingDevice {
    /** 서버 틱마다 불린다. */
    void tickServer();

    /** 오른쪽 클릭 (서버에서만). */
    InteractionResult use(Player player, InteractionHand hand);

    /** 블록이 부서질 때 안에 든 아이템을 떨어뜨린다. */
    void dropContents();

    /** 지금 상태 문구 (서버에서만). 액션바에 보여 준다. */
    Component statusText();

    /** Jade에 보여 줄 짧은 상태 (진행 %, 측정됨, 가득 참 등). 보여 줄 것이 없으면 null. */
    @Nullable
    Component shortStatus();
}
