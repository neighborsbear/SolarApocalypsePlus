package com.neighborsbear.solarapocalypseplus;

import com.mojang.logging.LogUtils;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import com.neighborsbear.solarapocalypseplus.platform.client.config.ConfigScreens;
import com.neighborsbear.solarapocalypseplus.platform.network.SapNetwork;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlockEntities;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlocks;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModDataComponents;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModEffects;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModEntities;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModFeatures;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModMenus;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModRecipes;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModStructures;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModTabs;
import com.neighborsbear.solarapocalypseplus.world.HeatSystem;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

@Mod(SolarApocalypsePlus.MODID)
public class SolarApocalypsePlus {
    public static final String MODID = "solarapocalypseplus";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SolarApocalypsePlus(IEventBus modEventBus, ModContainer container) {
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(SapNetwork::register);

        ModDataComponents.COMPONENTS.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ARMOR_MATERIALS.register(modEventBus);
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
        container.registerConfig(ModConfig.Type.COMMON, SapConfig.COMMON_SPEC, MODID + "/common.toml");
        container.registerConfig(ModConfig.Type.CLIENT, SapConfig.CLIENT_SPEC, MODID + "/client.toml");
        container.registerConfig(ModConfig.Type.SERVER, SapConfig.SERVER_SPEC);
        modEventBus.addListener(SapConfig::onLoading);
        modEventBus.addListener(SapConfig::onReloading);

        // 설정 화면은 클라이언트에만 있다. 전용 서버에서는 화면 클래스를 로드하지 않는다.
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ConfigScreens.register(container);
        }
    }

    /** 이 모드 네임스페이스의 ResourceLocation. */
    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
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
