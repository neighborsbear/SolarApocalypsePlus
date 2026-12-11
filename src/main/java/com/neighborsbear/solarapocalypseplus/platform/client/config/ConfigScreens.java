package com.neighborsbear.solarapocalypseplus.platform.client.config;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.gen.MeteorSize;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModLoadingContext;

import java.util.List;
import java.util.stream.Collectors;

/** 모드 목록의 "설정" 버튼에 자체 설정 화면을 연결한다. 클라이언트에서만 부른다. */
public final class ConfigScreens {

    private ConfigScreens() {
    }

    public static void register() {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new ConfigMainScreen(parent)));
    }

    /** 서버 설정은 이 컴퓨터가 서버를 돌릴 때(싱글플레이, LAN 호스트)만 편집한다. */
    static boolean canEditServer() {
        return Minecraft.getInstance().hasSingleplayerServer() && SapConfig.SERVER_SPEC.isLoaded();
    }

    static MutableComponent text(String key, Object... args) {
        return Component.translatable(SolarApocalypsePlus.MODID + ".config." + key, args);
    }

    // ---- 번역 ----
    // 이름:   solarapocalypseplus.config.key.<키>          없으면 단계 이름, 그것도 없으면 키 그대로
    // 설명:   solarapocalypseplus.config.key.<키>.tooltip  없으면 (단계·메테오 크기 이름 키는) 상위 키의 설명, 그다음 spec comment
    // Enum:   solarapocalypseplus.config.enum.<값>

    private static final String KEY_PREFIX = SolarApocalypsePlus.MODID + ".config.key.";

    /** 설정 키의 화면 이름. */
    static Component label(String key) {
        String translated = KEY_PREFIX + key;
        if (I18n.exists(translated)) {
            return Component.translatable(translated);
        }
        String stage = "stage." + SolarApocalypsePlus.MODID + "." + key;
        if (I18n.exists(stage)) {
            return Component.translatable(stage);
        }
        return Component.literal(key);
    }

    /** 설정 키의 설명. 번역이 없으면 fallback (spec comment, null 가능). */
    static String description(String key, String parentKey, String fallback) {
        String translated = KEY_PREFIX + key + ".tooltip";
        if (I18n.exists(translated)) {
            return I18n.get(translated);
        }
        if (parentKey != null && (isStageId(key) || isMeteorSize(key))) {
            String parent = KEY_PREFIX + parentKey + ".tooltip";
            if (I18n.exists(parent)) {
                return I18n.get(parent);
            }
        }
        return fallback;
    }

    static Component enumName(Enum<?> value) {
        String translated = SolarApocalypsePlus.MODID + ".config.enum." + value.name();
        return I18n.exists(translated) ? Component.translatable(translated) : Component.literal(value.name());
    }

    /** 툴팁의 "기본값" 줄에 쓰는 글자. */
    static String displayValue(Object value) {
        if (value instanceof Boolean b) {
            return CommonComponents.optionStatus(b).getString();
        }
        if (value instanceof Enum<?> e) {
            return enumName(e).getString();
        }
        return toText(value);
    }

    private static boolean isMeteorSize(String key) {
        for (MeteorSize size : MeteorSize.values()) {
            if (size.getSerializedName().equals(key)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isStageId(String key) {
        for (Stage stage : Stage.values()) {
            if (stage.id().equals(key)) {
                return true;
            }
        }
        return false;
    }

    /** 설정 값을 입력칸에 보여 줄 글자로 바꾼다. 목록은 쉼표로 잇는다. */
    static String toText(Object value) {
        if (value instanceof List<?> list) {
            return list.stream().map(ConfigScreens::plain).collect(Collectors.joining(", "));
        }
        return plain(value);
    }

    /** 소수를 지수 표기(5.0E-4) 없이 보여 준다: 0.0005, 1.0 → 1 */
    private static String plain(Object value) {
        if (value instanceof Double || value instanceof Float) {
            double d = ((Number) value).doubleValue();
            if (Double.isFinite(d)) {
                return java.math.BigDecimal.valueOf(d).stripTrailingZeros().toPlainString();
            }
        }
        return String.valueOf(value);
    }
}
