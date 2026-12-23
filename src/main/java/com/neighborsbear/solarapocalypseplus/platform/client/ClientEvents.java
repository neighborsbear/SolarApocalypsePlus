package com.neighborsbear.solarapocalypseplus.platform.client;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlockEntities;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModEntities;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModMenus;
import com.neighborsbear.solarapocalypseplus.world.item.HoodItem;
import com.neighborsbear.solarapocalypseplus.world.item.MeteorCompassItem;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.minecraft.world.level.material.FogType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** 클라이언트 전용 이벤트. Dist.CLIENT 라서 전용 서버에서는 등록되지 않는다. */
public final class ClientEvents {

    private ClientEvents() {
    }

    @EventBusSubscriber(modid = SolarApocalypsePlus.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        /** 메테오 나침반 바늘: 바닐라 나침반과 같은 "angle" 속성 (모델이 32방향 그림을 고른다) */
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> {
                ItemProperties.register(ModItems.METEOR_COMPASS.get(), ResourceLocation.withDefaultNamespace("angle"),
                        new CompassItemPropertyFunction((level, stack, entity) -> MeteorCompassItem.target(stack)));
                // Curios 칸 장비 그리기 (Curios 가 있을 때만 연동 클래스를 불러온다)
                if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
                    com.neighborsbear.solarapocalypseplus.platform.compat.CuriosClientCompat.init();
                }
            });
        }

        /** 우산을 든 팔 자세 */
        @SubscribeEvent
        public static void onClientExtensions(RegisterClientExtensionsEvent event) {
            event.registerItem(UmbrellaArmPose.INSTANCE,
                    ModItems.CLOTH_UMBRELLA.get(), ModItems.REFLECTIVE_UMBRELLA.get());
        }

        /** 항성 안정화 장치 GUI */
        @SubscribeEvent
        public static void onRegisterScreens(RegisterMenuScreensEvent event) {
            event.register(ModMenus.STELLAR_STABILIZER.get(), StellarStabilizerScreen::new);
        }

        /** 두건 색: 첫 겹(회색조 그림, 3D 모델 포함)에 양털 색을 곱한다. 젖은 두건의 물방울 겹은 그대로. */
        @SubscribeEvent
        public static void onItemColors(RegisterColorHandlersEvent.Item event) {
            event.register((stack, tintIndex) -> tintIndex == 0 ? 0xFF000000 | HoodItem.tintOf(stack) : -1,
                    ModItems.HOOD.get(), ModItems.WET_HOOD.get());
        }

        /** 허리띠 수통 마시기 키 (42-1). Curios 가 있을 때만 조작 설정에 나온다. */
        @SubscribeEvent
        public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
            if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
                event.register(BeltDrinkClient.KEY);
            }
        }

        @SubscribeEvent
        public static void onRegisterLayers(RegisterGuiLayersEvent event) {
            event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, SolarApocalypsePlus.id("heat_vignette"), HeatVignette.OVERLAY);
            event.registerAbove(VanillaGuiLayers.PLAYER_HEALTH, SolarApocalypsePlus.id("heat"), HeatHud.OVERLAY);
            event.registerAboveAll(SolarApocalypsePlus.id("doom_end"), EndOverlay.OVERLAY);
            event.registerAboveAll(SolarApocalypsePlus.id("flash"), FlashOverlay.OVERLAY);
        }

        /** 자원을 다시 불러오면 아지랑이 셰이더도 다시 만든다 */
        @SubscribeEvent
        public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) manager -> HeatHaze.reload());
            event.registerReloadListener((ResourceManagerReloadListener) manager -> SpaceEarth.reload());
        }

        @SubscribeEvent
        public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
            // 항성 안정화 장치 레이저 빔 (22-6)
            event.registerBlockEntityRenderer(ModBlockEntities.STELLAR_STABILIZER.get(), StellarStabilizerRenderer::new);
            event.registerEntityRenderer(ModEntities.CHARRED.get(), CharredRenderer::new);
            event.registerEntityRenderer(ModEntities.FALLING_METEOR.get(), FallingMeteorRenderer::new);
        }
    }

    @EventBusSubscriber(modid = SolarApocalypsePlus.MODID, value = Dist.CLIENT)
    public static final class GameBus {
        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            FlashOverlay.tick();
            EndOverlay.tick();
            AshParticles.tick();
            HeatFeedback.tick();
            AmbientSounds.tick();
            RestoreSounds.tick();
            ShootingStars.tick();
            HeatHaze.tick();
            BeltDrinkClient.tick();
        }

        /** 허리띠 수통: 공격하거나 아이템을 쓰면 그만 마신다 */
        @SubscribeEvent
        public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
            if (event.isAttack() || event.isUseItem()) {
                BeltDrinkClient.onInteraction();
            }
        }

        /** 허리띠 수통: 1인칭 마시기 모션 */
        @SubscribeEvent
        public static void onRenderHand(RenderHandEvent event) {
            BeltDrinkClient.onRenderHand(event);
        }

        /** 하늘을 그린 직후: 밤하늘 별똥별. 월드를 다 그린 뒤: 아지랑이 */
        @SubscribeEvent
        public static void onRenderLevelStage(RenderLevelStageEvent event) {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
                // 이 시점의 PoseStack 은 비어 있어 카메라 회전 행렬을 직접 쓴다
                ShootingStars.render(event.getModelViewMatrix(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
            } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
                HeatHaze.render(event.getPartialTick().getGameTimeDeltaPartialTick(true));
            }
        }

        /** 안개 색: 하늘처럼 밝기는 그대로 붉게. 물·용암·가루눈 속 안개는 그대로. */
        @SubscribeEvent
        public static void onFogColor(ViewportEvent.ComputeFogColor event) {
            if (event.getCamera().getFluidInCamera() != FogType.NONE) {
                return;
            }
            float amount = SkyEffects.redness();
            if (amount <= 0.0f) {
                return;
            }
            float[] tinted = SkyEffects.tintKeepBrightness(event.getRed(), event.getGreen(), event.getBlue(),
                    SkyEffects.fogTint(), amount);
            event.setRed(tinted[0]);
            event.setGreen(tinted[1]);
            event.setBlue(tinted[2]);
        }

        /** 종말 END 죽음 연출은 화면(죽음 화면·인벤토리 등)이 열려 있어도 그 앞에 그린다. Ad Astra 행성 선택 화면의 삼켜진 행성 경고. */
        @SubscribeEvent
        public static void onScreenRender(ScreenEvent.Render.Post event) {
            EndOverlay.render(event.getGuiGraphics(), event.getPartialTick(),
                    event.getScreen().width, event.getScreen().height);
            LandingWarning.render(event.getScreen(), event.getGuiGraphics());
        }

        /** 서버에서 나가면 하늘을 바닐라로 되돌린다. */
        @SubscribeEvent
        public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
            SkyEffects.reset();
            HeatHud.reset();
            EndOverlay.reset();
            AmbientSounds.reset();
            RestoreSounds.reset();
            ShootingStars.reset();
            HeatHaze.reset();
            BeltDrinkClient.reset();
        }
    }
}