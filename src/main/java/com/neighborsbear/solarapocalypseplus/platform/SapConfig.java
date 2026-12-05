package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.StageSchedule;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import org.apache.commons.lang3.tuple.Pair;

import java.util.Arrays;

/**
 * config 파일 정의.
 * common: config/solarapocalypseplus-common.toml (게임 전체)
 * client: config/solarapocalypseplus-client.toml (각 플레이어, 접근성)
 * server: saves/<월드>/serverconfig/solarapocalypseplus-server.toml (월드별)
 */
public final class SapConfig {
    public static final Common COMMON;
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final Client CLIENT;
    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final Server SERVER;
    public static final ForgeConfigSpec SERVER_SPEC;

    static {
        Pair<Common, ForgeConfigSpec> common = new ForgeConfigSpec.Builder().configure(Common::new);
        COMMON = common.getLeft();
        COMMON_SPEC = common.getRight();

        Pair<Client, ForgeConfigSpec> client = new ForgeConfigSpec.Builder().configure(Client::new);
        CLIENT = client.getLeft();
        CLIENT_SPEC = client.getRight();

        Pair<Server, ForgeConfigSpec> server = new ForgeConfigSpec.Builder().configure(Server::new);
        SERVER = server.getLeft();
        SERVER_SPEC = server.getRight();
    }

    private SapConfig() {
    }

    public static final class Common {
        public final ForgeConfigSpec.ConfigValue<String> commandAlias;

        Common(ForgeConfigSpec.Builder builder) {
            builder.push("general");
            commandAlias = builder
                    .comment("Short alias for /solarapocalypseplus (lowercase letters, digits, _).",
                            "Leave empty to disable the alias. Requires a game restart.")
                    .define("commandAlias", "sap",
                            value -> value instanceof String s && s.matches("[a-z0-9_]*"));
            builder.pop();
        }
    }

    public static final class Client {
        public final ForgeConfigSpec.BooleanValue flashEnabled;
        public final ForgeConfigSpec.DoubleValue flashMaxOpacity;

        Client(ForgeConfigSpec.Builder builder) {
            builder.comment("Accessibility settings. PHOTOSENSITIVITY WARNING:",
                    "this mod shows a full-screen white flash once when the apocalypse begins.");
            builder.push("accessibility");
            flashEnabled = builder
                    .comment("Show the full-screen flash. Set to false to disable it completely.")
                    .define("flashEnabled", true);
            flashMaxOpacity = builder
                    .comment("Maximum opacity of the flash (0.0 = invisible, 1.0 = fully white).",
                            "The vanilla 'Hide Lightning Flashes' option further reduces it to 20%.")
                    .defineInRange("flashMaxOpacity", 1.0, 0.0, 1.0);
            builder.pop();
        }
    }

    public static final class Server {
        public final ForgeConfigSpec.BooleanValue rememberHighestDay;
        public final ForgeConfigSpec.IntValue stage1StartDay;
        public final ForgeConfigSpec.IntValue stage2StartDay;
        public final ForgeConfigSpec.IntValue stage3StartDay;
        public final ForgeConfigSpec.IntValue stage4StartDay;
        public final ForgeConfigSpec.IntValue lastStartDay;
        public final ForgeConfigSpec.IntValue doomStartDay;
        public final ForgeConfigSpec.BooleanValue doomEnabled;

        Server(ForgeConfigSpec.Builder builder) {
            builder.push("general");
            rememberHighestDay = builder
                    .comment("Day = dayTime / 24000 + 1.",
                            "false: the stage follows the world time. Rewinding time (e.g. /time set day,",
                            "  which sets dayTime to 1000) also rewinds the stage. Changed blocks are not restored.",
                            "true: the highest day reached is remembered and the stage never goes back.",
                            "/solarapocalypseplus day <N> always moves both.")
                    .define("rememberHighestDay", false);
            builder.pop();

            builder.push("stages");
            builder.comment("Start day of each stage. Day 1 is always the grace period.",
                    "Values must be strictly increasing; otherwise the default schedule is used.");
            stage1StartDay = builder.defineInRange("stage1StartDay", 2, 2, 100000);
            stage2StartDay = builder.defineInRange("stage2StartDay", 9, 2, 100000);
            stage3StartDay = builder.defineInRange("stage3StartDay", 16, 2, 100000);
            stage4StartDay = builder.defineInRange("stage4StartDay", 23, 2, 100000);
            lastStartDay = builder.defineInRange("lastStartDay", 30, 2, 100000);
            doomStartDay = builder.defineInRange("doomStartDay", 37, 2, 100000);
            doomEnabled = builder
                    .comment("If false, the last stage lasts forever.")
                    .define("doomEnabled", true);
            builder.pop();
        }

        long[] startDays() {
            return new long[] {
                    1,
                    stage1StartDay.get(),
                    stage2StartDay.get(),
                    stage3StartDay.get(),
                    stage4StartDay.get(),
                    lastStartDay.get(),
                    doomStartDay.get()
            };
        }
    }

    public static void onLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == SERVER_SPEC) {
            applyServer("loaded");
        }
    }

    public static void onReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == SERVER_SPEC) {
            applyServer("reloaded");
        }
    }

    private static void applyServer(String reason) {
        long[] days = SERVER.startDays();
        boolean doom = SERVER.doomEnabled.get();
        boolean remember = SERVER.rememberHighestDay.get();

        StageSchedule schedule;
        try {
            schedule = new StageSchedule(days, doom);
        } catch (IllegalArgumentException e) {
            SolarApocalypsePlus.LOGGER.warn("Invalid stage start days ({}). Using the default schedule.", e.getMessage());
            schedule = StageSchedule.DEFAULT;
        }
        Apocalypse.configure(schedule, remember);

        SolarApocalypsePlus.LOGGER.info("Server config {}: startDays={}, doomEnabled={}, rememberHighestDay={}",
                reason, Arrays.toString(days), doom, remember);
    }
}