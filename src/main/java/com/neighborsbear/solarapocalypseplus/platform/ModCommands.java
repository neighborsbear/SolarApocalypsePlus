package com.neighborsbear.solarapocalypseplus.platform;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.ProgressState;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.ApocalypseData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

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
                                        .executes(ModCommands::setDay))));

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
        return 1;
    }

    private static int setDay(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        int day = IntegerArgumentType.getInteger(context, "day");
        Apocalypse.setDay(source.getServer(), day);
        source.sendSuccess(() -> Component.translatable("commands.solarapocalypseplus.day.success", day), true);
        return 1;
    }
}