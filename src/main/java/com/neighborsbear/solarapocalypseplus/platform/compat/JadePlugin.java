package com.neighborsbear.solarapocalypseplus.platform.compat;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.block.EndingDeviceBlock;
import com.neighborsbear.solarapocalypseplus.world.block.entity.CoordinateDeviceBlockEntity;
import com.neighborsbear.solarapocalypseplus.world.block.entity.EndingDevice;
import com.neighborsbear.solarapocalypseplus.world.block.entity.SolarCollectorBlockEntity;
import com.neighborsbear.solarapocalypseplus.world.block.entity.StellarStabilizerBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade 연동 (선택). 엔딩 장치(관측기·측정기·집열기·안정화 장치)를 바라보면 짧은 상태(진행 %, 측정됨, 가득 참 등)만 보여 준다.
 * 진행 값은 서버에만 있어 서버가 상태를 JSON으로 보내고, 클라이언트가 Jade 창에 붙인다.
 * Jade가 @WailaPlugin을 찾아 부를 때만 로드되므로 Jade가 없으면 이 클래스는 쓰이지 않는다.
 */
@WailaPlugin
public class JadePlugin implements IWailaPlugin {
    private static final ResourceLocation UID = SolarApocalypsePlus.id("ending_device");
    private static final String STATUS = "SapStatus";

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(EndingDeviceProvider.INSTANCE, CoordinateDeviceBlockEntity.class);
        registration.registerBlockDataProvider(EndingDeviceProvider.INSTANCE, SolarCollectorBlockEntity.class);
        registration.registerBlockDataProvider(EndingDeviceProvider.INSTANCE, StellarStabilizerBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(EndingDeviceProvider.INSTANCE, EndingDeviceBlock.class);
    }

    private enum EndingDeviceProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof EndingDevice device) {
                Component status = device.shortStatus();
                if (status != null) {
                    data.putString(STATUS, Component.Serializer.toJson(status, accessor.getLevel().registryAccess()));
                }
            }
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (data.contains(STATUS)) {
                Component status = Component.Serializer.fromJson(data.getString(STATUS),
                        accessor.getLevel().registryAccess());
                if (status != null) {
                    tooltip.add(status);
                }
            }
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }
}
