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
        return Commands.literal("boss").then(lesson).then(avatar()).then(sunwarden()).then(hollowKing()).then(gale()).then(guardian.then(start).then(phase).then(trialsNode).then(chance).then(conditions)
                .then(targets(Commands.literal("status"), p -> {}, null))
                .then(targets(Commands.literal("stop"), DreamEncounterManager::stopDebug, "stop"))
                .then(debug));
    }

    @FunctionalInterface
    private interface Report { String run(ServerPlayer player); }

    /** /agartha boss avatar: the Black Sun's Avatar, fought where the player stands in a Heart of the Sun. */
    private static LiteralArgumentBuilder<CommandSourceStack> avatar() {
        var start = report(Commands.literal("start"), dev.agartha.boss.HeartOfTheSun::debugStart);
        var phase = Commands.literal("phase");
        for (String name : dev.agartha.boss.AvatarFight.PHASES)
            phase.then(report(Commands.literal(name), p -> dev.agartha.boss.HeartOfTheSun.debugPhase(p, name)));
        var stage = Commands.literal("stage");
        for (int n = 0; n <= 3; n++) {
            int chosen = n;
            stage.then(report(Commands.literal(Integer.toString(n)), p -> {
                dev.agartha.quest.SunStages.set(p.level().getServer(), chosen);
                return "Sun stage set to " + dev.agartha.quest.SunStages.NAMES[chosen] + ".";
            }));
        }
        var ending = Commands.literal("ending").then(report(Commands.literal("reset"), p -> {
            dev.agartha.quest.Endings.reset(p.level().getServer());
            return "The world's ending is forgotten.";
        }));
        return Commands.literal("avatar").then(start).then(phase).then(stage).then(ending)
                .then(report(Commands.literal("stop"), dev.agartha.boss.HeartOfTheSun::debugStop))
                .then(report(Commands.literal("reset"), dev.agartha.boss.HeartOfTheSun::debugReset))
                .then(report(Commands.literal("status"), dev.agartha.boss.HeartOfTheSun::status));
    }

    /** /agartha boss sunwarden: the Sunwarden, in the dome of the Sun Temple the player stands in. */
    private static LiteralArgumentBuilder<CommandSourceStack> sunwarden() {
        var phase = Commands.literal("phase");
        for (String name : dev.agartha.boss.SunwardenFight.PHASES)
            phase.then(report(Commands.literal(name), p -> dev.agartha.world.puzzle.SunTempleTrial.debugPhase(p, name)));
        return Commands.literal("sunwarden")
                .then(report(Commands.literal("start"), dev.agartha.world.puzzle.SunTempleTrial::debugStart))
                .then(phase)
                .then(report(Commands.literal("stop"), dev.agartha.world.puzzle.SunTempleTrial::debugStop))
                .then(report(Commands.literal("status"), dev.agartha.world.puzzle.SunTempleTrial::status));
    }

    /** /agartha boss hollow_king: the Hollow King, in the throne hall of the Hollowed Warren the player stands in. */
    private static LiteralArgumentBuilder<CommandSourceStack> hollowKing() {
        var phase = Commands.literal("phase");
        for (String name : dev.agartha.boss.HollowKingFight.PHASES)
            phase.then(report(Commands.literal(name), p -> dev.agartha.boss.HollowThrone.debugPhase(p, name)));
        return Commands.literal("hollow_king")
                .then(report(Commands.literal("start"), dev.agartha.boss.HollowThrone::debugStart))
                .then(phase)
                .then(report(Commands.literal("stop"), dev.agartha.boss.HollowThrone::debugStop))
                .then(report(Commands.literal("reset"), dev.agartha.boss.HollowThrone::debugReset))
                .then(report(Commands.literal("status"), dev.agartha.boss.HollowThrone::status));
    }

    /** /agartha boss gale: the Unsung Gale, called from the Castle in the Sky the player stands in. */
    private static LiteralArgumentBuilder<CommandSourceStack> gale() {
        var phase = Commands.literal("phase");
        for (String name : dev.agartha.boss.GaleFight.PHASES)
            phase.then(report(Commands.literal(name), p -> dev.agartha.boss.SkyCastle.debugPhase(p, name)));
        return Commands.literal("gale")
                .then(report(Commands.literal("start"), dev.agartha.boss.SkyCastle::debugStart))
                .then(phase)
                .then(report(Commands.literal("stop"), dev.agartha.boss.SkyCastle::debugStop))
                .then(report(Commands.literal("reset"), dev.agartha.boss.SkyCastle::debugReset))
                .then(report(Commands.literal("status"), dev.agartha.boss.SkyCastle::status));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> report(
            LiteralArgumentBuilder<CommandSourceStack> node, Report report) {
        return node.executes(c -> {
            ServerPlayer player = c.getSource().getPlayerOrException();
            String text = report.run(player);
            Agartha.LOGGER.info("{} used boss debug {} for {}", c.getSource().getTextName(), c.getInput(), player.getGameProfile().getName());
            c.getSource().sendSuccess(() -> Component.literal(text), false);
            return 1;
        });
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
