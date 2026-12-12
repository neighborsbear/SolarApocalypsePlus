package com.neighborsbear.solarapocalypseplus.platform;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraftforge.network.NetworkHooks;

/** 추가 데이터가 있는 메뉴 열기 (Forge NetworkHooks). 로더 의존이라 platform에 둔다. */
public final class MenuOpener {
    private MenuOpener() {
    }

    /** 안정화 장치 GUI: 전지 칸 수를 클라이언트에 함께 보낸다. */
    public static void openWithCount(ServerPlayer player, MenuProvider provider, int count) {
        NetworkHooks.openScreen(player, provider, buffer -> buffer.writeVarInt(count));
    }
}
