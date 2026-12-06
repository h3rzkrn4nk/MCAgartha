package dev.agartha.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.agartha.Agartha;
import dev.agartha.boss.DreamEncounterManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Operator controls for the Guardian prototype. Permission is inherited from /agartha. */
final class BossCommands {
    private BossCommands() {}

    @FunctionalInterface
    private interface Operation { void run(ServerPlayer player); }

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        var guardian = Commands.literal("guardian");
        var start = Commands.literal("start");
        for (String stage : new String[]{"air", "mirror", "fire", "water", "guardian"}) {
            start.then(targets(Commands.literal(stage), p -> DreamEncounterManager.debugStart(p, stage), "start " + stage));
        }
        var phase = Commands.literal("phase");
        for (String name : new String[]{"astral_trials", "guardian_forms", "collapsing_threshold"}) {
            phase.then(targets(Commands.literal(name), p -> DreamEncounterManager.debugPhase(p, name), "phase " + name));
        }
        var chance = Commands.literal("chance");
        var conditions = Commands.literal("conditions");
        var effects = Commands.literal("effects");
        for (boolean enabled : new boolean[]{true, false}) {
            String value = enabled ? "on" : "off";
            chance.then(targets(Commands.literal(value), p -> DreamEncounterManager.setChance(p, enabled), "chance " + value));
            conditions.then(targets(Commands.literal(value), p -> DreamEncounterManager.setConditions(p, enabled), "conditions " + value));
            effects.then(targets(Commands.literal(value), p -> DreamEncounterManager.setVisualEffects(p, enabled), "effects " + value));
        }
        var debug = Commands.literal("debug")
                .then(targets(Commands.literal("clear"), DreamEncounterManager::clearDebug, "debug clear"))
                .then(effects);
        return Commands.literal("boss").then(guardian.then(start).then(phase).then(chance).then(conditions)
                .then(targets(Commands.literal("status"), p -> {}, null))
                .then(targets(Commands.literal("stop"), DreamEncounterManager::stopDebug, "stop"))
                .then(debug));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> targets(
            LiteralArgumentBuilder<CommandSourceStack> node, Operation operation, String change) {
        return node.executes(c -> execute(c, c.getSource().getPlayerOrException(), operation, change))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(c -> execute(c, EntityArgument.getPlayer(c, "player"), operation, change)));
    }

    private static int execute(CommandContext<CommandSourceStack> context, ServerPlayer player,
            Operation operation, String change) throws CommandSyntaxException {
        operation.run(player);
        if (change != null) {
            Agartha.LOGGER.info("{} used Guardian debug {} for {}", context.getSource().getTextName(), change, player.getGameProfile().name());
        }
        context.getSource().sendSuccess(() -> Component.literal(DreamEncounterManager.status(player)), false);
        return 1;
    }
}
