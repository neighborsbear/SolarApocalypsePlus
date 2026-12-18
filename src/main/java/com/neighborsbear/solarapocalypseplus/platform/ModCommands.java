package com.neighborsbear.solarapocalypseplus.platform;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.HeatModel;
import com.neighborsbear.solarapocalypseplus.core.ProgressState;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.core.StageSchedule;
import com.neighborsbear.solarapocalypseplus.platform.network.SapNetwork;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.ApocalypseData;
import com.neighborsbear.solarapocalypseplus.world.HeatSystem;
import com.neighborsbear.solarapocalypseplus.world.MeteorData;
import com.neighborsbear.solarapocalypseplus.world.MeteorFall;
import com.neighborsbear.solarapocalypseplus.world.gen.MeteorSize;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Locale;

@Mod.EventBusSubscriber(modid = SolarApocalypsePlus.MODID)
public final class ModCommands {

    private ModCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        LiteralCommandNode<CommandSourceStack> root = dispatcher.register(
                Commands.literal(SolarApocalypsePlus.MODID)
                        .then(Commands.literal("status")
                                .executes(ModCommands::status))
                        .then(Commands.literal("day")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.argument("day", IntegerArgumentType.integer(1))
                                        .executes(context -> setDay(context, 0))
                                        .then(Commands.argument("time", IntegerArgumentType.integer(0, (int) StageSchedule.TICKS_PER_DAY - 1))
                                                .executes(context -> setDay(context,
                                                        IntegerArgumentType.getInteger(context, "time"))))))
                        .then(stageCommand())
                        .then(Commands.literal("restore")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> restore(context, true))
                                .then(Commands.literal("off")
                                        .executes(context -> restore(context, false))))
                        .then(Commands.literal("flash")
                                .requires(source -> source.hasPermission(2))
                                .executes(ModCommands::flash))
                        .then(meteorCommand()));

        String alias = SapConfig.COMMON.commandAlias.get();
        if (!alias.isEmpty() && !alias.equals(SolarApocalypsePlus.MODID)) {
            dispatcher.register(Commands.literal(alias).redirect(root));
        }
    }

    private static int status(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        MinecraftServer server = source.getServer();
        ProgressState state = Apocalypse.current(server);

        final Component message;
        if (ApocalypseData.get(server).isRestored()) {
            message = Component.translatable("commands.solarapocalypseplus.status.restored", state.day());
        } else {
            message = Component.translatable("commands.solarapocalypseplus.status",
                    state.day(),
                    Component.translatable("stage.solarapocalypseplus." + state.stage().id()),
                    String.format(Locale.ROOT, "%.0f", state.progress() * 100));
        }
        source.sendSuccess(() -> message, false);

        if (source.getEntity() instanceof ServerPlayer player) {
            int heat = HeatSystem.getHeat(player);
            source.sendSuccess(() -> Component.translatable("commands.solarapocalypseplus.status.heat",
                    heat, HeatModel.MAX), false);
        }
        return 1;
    }

    private static int setDay(CommandContext<CommandSourceStack> context, int timeOfDay) {
        CommandSourceStack source = context.getSource();
        int day = IntegerArgumentType.getInteger(context, "day");
        Apocalypse.setDay(source.getServer(), day, timeOfDay);
        source.sendSuccess(() -> Component.translatable("commands.solarapocalypseplus.day.success", day), true);
        return 1;
    }

    /** /sap stage <단계> [시각]: 단계마다 하위 명령을 둬서 자동 완성되게 한다. */
    private static LiteralArgumentBuilder<CommandSourceStack> stageCommand() {
        LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal("stage")
                .requires(source -> source.hasPermission(2));
        for (Stage stage : Stage.values()) {
            node.then(Commands.literal(commandName(stage))
                    .executes(context -> setStage(context, stage, 0))
                    .then(Commands.argument("time", IntegerArgumentType.integer(0, (int) StageSchedule.TICKS_PER_DAY - 1))
                            .executes(context -> setStage(context, stage,
                                    IntegerArgumentType.getInteger(context, "time")))));
        }
        return node;
    }

    /** 명령어에 쓰는 짧은 이름: 1~4단계는 숫자 (1, 2, 3, 4), 나머지는 단계 id (grace, last, doom). */
    private static String commandName(Stage stage) {
        return switch (stage) {
            case STAGE_1 -> "1";
            case STAGE_2 -> "2";
            case STAGE_3 -> "3";
            case STAGE_4 -> "4";
            default -> stage.id();
        };
    }

    private static int setStage(CommandContext<CommandSourceStack> context, Stage stage, int timeOfDay) {
        CommandSourceStack source = context.getSource();
        StageSchedule schedule = Apocalypse.schedule();
        if (stage == Stage.DOOM && !schedule.doomEnabled()) {
            source.sendFailure(Component.translatable("commands.solarapocalypseplus.stage.doom_disabled"));
            return 0;
        }
        long day = schedule.stageStartDay(stage);
        Apocalypse.setDay(source.getServer(), day, timeOfDay);
        source.sendSuccess(() -> Component.translatable("commands.solarapocalypseplus.stage.success",
                Component.translatable("stage.solarapocalypseplus." + stage.id()), day), true);
        return 1;
    }

    private static int restore(CommandContext<CommandSourceStack> context, boolean restored) {
        CommandSourceStack source = context.getSource();
        Apocalypse.setRestored(source.getServer(), restored);
        source.sendSuccess(() -> Component.translatable(restored
                ? "commands.solarapocalypseplus.restore.on" : "commands.solarapocalypseplus.restore.off"), true);
        return 1;
    }

    /** /sap meteor [크기]: 바라보는 곳에 떨어뜨린다. /sap meteor nearest: 가장 가까운 떨어진 메테오 기록. */
    private static LiteralArgumentBuilder<CommandSourceStack> meteorCommand() {
        LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal("meteor")
                .requires(source -> source.hasPermission(2))
                .executes(context -> dropMeteor(context, null))
                .then(Commands.literal("nearest")
                        .executes(ModCommands::nearestMeteor));
        for (MeteorSize size : MeteorSize.values()) {
            node.then(Commands.literal(size.getSerializedName())
                    .executes(context -> dropMeteor(context, size)));
        }
        return node;
    }

    private static int dropMeteor(CommandContext<CommandSourceStack> context, MeteorSize size)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        if (com.neighborsbear.solarapocalypseplus.world.PlanetClimate.blockPlanet(player.level()) == null) {
            source.sendFailure(Component.translatable("commands.solarapocalypseplus.meteor.overworld"));
            return 0;
        }
        ServerLevel level = player.serverLevel();
        MeteorSize chosen = size != null ? size : MeteorFall.randomSize(level.random);
        // 바라보는 블록 (128칸 안), 없으면 바라보는 쪽 32칸 앞의 지표
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(128.0)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 target = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : eye.add(look.scale(32.0));
        if (!MeteorFall.launch(level, Mth.floor(target.x), Mth.floor(target.z), look, chosen)) {
            source.sendFailure(Component.translatable("commands.solarapocalypseplus.meteor.failed"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.solarapocalypseplus.meteor.success",
                Component.translatable("commands.solarapocalypseplus.meteor.size." + chosen.getSerializedName()),
                Mth.floor(target.x), Mth.floor(target.z)), true);
        return 1;
    }

    private static int nearestMeteor(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        MeteorData data = MeteorData.get(source.getLevel());
        MeteorData.Fallen nearest = data.nearest(BlockPos.containing(source.getPosition()));
        if (nearest == null) {
            source.sendFailure(Component.translatable("commands.solarapocalypseplus.meteor.none"));
            return 0;
        }
        BlockPos pos = nearest.pos();
        int count = data.fallen().size();
        source.sendSuccess(() -> Component.translatable("commands.solarapocalypseplus.meteor.nearest",
                Component.translatable("commands.solarapocalypseplus.meteor.size." + nearest.size().getSerializedName()),
                pos.getX(), pos.getY(), pos.getZ(), count), false);
        return count;
    }

    private static int flash(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        List<ServerPlayer> players = source.getServer().getPlayerList().getPlayers();
        for (ServerPlayer player : players) {
            SapNetwork.sendFlash(player);
        }
        int count = players.size();
        source.sendSuccess(() -> Component.translatable("commands.solarapocalypseplus.flash.success", count), true);
        return count;
    }
}