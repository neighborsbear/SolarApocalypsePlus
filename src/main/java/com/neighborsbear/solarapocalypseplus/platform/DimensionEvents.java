package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.DimensionLock;
import net.minecraft.server.level.ServerLevel;
import com.neighborsbear.solarapocalypseplus.world.SapAdvancements;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 네더·엔드 차단 (설정 netherEnabled·endEnabled, 기본 닫힘). 차원문은 바닐라대로 열리지만,
 * 닫힌 차원으로 들어가려 하면 이동이 취소되고 그 차원문이 깨진다. 알림은 없다.
 */
@Mod.EventBusSubscriber(modid = SolarApocalypsePlus.MODID)
public final class DimensionEvents {

    private DimensionEvents() {
    }

    @SubscribeEvent
    public static void onTravel(EntityTravelToDimensionEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        if (DimensionLock.isClosed(level.getServer(), event.getDimension())) {
            event.setCanceled(true);
            if (DimensionLock.erasePortalAt(event.getEntity())) {
                SapAdvancements.onPortalBroken(event.getEntity());
            }
        }
    }
}
