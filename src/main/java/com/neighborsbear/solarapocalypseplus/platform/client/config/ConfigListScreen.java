package com.neighborsbear.solarapocalypseplus.platform.client.config;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 설정의 한 묶음을 보여 주는 화면. ModConfigSpec 을 읽어 자동으로 만든다.
 * 하위 묶음은 버튼으로 들어가고, 값은 종류별 위젯으로 편집한다.
 */
public final class ConfigListScreen extends Screen {
    private final Screen parent;
    private final ConfigMainScreen session;
    private final ModConfigSpec spec;
    private final Component root;
    private final List<String> path;
    private final boolean editable;
    private ConfigList list;
    private Button backButton;

    ConfigListScreen(Screen parent, ConfigMainScreen session, ModConfigSpec spec, Component root,
                     List<String> path, boolean editable) {
        super(makeTitle(root, path));
        this.parent = parent;
        this.session = session;
        this.spec = spec;
        this.root = root;
        this.path = List.copyOf(path);
        this.editable = editable;
    }

    private static Component makeTitle(Component root, List<String> path) {
        MutableComponent title = Component.empty().append(root);
        for (String part : path) {
            title.append(" › ").append(ConfigScreens.label(part));
        }
        return title;
    }

    @Override
    protected void init() {
        double scroll = list != null ? list.getScrollAmount() : 0.0;
        list = new ConfigList(minecraft, width, height - 64, 32, 24);

        // 순서는 정의 순서를 지키는 spec 쪽을 따른다
        UnmodifiableConfig level = path.isEmpty() ? spec.getSpec() : spec.getSpec().get(path);
        String parentKey = path.isEmpty() ? null : path.get(path.size() - 1);
        for (Map.Entry<String, Object> entry : level.valueMap().entrySet()) {
            String key = entry.getKey();
            List<String> childPath = new ArrayList<>(path);
            childPath.add(key);
            if (entry.getValue() instanceof UnmodifiableConfig) {
                list.add(new ConfigEntry.Category(this, key, parentKey, childPath, spec.getLevelComment(childPath)));
            } else if (entry.getValue() instanceof ModConfigSpec.ValueSpec valueSpec) {
                ModConfigSpec.ConfigValue<?> value = spec.getValues().get(childPath);
                if (value != null) {
                    list.add(ConfigEntry.create(this, key, parentKey, value, valueSpec));
                }
            }
        }
        addRenderableWidget(list);
        list.setScrollAmount(scroll);

        backButton = addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose())
                .bounds(width / 2 - 100, height - 27, 200, 20)
                .build());
        updateBackButton();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 8, 0xFFFFFF);
        if (!editable) {
            graphics.drawCenteredString(font, ConfigScreens.text("readonly"), width / 2, 20, 0xAAAAAA);
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    // ---- 항목이 쓰는 기능 ----

    ConfigMainScreen session() {
        return session;
    }

    ModConfigSpec spec() {
        return spec;
    }

    boolean editable() {
        return editable;
    }

    Font font() {
        return font;
    }

    void openCategory(List<String> childPath) {
        minecraft.setScreen(new ConfigListScreen(this, session, spec, root, childPath, editable));
    }

    /** 잘못된 값이 있으면 [뒤로] 를 막는다. */
    void updateBackButton() {
        if (backButton != null && list != null) {
            backButton.active = list.children().stream().noneMatch(ConfigEntry::isInvalid);
        }
    }

    static final class ConfigList extends ContainerObjectSelectionList<ConfigEntry> {
        ConfigList(Minecraft minecraft, int width, int height, int top, int itemHeight) {
            super(minecraft, width, height, top, itemHeight);
        }

        void add(ConfigEntry entry) {
            addEntry(entry);
        }

        @Override
        public int getRowWidth() {
            return 340;
        }

        @Override
        protected int getScrollbarPosition() {
            return width / 2 + 180;
        }
    }
}
