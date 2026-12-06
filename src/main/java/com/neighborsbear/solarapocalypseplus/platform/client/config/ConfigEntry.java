package com.neighborsbear.solarapocalypseplus.platform.client.config;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 설정 목록의 한 줄. 하위 묶음 버튼, 또는 값 하나의 편집 위젯. */
abstract class ConfigEntry extends ContainerObjectSelectionList.Entry<ConfigEntry> {
    private static final int TOOLTIP_WIDTH = 260;
    private static final int WIDGET_WIDTH = 150;
    private static final int RESET_WIDTH = 20;
    private static final int COLOR_INVALID = 0xFF5555;
    private static final int COLOR_TEXT = 0xE0E0E0;

    protected final ConfigListScreen screen;

    ConfigEntry(ConfigListScreen screen) {
        this.screen = screen;
    }

    boolean isInvalid() {
        return false;
    }

    static ConfigEntry create(ConfigListScreen screen, String key, String parentKey,
                              ForgeConfigSpec.ConfigValue<?> value, ForgeConfigSpec.ValueSpec valueSpec) {
        Object def = valueSpec.getDefault();
        if (value instanceof ForgeConfigSpec.BooleanValue || def instanceof Boolean) {
            return new BooleanEntry(screen, key, parentKey, value, valueSpec);
        }
        if (value instanceof ForgeConfigSpec.EnumValue<?> || def instanceof Enum<?>) {
            return new EnumEntry(screen, key, parentKey, value, valueSpec);
        }
        return new TextEntry(screen, key, parentKey, value, valueSpec);
    }

    /** 툴팁: 이름 / 설명 / (기본값) / 파일 키. */
    private static List<FormattedCharSequence> tooltipLines(Font font, String key, String description,
                                                            String defaultLine) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(ConfigScreens.label(key).copy().withStyle(ChatFormatting.YELLOW).getVisualOrderText());
        if (description != null && !description.isBlank()) {
            for (String line : description.split("\n")) {
                lines.addAll(font.split(Component.literal(line.strip()), TOOLTIP_WIDTH));
            }
        }
        if (defaultLine != null) {
            lines.addAll(font.split(Component.literal(defaultLine).withStyle(ChatFormatting.GRAY), TOOLTIP_WIDTH));
        }
        lines.add(ConfigScreens.text("file_key", key).withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        return lines;
    }

    // ---- 하위 묶음 ----

    static final class Category extends ConfigEntry {
        private final Button button;
        private final List<FormattedCharSequence> tooltip;

        Category(ConfigListScreen screen, String key, String parentKey, List<String> childPath, String comment) {
            super(screen);
            this.button = Button.builder(ConfigScreens.label(key).copy().append("  ›"),
                            b -> screen.openCategory(childPath))
                    .bounds(0, 0, 200, 20)
                    .build();
            String description = ConfigScreens.description(key, parentKey, comment);
            this.tooltip = description == null || description.isBlank() ? List.of()
                    : tooltipLines(screen.font(), key, description, null);
        }

        @Override
        public void render(GuiGraphics graphics, int index, int top, int left, int width, int height,
                           int mouseX, int mouseY, boolean hovering, float partialTick) {
            button.setX(left);
            button.setY(top);
            button.setWidth(width);
            button.render(graphics, mouseX, mouseY, partialTick);
            if (hovering && !tooltip.isEmpty()) {
                screen.setTooltipForNextRenderPass(tooltip);
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(button);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(button);
        }
    }

    // ---- 값 하나 ----

    abstract static class Value extends ConfigEntry {
        protected final ForgeConfigSpec.ConfigValue<?> configValue;
        protected final ForgeConfigSpec.ValueSpec valueSpec;
        private final Component label;
        private final List<FormattedCharSequence> tooltip;
        private final Button reset;

        Value(ConfigListScreen screen, String key, String parentKey, ForgeConfigSpec.ConfigValue<?> configValue,
              ForgeConfigSpec.ValueSpec valueSpec) {
            super(screen);
            this.configValue = configValue;
            this.valueSpec = valueSpec;
            this.label = ConfigScreens.label(key);
            String description = ConfigScreens.description(key, parentKey, valueSpec.getComment());
            String defaultLine = ConfigScreens.text("default",
                    ConfigScreens.displayValue(valueSpec.getDefault())).getString();
            this.tooltip = tooltipLines(screen.font(), key, description, defaultLine);
            this.reset = Button.builder(Component.literal("↺"), b -> resetToDefault())
                    .bounds(0, 0, RESET_WIDTH, 20)
                    .tooltip(Tooltip.create(ConfigScreens.text("reset")))
                    .build();
        }

        /** 편집 위젯. 생성자 끝에서 만들어진다. */
        abstract AbstractWidget widget();

        /** 위젯에 값을 보여 준다 (기록하지 않는다). */
        abstract void show(Object value);

        Object current() {
            return screen.session().current(screen.spec(), configValue);
        }

        void commit(Object value) {
            screen.session().edit(screen.spec(), configValue, value);
        }

        private void resetToDefault() {
            Object def = valueSpec.getDefault();
            show(def);
            commit(def);
            screen.updateBackButton();
        }

        @Override
        public void render(GuiGraphics graphics, int index, int top, int left, int width, int height,
                           int mouseX, int mouseY, boolean hovering, float partialTick) {
            int resetX = left + width - RESET_WIDTH;
            int widgetX = resetX - 2 - WIDGET_WIDTH;

            boolean changed = screen.session().isChanged(screen.spec(), configValue);
            int color = isInvalid() ? COLOR_INVALID : changed ? 0xFFFF55 : 0xFFFFFF;
            Component shown = changed ? label.copy().append("*") : label;
            graphics.drawString(screen.font(), shown, left, top + (height - 8) / 2, color);

            AbstractWidget widget = widget();
            widget.setX(widgetX);
            widget.setY(top);
            widget.render(graphics, mouseX, mouseY, partialTick);

            reset.active = screen.editable() && !Objects.equals(current(), valueSpec.getDefault());
            reset.setX(resetX);
            reset.setY(top);
            reset.render(graphics, mouseX, mouseY, partialTick);

            if (hovering && mouseX < widgetX) {
                screen.setTooltipForNextRenderPass(tooltip);
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(widget(), reset);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(widget(), reset);
        }
    }

    /** 켜기/끄기 버튼. */
    static final class BooleanEntry extends Value {
        private final Button button;
        private boolean state;

        BooleanEntry(ConfigListScreen screen, String key, String parentKey,
                     ForgeConfigSpec.ConfigValue<?> configValue, ForgeConfigSpec.ValueSpec valueSpec) {
            super(screen, key, parentKey, configValue, valueSpec);
            button = Button.builder(Component.empty(), b -> {
                state = !state;
                updateMessage();
                commit(state);
            }).bounds(0, 0, WIDGET_WIDTH, 20).build();
            button.active = screen.editable();
            show(current());
        }

        private void updateMessage() {
            button.setMessage(CommonComponents.optionStatus(state)
                    .copy().withStyle(state ? ChatFormatting.GREEN : ChatFormatting.RED));
        }

        @Override
        AbstractWidget widget() {
            return button;
        }

        @Override
        void show(Object value) {
            state = Boolean.TRUE.equals(value);
            updateMessage();
        }
    }

    /** 누를 때마다 다음 값으로 바뀌는 버튼. */
    static final class EnumEntry extends Value {
        private final Button button;
        private Enum<?> state;

        EnumEntry(ConfigListScreen screen, String key, String parentKey,
                  ForgeConfigSpec.ConfigValue<?> configValue, ForgeConfigSpec.ValueSpec valueSpec) {
            super(screen, key, parentKey, configValue, valueSpec);
            button = Button.builder(Component.empty(), b -> {
                Object[] constants = state.getDeclaringClass().getEnumConstants();
                Enum<?> next = (Enum<?>) constants[(state.ordinal() + 1) % constants.length];
                if (valueSpec.test(next)) {
                    show(next);
                    commit(next);
                }
            }).bounds(0, 0, WIDGET_WIDTH, 20).build();
            button.active = screen.editable();
            show(current());
        }

        @Override
        AbstractWidget widget() {
            return button;
        }

        @Override
        void show(Object value) {
            state = (Enum<?>) value;
            button.setMessage(ConfigScreens.enumName(state));
        }
    }

    /** 숫자, 글자, 목록(쉼표 구분)을 입력하는 칸. */
    static final class TextEntry extends Value {
        private final EditBox box;
        private boolean invalid;

        TextEntry(ConfigListScreen screen, String key, String parentKey,
                  ForgeConfigSpec.ConfigValue<?> configValue, ForgeConfigSpec.ValueSpec valueSpec) {
            super(screen, key, parentKey, configValue, valueSpec);
            box = new EditBox(screen.font(), 0, 0, WIDGET_WIDTH, 20, ConfigScreens.label(key));
            box.setMaxLength(4096);
            box.setEditable(screen.editable());
            show(current());
            box.setResponder(this::onTextChanged);
        }

        @Override
        boolean isInvalid() {
            return invalid;
        }

        @Override
        AbstractWidget widget() {
            return box;
        }

        @Override
        void show(Object value) {
            box.setValue(ConfigScreens.toText(value));
            box.moveCursorToStart();
            setInvalid(false);
        }

        private void onTextChanged(String text) {
            Object parsed = parse(text);
            setInvalid(parsed == null);
            if (parsed != null) {
                commit(parsed);
            }
            screen.updateBackButton();
        }

        private void setInvalid(boolean value) {
            invalid = value;
            box.setTextColor(value ? COLOR_INVALID : COLOR_TEXT);
        }

        /** 기본값과 같은 형식으로 읽고, spec 의 범위·검사를 통과하면 돌려준다. 실패하면 null. */
        private Object parse(String text) {
            try {
                Object value = parseAs(valueSpec.getDefault(), text);
                return valueSpec.test(value) ? value : null;
            } catch (NumberFormatException e) {
                return null;
            }
        }

        private static Object parseAs(Object sample, String text) {
            String trimmed = text.trim();
            if (sample instanceof Integer) {
                return Integer.parseInt(trimmed);
            }
            if (sample instanceof Long) {
                return Long.parseLong(trimmed);
            }
            if (sample instanceof Double) {
                return Double.parseDouble(trimmed);
            }
            if (sample instanceof List<?> list) {
                Object elementSample = list.isEmpty() ? null : list.get(0);
                List<Object> result = new ArrayList<>();
                for (String part : trimmed.split(",")) {
                    String element = part.trim();
                    if (!element.isEmpty()) {
                        result.add(elementSample == null ? parseLoose(element) : parseAs(elementSample, element));
                    }
                }
                return result;
            }
            return text;
        }

        /** 기본값 목록이 비어 형식을 모를 때: 숫자로 읽히면 숫자, 아니면 글자. */
        private static Object parseLoose(String text) {
            try {
                return Double.parseDouble(text);
            } catch (NumberFormatException e) {
                return text;
            }
        }
    }
}
