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
        for (String stage : new String[]{"air", "mirror", "fire", "water", "guardian", "lesson_hollow", "lesson_hollow_step",
                "lesson_keeper", "lesson_wayfarer", "lesson_seeker"}) {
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
        var lesson = Commands.literal("lesson");
        var lessonChance = Commands.literal("chance");
        var lessonConditions = Commands.literal("conditions");
        for (boolean enabled : new boolean[]{true, false}) {
            String value = enabled ? "on" : "off";
            lessonChance.then(targets(Commands.literal(value),
                    p -> DreamEncounterManager.setLessonChance(p, enabled), "lesson chance " + value));
            lessonConditions.then(targets(Commands.literal(value),
                    p -> DreamEncounterManager.setLessonConditions(p, enabled), "lesson conditions " + value));
        }
        lesson.then(lessonChance).then(lessonConditions);
        // trials pass <trial|all>: as if passed, with their advancements; trials reset undoes every trial.
        var pass = Commands.literal("pass");
        var trials = DreamEncounterManager.TRIALS;
        for (int i = 0; i < trials.size(); i++) {
            int mask = 1 << i;
            String trial = trials.get(i);
            pass.then(targets(Commands.literal(trial), p -> DreamEncounterManager.debugPassTrials(p, mask), "trials pass " + trial));
        }
        pass.then(targets(Commands.literal("all"), p -> DreamEncounterManager.debugPassTrials(p, 15), "trials pass all"));
        var trialsNode = Commands.literal("trials").then(pass)
                .then(targets(Commands.literal("reset"), DreamEncounterManager::debugResetTrials, "trials reset"));
        var debug = Commands.literal("debug")
                .then(targets(Commands.literal("clear"), DreamEncounterManager::clearDebug, "debug clear"))
                .then(effects);
        return Commands.literal("boss").then(lesson).then(guardian.then(start).then(phase).then(trialsNode).then(chance).then(conditions)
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
            Agartha.LOGGER.info("{} used Guardian debug {} for {}", context.getSource().getTextName(), change, player.getGameProfile().getName());
        }
        context.getSource().sendSuccess(() -> Component.literal(DreamEncounterManager.status(player)), false);
        return 1;
    }
}
