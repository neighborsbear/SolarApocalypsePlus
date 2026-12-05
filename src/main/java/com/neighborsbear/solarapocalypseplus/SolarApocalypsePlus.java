package com.neighborsbear.solarapocalypseplus;

import com.mojang.logging.LogUtils;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(SolarApocalypsePlus.MODID)
public class SolarApocalypsePlus {
    public static final String MODID = "solarapocalypseplus";
    public static final Logger LOGGER = LogUtils.getLogger();

    // NeoForge 1.20.1 호환을 위해 인자 없는 생성자를 사용
    public SolarApocalypsePlus() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        modEventBus.addListener(this::commonSetup);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("Solar Apocalypse Plus loaded");
    }
}