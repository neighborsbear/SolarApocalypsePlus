package com.neighborsbear.solarapocalypseplus;

import com.mojang.logging.LogUtils;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import com.neighborsbear.solarapocalypseplus.platform.client.config.ConfigScreens;
import com.neighborsbear.solarapocalypseplus.platform.network.SapNetwork;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlocks;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlockEntities;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModMenus;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModEffects;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModEntities;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModFeatures;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModRecipes;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModStructures;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModTabs;
import com.neighborsbear.solarapocalypseplus.world.HeatSystem;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

@Mod(SolarApocalypsePlus.MODID)
public class SolarApocalypsePlus {
    public static final String MODID = "solarapocalypseplus";
    public static final Logger LOGGER = LogUtils.getLogger();

    // NeoForge 1.20.1 호환을 위해 인자 없는 생성자를 사용 (1.21.1 포팅 시 교체)
    public SolarApocalypsePlus() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        modEventBus.addListener(this::commonSetup);

        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModRecipes.SERIALIZERS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModTabs.TABS.register(modEventBus);
        ModEffects.EFFECTS.register(modEventBus);
        ModEntities.ENTITIES.register(modEventBus);
        ModFeatures.FEATURES.register(modEventBus);
        ModStructures.TYPES.register(modEventBus);
        ModStructures.PIECES.register(modEventBus);
        HeatSystem.setHeatEffect(ModEffects.HEAT);

        // common, client 는 config/solarapocalypseplus/ 폴더 안에 둔다
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SapConfig.COMMON_SPEC, MODID + "/common.toml");
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, SapConfig.CLIENT_SPEC, MODID + "/client.toml");
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, SapConfig.SERVER_SPEC);
        modEventBus.addListener(SapConfig::onLoading);
        modEventBus.addListener(SapConfig::onReloading);

        // 설정 화면은 클라이언트에만 있다. 전용 서버에서는 화면 클래스를 로드하지 않는다.
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ConfigScreens.register();
        }
    }

    /** 이 모드 네임스페이스의 ResourceLocation. 1.21 포팅 시 이 메서드만 고친다. */
    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(SapNetwork::register);
        // Curios 가 있을 때만 연동 클래스를 불러온다 (선택 의존성)
        if (ModList.get().isLoaded("curios")) {
            com.neighborsbear.solarapocalypseplus.platform.compat.CuriosCompat.init();
        }
        // Tough As Nails 가 있으면 체온 수정 함수를 등록한다 (켜고 끄는 것은 설정 compat.temperatureSystem)
        if (ModList.get().isLoaded("toughasnails")) {
            com.neighborsbear.solarapocalypseplus.platform.compat.TanCompat.init();
        }
        // Distant Horizons 가 있으면 단계가 오를 때 먼 거리 미리보기를 고쳐 쓴다 (설정 compat.dhPreviews)
        if (ModList.get().isLoaded("distanthorizons")) {
            com.neighborsbear.solarapocalypseplus.platform.compat.DistantHorizonsCompat.init();
        }
        LOGGER.info("Solar Apocalypse Plus loaded");
    }
}