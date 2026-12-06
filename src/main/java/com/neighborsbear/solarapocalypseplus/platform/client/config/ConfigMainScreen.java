package com.neighborsbear.solarapocalypseplus.platform.client.config;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 설정 화면의 첫 화면. 클라이언트·공통·서버 중 하나를 고른다.
 * 하위 화면에서 바꾼 값은 여기에 모아 두었다가 [완료]에서 한 번에 저장한다.
 */
public final class ConfigMainScreen extends Screen {
    private final Screen parent;
    /** 설정 종류별로, 저장하지 않은 값. 키는 ConfigValue (동일성 비교). */
    private final Map<ForgeConfigSpec, Map<ForgeConfigSpec.ConfigValue<?>, Object>> pending = new IdentityHashMap<>();

    public ConfigMainScreen(Screen parent) {
        super(ConfigScreens.text("title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int x = width / 2 - 100;
        int y = height / 4 + 24;

        addRenderableWidget(Button.builder(ConfigScreens.text("client"),
                        b -> open(SapConfig.CLIENT_SPEC, ConfigScreens.text("client"), true))
                .bounds(x, y, 200, 20)
                .tooltip(Tooltip.create(ConfigScreens.text("client.tooltip")))
                .build());

        addRenderableWidget(Button.builder(ConfigScreens.text("common"),
                        b -> open(SapConfig.COMMON_SPEC, ConfigScreens.text("common"), true))
                .bounds(x, y + 24, 200, 20)
                .tooltip(Tooltip.create(ConfigScreens.text("common.tooltip")))
                .build());

        boolean serverLoaded = SapConfig.SERVER_SPEC.isLoaded();
        boolean serverEditable = ConfigScreens.canEditServer();
        Component serverTooltip = !serverLoaded ? ConfigScreens.text("server.unloaded")
                : serverEditable ? ConfigScreens.text("server.tooltip")
                : ConfigScreens.text("server.readonly");
        Button server = addRenderableWidget(Button.builder(ConfigScreens.text("server"),
                        b -> open(SapConfig.SERVER_SPEC, ConfigScreens.text("server"), ConfigScreens.canEditServer()))
                .bounds(x, y + 48, 200, 20)
                .tooltip(Tooltip.create(serverTooltip))
                .build());
        server.active = serverLoaded;

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(width / 2 - 154, height - 28, 150, 20)
                .build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> cancel())
                .bounds(width / 2 + 4, height - 28, 150, 20)
                .build());
    }

    private void open(ForgeConfigSpec spec, Component root, boolean editable) {
        if (spec.isLoaded()) {
            minecraft.setScreen(new ConfigListScreen(this, this, spec, root, java.util.List.of(), editable));
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, 15, 0xFFFFFF);
        int count = pendingCount();
        if (count > 0) {
            graphics.drawCenteredString(font, ConfigScreens.text("pending", count), width / 2, height - 42, 0xFFFF55);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /** Esc 와 [완료] 는 저장하고 닫는다 (바닐라 옵션 화면과 같다). */
    @Override
    public void onClose() {
        saveAll();
        minecraft.setScreen(parent);
    }

    private void cancel() {
        pending.clear();
        minecraft.setScreen(parent);
    }

    // ---- 하위 화면이 쓰는 값 관리 ----

    Object current(ForgeConfigSpec spec, ForgeConfigSpec.ConfigValue<?> value) {
        Map<ForgeConfigSpec.ConfigValue<?>, Object> map = pending.get(spec);
        if (map != null && map.containsKey(value)) {
            return map.get(value);
        }
        return value.get();
    }

    boolean isChanged(ForgeConfigSpec spec, ForgeConfigSpec.ConfigValue<?> value) {
        Map<ForgeConfigSpec.ConfigValue<?>, Object> map = pending.get(spec);
        return map != null && map.containsKey(value);
    }

    void edit(ForgeConfigSpec spec, ForgeConfigSpec.ConfigValue<?> value, Object newValue) {
        Map<ForgeConfigSpec.ConfigValue<?>, Object> map = pending.computeIfAbsent(spec, s -> new LinkedHashMap<>());
        if (Objects.equals(newValue, value.get())) {
            map.remove(value);
        } else {
            map.put(value, newValue);
        }
    }

    private int pendingCount() {
        int count = 0;
        for (Map<ForgeConfigSpec.ConfigValue<?>, Object> map : pending.values()) {
            count += map.size();
        }
        return count;
    }

    @SuppressWarnings("unchecked")
    private void saveAll() {
        for (Map.Entry<ForgeConfigSpec, Map<ForgeConfigSpec.ConfigValue<?>, Object>> entry : pending.entrySet()) {
            ForgeConfigSpec spec = entry.getKey();
            Map<ForgeConfigSpec.ConfigValue<?>, Object> values = entry.getValue();
            if (values.isEmpty() || !spec.isLoaded()) {
                continue;
            }
            boolean server = spec == SapConfig.SERVER_SPEC;
            if (server && !ConfigScreens.canEditServer()) {
                continue;
            }
            for (Map.Entry<ForgeConfigSpec.ConfigValue<?>, Object> value : values.entrySet()) {
                ((ForgeConfigSpec.ConfigValue<Object>) value.getKey()).set(value.getValue());
            }
            spec.save();
            SolarApocalypsePlus.LOGGER.info("Config screen saved {} value(s)", values.size());

            if (server) {
                MinecraftServer integrated = minecraft.getSingleplayerServer();
                if (integrated != null) {
                    integrated.execute(SapConfig::reapplyServer);
                }
            }
        }
        pending.clear();
    }
}
